package io.github.zivpeltz.guitaringo.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UnitProgress::class,
        ExerciseResult::class,
        DailyActivity::class,
        ChangeRecord::class,
        Achievement::class,
        LessonCompletion::class,
        MySong::class,
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "guitaringo.db").build()
    }
}
