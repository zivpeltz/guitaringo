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

    @Insert
    suspend fun insertResult(result: ExerciseResult)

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
