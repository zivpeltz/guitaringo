package io.github.zivpeltz.guitaringo.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Progress through one unit of the skill path. */
@Serializable
@Entity(tableName = "unit_progress")
data class UnitProgress(
    @PrimaryKey val unitId: String,
    val unlocked: Boolean = false,
    /** Mastery level, 0–3. */
    val crowns: Int = 0,
    /** Epoch millis of the last practice, or null if never practised. */
    val lastPracticedAt: Long? = null,
)

/** One attempt at one exercise. */
@Serializable
@Entity(tableName = "exercise_result")
data class ExerciseResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: String,
    val timestamp: Long,
    val success: Boolean,
    val score: Int,
    val durationSec: Int,
)

/** Totals for one calendar day. Streaks are derived from consecutive days with [goalMet]. */
@Serializable
@Entity(tableName = "daily_activity")
data class DailyActivity(
    /** ISO date, e.g. 2026-12-10. */
    @PrimaryKey val date: String,
    val practiceSeconds: Int = 0,
    val xp: Int = 0,
    val goalMet: Boolean = false,
    /** True if a streak freeze covered this day. */
    val frozen: Boolean = false,
)

/** Personal best for the one-minute changes drill between two chords. */
@Serializable
@Entity(tableName = "change_record", primaryKeys = ["chordA", "chordB"])
data class ChangeRecord(
    val chordA: String,
    val chordB: String,
    val bestPerMinute: Int,
    val date: String,
)

@Serializable
@Entity(tableName = "achievement")
data class Achievement(
    @PrimaryKey val id: String,
    val unlockedAt: Long,
)

/** A finished lesson. Used for checkmarks on the path now and unlocking in Phase 3. */
@Serializable
@Entity(tableName = "lesson_completion")
data class LessonCompletion(
    @PrimaryKey val lessonId: String,
    val firstCompletedAt: Long,
    val lastCompletedAt: Long,
    val timesCompleted: Int,
    /** Fewest mistakes in any run of the lesson. */
    val bestMistakes: Int,
    /** Skipped by someone who already knew it: counts for unlocking, not for achievements. */
    @ColumnInfo(defaultValue = "0") val skipped: Boolean = false,
)

/** A chord chart the player typed in for a song they're learning. Stays on the phone. */
@Serializable
@Entity(tableName = "my_song")
data class MySong(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val bpm: Int,
    val beatsPerBar: Int,
    /** Bars like "G | C | D | G". */
    val chart: String,
    val createdAt: Long,
)

/** Times played and best timing score for one song. */
data class SongStat(val exerciseId: String, val plays: Int, val best: Int?)
