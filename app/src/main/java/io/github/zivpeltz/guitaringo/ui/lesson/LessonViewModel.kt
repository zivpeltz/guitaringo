package io.github.zivpeltz.guitaringo.ui.lesson

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.data.curriculum.Chord
import io.github.zivpeltz.guitaringo.data.curriculum.Curriculum
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.data.curriculum.Lesson
import io.github.zivpeltz.guitaringo.data.db.ExerciseResult
import io.github.zivpeltz.guitaringo.data.streakFor
import io.github.zivpeltz.guitaringo.domain.AchievementDef
import io.github.zivpeltz.guitaringo.domain.LessonEngine
import io.github.zivpeltz.guitaringo.domain.PathLogic
import io.github.zivpeltz.guitaringo.domain.ReviewBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What a lesson screen runs: a curriculum lesson, a review, or a single changes drill. */
sealed interface LessonSource {
    data class CurriculumLesson(val id: String) : LessonSource
    data class Review(val unitId: String?) : LessonSource
    data class ChangesDrill(val a: String, val b: String) : LessonSource
    /** A quick check that, if passed, skips everything before [lessonId]. */
    data class Placement(val lessonId: String) : LessonSource

    companion object {
        fun parse(id: String): LessonSource {
            val parts = id.split(":")
            return when {
                parts[0] == "review" -> Review(parts.getOrNull(1))
                parts[0] == "changes" && parts.size == 3 -> ChangesDrill(parts[1], parts[2])
                parts[0] == "placement" && parts.size == 2 -> Placement(parts[1])
                else -> CurriculumLesson(id)
            }
        }

        fun review(unitId: String? = null) = if (unitId == null) "review" else "review:$unitId"
        fun changes(a: String, b: String) = "changes:$a:$b"
        fun placement(lessonId: String) = "placement:$lessonId"
    }
}

sealed interface LessonUi {
    data object Loading : LessonUi
    data class Error(val message: String) : LessonUi
    data class Active(
        val title: String,
        val exercise: Exercise,
        /** Changes on every answer; the screen keys its state on it. */
        val step: Int,
        val progress: Float,
        val isRetry: Boolean,
        /** Gradable answers right in a row so far (before the current one). */
        val inARow: Int = 0,
    ) : LessonUi
    data class Finished(
        /** "Lesson complete!", "Review complete!" or "Drill complete!" */
        val headline: String,
        val xp: Int,
        val mistakes: Int,
        val gradable: Int,
        val personalBests: List<String> = emptyList(),
        /** Null until the save finishes. */
        val day: DaySummary? = null,
        val newAchievements: List<AchievementDef> = emptyList(),
        val exam: Boolean = false,
        /** For exams: false if there were too many mistakes to pass. */
        val passed: Boolean = true,
        /** An extra line under the headline (why an exam wasn't passed, where a quick check took you). */
        val note: String? = null,
    ) : LessonUi
}

data class DaySummary(val goalJustMet: Boolean, val streak: Int, val todaySeconds: Int, val goalSeconds: Int)

/** Where an exercise came from, for saving results and unit practice dates. */
private data class Origin(val exerciseId: String, val unitId: String?)

