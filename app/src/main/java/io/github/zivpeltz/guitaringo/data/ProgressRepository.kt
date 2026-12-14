package io.github.zivpeltz.guitaringo.data

import androidx.room.withTransaction
import io.github.zivpeltz.guitaringo.data.curriculum.Curriculum
import io.github.zivpeltz.guitaringo.data.db.Achievement
import io.github.zivpeltz.guitaringo.data.db.AppDatabase
import io.github.zivpeltz.guitaringo.data.db.ChangeRecord
import io.github.zivpeltz.guitaringo.data.db.DailyActivity
import io.github.zivpeltz.guitaringo.data.db.ExerciseResult
import io.github.zivpeltz.guitaringo.data.db.LessonCompletion
import io.github.zivpeltz.guitaringo.data.db.UnitProgress
import io.github.zivpeltz.guitaringo.domain.AchievementDef
import io.github.zivpeltz.guitaringo.domain.AchievementStats
import io.github.zivpeltz.guitaringo.domain.Achievements
import io.github.zivpeltz.guitaringo.domain.StreakCalculator
import io.github.zivpeltz.guitaringo.domain.StreakState
import io.github.zivpeltz.guitaringo.domain.XpRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** What a save did to today: whether it just met the daily goal, and today's new totals. */
data class DayOutcome(val goalJustMet: Boolean, val day: DailyActivity)

/** Days that count towards the streak: goal met when recorded, or enough practice for today's goal. */
fun streakFor(days: List<DailyActivity>, goalSeconds: Int, today: LocalDate = LocalDate.now()): StreakState =
    StreakCalculator.compute(
        days.filter { it.goalMet || it.practiceSeconds >= goalSeconds }.map { LocalDate.parse(it.date) }.toSet(),
        today,
    )

class ProgressRepository(private val db: AppDatabase) {
    private val dao = db.progressDao()

    val completions: Flow<Map<String, LessonCompletion>> =
        dao.observeCompletions().map { list -> list.associateBy { it.lessonId } }
    val days: Flow<List<DailyActivity>> = dao.observeDays()
    val units: Flow<Map<String, UnitProgress>> = dao.observeUnits().map { list -> list.associateBy { it.unitId } }
    val changeRecords: Flow<List<ChangeRecord>> = dao.observeChangeRecords()
    val achievements: Flow<List<Achievement>> = dao.observeAchievements()

    /**
     * Saves a finished lesson or review: its results, the lesson completion (if [lessonId] is a
     * real lesson), when each unit in [unitIds] was last practised, and today's XP and time.
     */
    suspend fun recordLesson(
        lessonId: String?,
        unitIds: Set<String>,
        results: List<ExerciseResult>,
        xp: Int,
        practiceSeconds: Int,
        mistakes: Int,
        goalSeconds: Int,
        now: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now(),
    ): DayOutcome = db.withTransaction {
        dao.insertResults(results)
        if (lessonId != null) {
            val old = dao.getCompletion(lessonId)
            dao.upsertCompletion(
                LessonCompletion(
                    lessonId = lessonId,
                    firstCompletedAt = old?.firstCompletedAt ?: now,
                    lastCompletedAt = now,
                    timesCompleted = (old?.timesCompleted ?: 0) + 1,
                    bestMistakes = minOf(old?.bestMistakes ?: mistakes, mistakes),
                ),
            )
        }
        unitIds.forEach { id ->
            val unit = dao.getUnit(id) ?: UnitProgress(id)
            dao.upsertUnit(unit.copy(lastPracticedAt = now))
        }
        addToDay(xp, practiceSeconds, goalSeconds, today)
    }

    /** Logs time practised outside lessons (songs, video lessons, noodling). Returns the XP earned. */
    suspend fun recordFreePractice(
        seconds: Int,
        goalSeconds: Int,
        now: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now(),
    ): Pair<Int, DayOutcome> = db.withTransaction {
        val xp = XpRules.freePracticeXp(seconds)
        dao.insertResults(
            listOf(ExerciseResult(exerciseId = FREE_PRACTICE_ID, timestamp = now, success = true, score = xp, durationSec = seconds)),
        )
        xp to addToDay(xp, seconds, goalSeconds, today)
    }

