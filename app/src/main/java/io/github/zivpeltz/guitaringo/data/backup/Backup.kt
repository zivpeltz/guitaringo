package io.github.zivpeltz.guitaringo.data.backup

import androidx.room.withTransaction
import io.github.zivpeltz.guitaringo.data.db.Achievement
import io.github.zivpeltz.guitaringo.data.db.AppDatabase
import io.github.zivpeltz.guitaringo.data.db.ChangeRecord
import io.github.zivpeltz.guitaringo.data.db.DailyActivity
import io.github.zivpeltz.guitaringo.data.db.ExerciseResult
import io.github.zivpeltz.guitaringo.data.db.LessonCompletion
import io.github.zivpeltz.guitaringo.data.db.MySong
import io.github.zivpeltz.guitaringo.data.db.UnitProgress
import io.github.zivpeltz.guitaringo.data.settings.Settings
import io.github.zivpeltz.guitaringo.data.settings.SettingsRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Everything the app stores about the player, as written to a backup file. */
@Serializable
data class Backup(
    val app: String = APP,
    val version: Int = VERSION,
    val exportedAt: Long,
    val settings: Settings,
    val units: List<UnitProgress> = emptyList(),
    val results: List<ExerciseResult> = emptyList(),
    val days: List<DailyActivity> = emptyList(),
    val changeRecords: List<ChangeRecord> = emptyList(),
    val achievements: List<Achievement> = emptyList(),
    val completions: List<LessonCompletion> = emptyList(),
    val mySongs: List<MySong> = emptyList(),
) {
    /** One line for the "restore this backup?" question. */
    val summary: String
        get() {
            fun count(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"
            val goalDays = days.count { it.goalMet }
            return count(completions.count { !it.skipped }, "lesson", "lessons") + ", ${days.sumOf { it.xp }} XP, " +
                count(goalDays, "day", "days") + " with the goal met" +
                if (mySongs.isEmpty()) "" else ", " + count(mySongs.size, "song", "songs") + " of your own"
        }

    companion object {
        const val APP = "Guitaringo"
        /** 2: lessons can be skipped, and the player's own songs are included. */
        const val VERSION = 2
    }
}

object BackupCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    /** Throws [IllegalArgumentException] with a readable message if this isn't a usable backup. */
    fun decode(text: String): Backup {
        val backup = runCatching { json.decodeFromString(Backup.serializer(), text) }
            .getOrElse { throw IllegalArgumentException("This file isn't a Guitaringo backup.") }
        require(backup.app == Backup.APP) { "This file isn't a Guitaringo backup." }
        require(backup.version <= Backup.VERSION) { "This backup is from a newer version of Guitaringo. Update the app first." }
        return backup
    }
}

class BackupRepository(private val db: AppDatabase, private val settings: SettingsRepository) {
    private val dao = db.progressDao()

    suspend fun export(now: Long = System.currentTimeMillis()): String = BackupCodec.encode(
        Backup(
            exportedAt = now,
            settings = settings.current(),
            units = dao.allUnits(),
            results = dao.allResults(),
            days = dao.allDays(),
            changeRecords = dao.allChangeRecords(),
            achievements = dao.allAchievements(),
            completions = dao.allCompletions(),
            mySongs = dao.allMySongs(),
        ),
    )

    /** Replaces all progress and settings with [backup]. */
    suspend fun restore(backup: Backup) {
        db.withTransaction {
            dao.clearUnits()
            dao.clearResults()
            dao.clearDays()
            dao.clearChangeRecords()
            dao.clearAchievements()
            dao.clearCompletions()
            dao.clearMySongs()
            dao.upsertUnits(backup.units)
            dao.insertResults(backup.results)
            dao.upsertDays(backup.days)
            dao.upsertChangeRecords(backup.changeRecords)
            dao.upsertAchievements(backup.achievements)
            dao.upsertCompletions(backup.completions)
            dao.upsertMySongs(backup.mySongs)
        }
        settings.restore(backup.settings)
    }
}