class LessonViewModel(
    private val lessonId: String,
    private val container: AppContainer,
) : ViewModel() {
    private val progress = container.progress

    var ui by mutableStateOf<LessonUi>(LessonUi.Loading)
        private set
    var chords by mutableStateOf<Map<String, Chord>>(emptyMap())
        private set

    private val source = LessonSource.parse(lessonId)
    private var title = ""
    private var exam = false
    private var engine: LessonEngine? = null
    private var origins: List<Origin> = emptyList()
    private lateinit var curriculum: Curriculum
    private val results = mutableListOf<ExerciseResult>()
    private val personalBests = mutableListOf<String>()
    private val pendingSaves = mutableListOf<Job>()
    private val startedAt = System.currentTimeMillis()
    private var exerciseStartedAt = startedAt

    init {
        viewModelScope.launch {
            curriculum = container.curriculum.get()
            chords = curriculum.chords
            val exercises = load(curriculum) ?: return@launch
            engine = LessonEngine(exercises)
            publish()
        }
    }

    /** Builds the exercise list for [source], or shows an error and returns null. */
    private suspend fun load(c: Curriculum): List<Exercise>? {
        when (val s = source) {
            is LessonSource.CurriculumLesson -> {
                val lesson = c.lesson(s.id)
                if (lesson == null) {
                    ui = LessonUi.Error("Lesson not found: ${s.id}")
                    return null
                }
                val unitId = c.unitOfLesson(s.id)?.id
                title = lesson.title
                exam = lesson.exam
                origins = lesson.exercises.indices.map { Origin("${s.id}#$it", unitId) }
                return lesson.exercises
            }
            is LessonSource.Review -> {
                val completions = progress.completions.first()
                val statuses = PathLogic.statuses(c.units, completions, progress.units.first(), System.currentTimeMillis())
                val items = ReviewBuilder.build(statuses, completions.keys, s.unitId)
                if (items.isEmpty()) {
                    ui = LessonUi.Error("Nothing to review yet. Finish a lesson first, then come back.")
                    return null
                }
                title = s.unitId?.let { id -> "Review: " + c.units.first { it.id == id }.title } ?: "Review"
                origins = items.map { Origin("${it.lessonId}#${it.index}", it.unitId) }
                return items.map { it.exercise }
            }
            is LessonSource.Placement -> {
                val items = ReviewBuilder.placement(c.units, s.lessonId)
                if (items.size < 4) {
                    ui = LessonUi.Error("There isn't enough before this lesson for a quick check. Skip from the path instead.")
                    return null
                }
                exam = true
                title = "Quick check"
                origins = items.map { Origin("${it.lessonId}#${it.index}", null) }
                return items.map { it.exercise }
            }
            is LessonSource.ChangesDrill -> {
                if (s.a !in c.chords || s.b !in c.chords || s.a == s.b) {
                    ui = LessonUi.Error("Pick two different chords.")
                    return null
                }
                title = "${s.a} ↔ ${s.b}"
                origins = listOf(Origin("changes:${s.a}:${s.b}", null))
                return listOf(Exercise.Changes(listOf(s.a, s.b)))
            }
        }
    }

    /** Skip a practice step: moves on without XP for it. */
    fun skip() = submit(correct = false, score = 0, skipped = true)

    private var inARow = 0

    fun submit(correct: Boolean, score: Int = if (correct) 1 else 0, skipped: Boolean = false) {
        val e = engine ?: return
        val index = e.currentIndex ?: return
        val now = System.currentTimeMillis()
        results += ExerciseResult(
            exerciseId = origins[index].exerciseId,
            timestamp = now,
            success = correct,
            score = score,
            durationSec = ((now - exerciseStartedAt) / 1000).toInt(),
        )
        exerciseStartedAt = now
        if (e.current?.gradable == true && !skipped) inARow = if (correct) inARow + 1 else 0
        e.submit(correct, skipped)
        if (e.isFinished) finish(e) else publish()
    }

    suspend fun bestChanges(a: String, b: String): Int? = progress.bestChanges(a, b)

    /** A finished strum-along: [percent] on the beat, or null if the mic wasn't listening. */
    fun submitRhythm(percent: Int?) {
        val index = engine?.currentIndex ?: return
        if (percent != null) {
            results += ExerciseResult(
                exerciseId = "rhythm:" + origins[index].exerciseId,
                timestamp = System.currentTimeMillis(),
                success = percent >= 90,
                score = percent,
                durationSec = 0,
            )
        }
        submit(correct = true, score = percent ?: 1)
    }

    /** Saves a one-minute changes count, then moves on. */
    fun submitChanges(a: String, b: String, count: Int, seconds: Int) {
        val perMinute = if (seconds == 60) count else count * 60 / seconds
        pendingSaves += viewModelScope.launch {
            if (progress.recordChanges(a, b, perMinute)) {
                personalBests += "$a ↔ $b: $perMinute changes per minute"
            }
        }
        submit(correct = true, score = perMinute)
    }

    private fun publish() {
        val e = engine ?: return
        val ex = e.current ?: return
        ui = LessonUi.Active(title, ex, e.step, e.progress, e.isRetry, inARow)
    }

    private fun finish(e: LessonEngine) {
        val xp = e.xp()
        // Cap time per lesson so a lesson left open overnight doesn't count as practice.
        val seconds = ((System.currentTimeMillis() - startedAt) / 1000).toInt().coerceAtMost(30 * 60)
        val passed = !exam || e.mistakes <= Lesson.MAX_EXAM_MISTAKES
        val placement = source as? LessonSource.Placement
        val target = placement?.let { curriculum.unitOfLesson(it.lessonId) }
        val headline = when {
            placement != null && passed -> "You can skip ahead!"
            placement != null -> "Not quite yet"
            exam && passed -> "Exam passed!"
            exam -> "Not passed yet"
            source is LessonSource.CurriculumLesson -> "Lesson complete!"
            source is LessonSource.Review -> "Review complete!"
            else -> "Drill complete!"
        }
        val note = when {
            placement != null && passed -> "Everything before it is marked as skipped. Welcome to “${target?.title}”!"
            placement != null -> "You made ${e.mistakes} mistakes; skipping needs ${Lesson.MAX_EXAM_MISTAKES} or fewer. " +
                "Try the lessons before it, or skip anyway from the path."
            exam && !passed -> "You made ${e.mistakes} mistakes; the exam needs ${Lesson.MAX_EXAM_MISTAKES} or fewer. " +
                "Go over the lessons that tripped you up, then try again. Your XP still counts."
            else -> null
        }
        val summary = LessonUi.Finished(headline, xp, e.mistakes, e.gradableCount, exam = exam, passed = passed, note = note)
        ui = summary
        // A failed exam still earns XP and practice time, but doesn't count as done.
        val completedLesson = (source as? LessonSource.CurriculumLesson)?.id?.takeIf { passed }
        val unitIds = origins.mapNotNull { it.unitId }.toSet()
        val saves = pendingSaves.toList()
        // appScope, not viewModelScope: the save must finish even if the screen is closed at once.
        container.appScope.launch {
            saves.joinAll() // changes records decide which personal bests to show
            if (placement != null && passed) progress.skipTo(curriculum, placement.lessonId)
            val settings = container.settings.current()
            val outcome = progress.recordLesson(
                completedLesson, unitIds, results.toList(), xp, seconds, e.mistakes, settings.goalSeconds,
            )
            val streak = streakFor(progress.days.first(), settings.goalSeconds)
            val achievements = progress.unlockAchievements(curriculum, settings.goalSeconds)
            withContext(Dispatchers.Main) {
                ui = summary.copy(
                    personalBests = personalBests.toList(),
                    day = DaySummary(outcome.goalJustMet, streak.current, outcome.day.practiceSeconds, settings.goalSeconds),
                    newAchievements = achievements,
                )
            }
        }
    }
}
