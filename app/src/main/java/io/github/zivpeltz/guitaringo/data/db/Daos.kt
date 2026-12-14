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
}