    private suspend fun addToDay(xp: Int, seconds: Int, goalSeconds: Int, today: LocalDate): DayOutcome {
        val date = today.toString()
        val old = dao.getDay(date) ?: DailyActivity(date)
        val total = old.practiceSeconds + seconds
        val new = old.copy(xp = old.xp + xp, practiceSeconds = total, goalMet = old.goalMet || total >= goalSeconds)
        dao.upsertDay(new)
        return DayOutcome(goalJustMet = !old.goalMet && new.goalMet, day = new)
    }

    /**
     * Logs a play-along song: practice time, XP for the minutes played plus [XpRules.SONG_COMPLETE] if it
     * was played to the end, and the timing score ([percent], or null if the mic was off).
     */
    suspend fun recordSong(
        songId: String,
        seconds: Int,
        completed: Boolean,
        percent: Int?,
        goalSeconds: Int,
        now: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now(),
    ): Pair<Int, DayOutcome> = db.withTransaction {
        val xp = XpRules.freePracticeXp(seconds) + if (completed) XpRules.SONG_COMPLETE else 0
        dao.insertResults(
            listOf(ExerciseResult(exerciseId = "song:$songId", timestamp = now, success = completed, score = percent ?: -1, durationSec = seconds)),
        )
        xp to addToDay(xp, seconds, goalSeconds, today)
    }

    /** For people who already know a unit's material: open it without finishing the one before. */
    suspend fun unlockUnit(unitId: String) {
        val unit = dao.getUnit(unitId) ?: UnitProgress(unitId)
        dao.upsertUnit(unit.copy(unlocked = true))
    }

    /** Best changes per minute for a pair of chords, whichever order they're given in. */
    suspend fun bestChanges(a: String, b: String): Int? {
        val (x, y) = listOf(a, b).sorted()
        return dao.getChangeRecord(x, y)?.bestPerMinute
    }

    /** Stores a one-minute changes count. Returns true if it's a new personal best. */
    suspend fun recordChanges(a: String, b: String, perMinute: Int, today: LocalDate = LocalDate.now()): Boolean {
        val (x, y) = listOf(a, b).sorted()
        val old = dao.getChangeRecord(x, y)
        if (old != null && old.bestPerMinute >= perMinute) return false
        dao.upsertChangeRecord(ChangeRecord(x, y, perMinute, today.toString()))
        return true
    }

    /** Unlocks any achievements that are now earned and returns the new ones. */
    suspend fun unlockAchievements(
        curriculum: Curriculum,
        goalSeconds: Int,
        now: Long = System.currentTimeMillis(),
    ): List<AchievementDef> {
        val days = dao.allDays()
        val completions = dao.allCompletions().associateBy { it.lessonId }
        val gradableLessons = curriculum.units.flatMap { it.lessons }
            .filter { l -> l.exercises.any { it.gradable } }.map { it.id }.toSet()
        val completedUnits = curriculum.units
            .filter { u -> u.lessons.all { it.id in completions } }.map { it.id }.toSet()
        val stats = AchievementStats(
            lessonsCompleted = completions.size,
            perfectLessons = completions.values.count { it.bestMistakes == 0 && it.lessonId in gradableLessons },
            longestStreak = streakFor(days, goalSeconds).longest,
            bestChangesPerMinute = dao.bestChangesOverall() ?: 0,
            totalXp = days.sumOf { it.xp },
            practiceSeconds = days.sumOf { it.practiceSeconds },
            completedUnits = completedUnits,
            unitsByGrade = curriculum.units.groupBy { it.grade }.mapValues { (_, us) -> us.map { it.id }.toSet() },
            songsCompleted = dao.songsCompleted(),
            bestRhythmPercent = dao.bestRhythmPercent() ?: 0,
        )
        val new = Achievements.earned(stats) - dao.achievementIds().toSet()
        new.forEach { dao.unlockAchievement(Achievement(it, now)) }
        return new.mapNotNull(Achievements::def)
    }

    companion object {
        const val FREE_PRACTICE_ID = "free_practice"
    }
}
