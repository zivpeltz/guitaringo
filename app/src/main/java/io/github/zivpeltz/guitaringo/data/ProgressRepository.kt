package io.github.zivpeltz.guitaringo.data

import androidx.room.withTransaction
import io.github.zivpeltz.guitaringo.data.db.AppDatabase
import io.github.zivpeltz.guitaringo.data.db.ChangeRecord
import io.github.zivpeltz.guitaringo.data.db.DailyActivity
import io.github.zivpeltz.guitaringo.data.db.ExerciseResult
import io.github.zivpeltz.guitaringo.data.db.LessonCompletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class ProgressRepository(private val db: AppDatabase) {
    private val dao = db.progressDao()

    val completions: Flow<Map<String, LessonCompletion>> =
        dao.observeCompletions().map { list -> list.associateBy { it.lessonId } }

    /** Saves a finished lesson: its results, the completion, and today's XP and practice time. */
    suspend fun recordLesson(
        lessonId: String,
        results: List<ExerciseResult>,
        xp: Int,
        practiceSeconds: Int,
        mistakes: Int,
        now: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now(),
    ) = db.withTransaction {
        dao.insertResults(results)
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
        val date = today.toString()
        val day = dao.getDay(date) ?: DailyActivity(date)
        dao.upsertDay(day.copy(xp = day.xp + xp, practiceSeconds = day.practiceSeconds + practiceSeconds))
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
}
