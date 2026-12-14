package io.github.zivpeltz.guitaringo.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {
    @Query("SELECT * FROM unit_progress")
    fun observeUnits(): Flow<List<UnitProgress>>

    @Upsert
    suspend fun upsertUnit(unit: UnitProgress)

    @Query("SELECT * FROM unit_progress WHERE unitId = :unitId")
    suspend fun getUnit(unitId: String): UnitProgress?

    @Query("SELECT * FROM daily_activity")
    suspend fun allDays(): List<DailyActivity>

    @Query("SELECT * FROM lesson_completion")
    suspend fun allCompletions(): List<LessonCompletion>

    @Query("SELECT MAX(bestPerMinute) FROM change_record")
    suspend fun bestChangesOverall(): Int?

    @Query("SELECT id FROM achievement")
    suspend fun achievementIds(): List<String>

    @Insert
    suspend fun insertResults(results: List<ExerciseResult>)

    @Query("SELECT * FROM lesson_completion")
    fun observeCompletions(): Flow<List<LessonCompletion>>

    @Query("SELECT * FROM lesson_completion WHERE lessonId = :lessonId")
    suspend fun getCompletion(lessonId: String): LessonCompletion?

    @Upsert
    suspend fun upsertCompletion(completion: LessonCompletion)

    @Query("DELETE FROM lesson_completion WHERE skipped = 1 AND lessonId IN (:lessonIds)")
    suspend fun deleteSkipped(lessonIds: List<String>)

    // ---- Songs ----

    @Query("SELECT exerciseId, COUNT(*) AS plays, MAX(CASE WHEN score >= 0 THEN score END) AS best FROM exercise_result WHERE exerciseId LIKE 'song:%' GROUP BY exerciseId")
    fun observeSongStats(): Flow<List<SongStat>>

    @Query("SELECT * FROM my_song ORDER BY createdAt DESC")
    fun observeMySongs(): Flow<List<MySong>>

    @Query("SELECT * FROM my_song WHERE id = :id")
    suspend fun getMySong(id: Long): MySong?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMySong(song: MySong): Long

    @Query("DELETE FROM my_song WHERE id = :id")
    suspend fun deleteMySong(id: Long)

    @Query("SELECT * FROM change_record WHERE chordA = :chordA AND chordB = :chordB")
    suspend fun getChangeRecord(chordA: String, chordB: String): ChangeRecord?

    @Query("SELECT * FROM daily_activity ORDER BY date DESC")
    fun observeDays(): Flow<List<DailyActivity>>

    @Query("SELECT * FROM daily_activity WHERE date = :date")
    suspend fun getDay(date: String): DailyActivity?

    @Upsert
    suspend fun upsertDay(day: DailyActivity)

    @Query("SELECT * FROM change_record")
    fun observeChangeRecords(): Flow<List<ChangeRecord>>

    @Upsert
    suspend fun upsertChangeRecord(record: ChangeRecord)

    @Query("SELECT * FROM achievement")
    fun observeAchievements(): Flow<List<Achievement>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun unlockAchievement(achievement: Achievement)

    @Query("SELECT COUNT(*) FROM exercise_result WHERE exerciseId LIKE 'song:%' AND success = 1")
    suspend fun songsCompleted(): Int

    /** Best timing score (percent) from strum-alongs and songs. */
    @Query("SELECT MAX(score) FROM exercise_result WHERE exerciseId LIKE 'rhythm:%' OR exerciseId LIKE 'song:%'")
    suspend fun bestRhythmPercent(): Int?

    // ---- Backup ----

    @Query("SELECT * FROM unit_progress") suspend fun allUnits(): List<UnitProgress>
    @Query("SELECT * FROM exercise_result") suspend fun allResults(): List<ExerciseResult>
    @Query("SELECT * FROM change_record") suspend fun allChangeRecords(): List<ChangeRecord>
    @Query("SELECT * FROM achievement") suspend fun allAchievements(): List<Achievement>
    @Query("SELECT * FROM my_song") suspend fun allMySongs(): List<MySong>
    @Query("DELETE FROM my_song") suspend fun clearMySongs()
    @Upsert suspend fun upsertMySongs(songs: List<MySong>)

    @Query("DELETE FROM unit_progress") suspend fun clearUnits()
    @Query("DELETE FROM exercise_result") suspend fun clearResults()
    @Query("DELETE FROM daily_activity") suspend fun clearDays()
    @Query("DELETE FROM change_record") suspend fun clearChangeRecords()
    @Query("DELETE FROM achievement") suspend fun clearAchievements()
    @Query("DELETE FROM lesson_completion") suspend fun clearCompletions()

    @Upsert suspend fun upsertUnits(units: List<UnitProgress>)
    @Upsert suspend fun upsertDays(days: List<DailyActivity>)
    @Upsert suspend fun upsertChangeRecords(records: List<ChangeRecord>)
    @Upsert suspend fun upsertAchievements(achievements: List<Achievement>)
    @Upsert suspend fun upsertCompletions(completions: List<LessonCompletion>)
}
