package io.github.zivpeltz.guitaringo.ui.lesson

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.zivpeltz.guitaringo.data.ProgressRepository
import io.github.zivpeltz.guitaringo.data.curriculum.Chord
import io.github.zivpeltz.guitaringo.data.curriculum.CurriculumRepository
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.data.db.ExerciseResult
import io.github.zivpeltz.guitaringo.domain.LessonEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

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
    ) : LessonUi
    data class Finished(
        val xp: Int,
        val mistakes: Int,
        val gradable: Int,
        val personalBests: List<String>,
    ) : LessonUi
}

class LessonViewModel(
    private val lessonId: String,
    private val curriculum: CurriculumRepository,
    private val progress: ProgressRepository,
) : ViewModel() {
    var ui by mutableStateOf<LessonUi>(LessonUi.Loading)
        private set
    var chords by mutableStateOf<Map<String, Chord>>(emptyMap())
        private set

    private var title = ""
    private var engine: LessonEngine? = null
    private val results = mutableListOf<ExerciseResult>()
    private val personalBests = mutableListOf<String>()
    private val pendingSaves = mutableListOf<Job>()
    private val startedAt = System.currentTimeMillis()
    private var exerciseStartedAt = startedAt

    init {
        viewModelScope.launch {
            val c = curriculum.get()
            val lesson = c.lesson(lessonId)
            if (lesson == null) {
                ui = LessonUi.Error("Lesson not found: $lessonId")
                return@launch
            }
            chords = c.chords
            title = lesson.title
            engine = LessonEngine(lesson.exercises)
            publish()
        }
    }

    fun submit(correct: Boolean, score: Int = if (correct) 1 else 0) {
        val e = engine ?: return
        val index = e.currentIndex ?: return
        val now = System.currentTimeMillis()
        results += ExerciseResult(
            exerciseId = "$lessonId#$index",
            timestamp = now,
            success = correct,
            score = score,
            durationSec = ((now - exerciseStartedAt) / 1000).toInt(),
        )
        exerciseStartedAt = now
        e.submit(correct)
        if (e.isFinished) finish(e) else publish()
    }

    suspend fun bestChanges(a: String, b: String): Int? = progress.bestChanges(a, b)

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
        ui = LessonUi.Active(title, ex, e.step, e.progress, e.isRetry)
    }

    private fun finish(e: LessonEngine) {
        val xp = e.xp()
        // Cap time per lesson so a lesson left open overnight doesn't count as practice.
        val seconds = ((System.currentTimeMillis() - startedAt) / 1000).toInt().coerceAtMost(30 * 60)
        val summary = LessonUi.Finished(xp, e.mistakes, e.gradableCount, emptyList())
        ui = summary
        viewModelScope.launch {
            pendingSaves.joinAll() // changes records decide which personal bests to show
            progress.recordLesson(lessonId, results.toList(), xp, seconds, e.mistakes)
            ui = summary.copy(personalBests = personalBests.toList())
        }
    }
}
