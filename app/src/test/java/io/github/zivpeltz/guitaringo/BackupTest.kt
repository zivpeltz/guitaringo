package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.data.db.MySong
import io.github.zivpeltz.guitaringo.data.backup.Backup
import io.github.zivpeltz.guitaringo.data.backup.BackupCodec
import io.github.zivpeltz.guitaringo.data.db.Achievement
import io.github.zivpeltz.guitaringo.data.db.ChangeRecord
import io.github.zivpeltz.guitaringo.data.db.DailyActivity
import io.github.zivpeltz.guitaringo.data.db.ExerciseResult
import io.github.zivpeltz.guitaringo.data.db.LessonCompletion
import io.github.zivpeltz.guitaringo.data.db.UnitProgress
import io.github.zivpeltz.guitaringo.data.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val backup = Backup(
        exportedAt = 1_800_000_000_000,
        settings = Settings(dailyGoalMinutes = 15, reminderEnabled = true, reminderHour = 19, soundEffects = false),
        units = listOf(UnitProgress("g1u0", unlocked = true, crowns = 2, lastPracticedAt = 1_799_000_000_000), UnitProgress("g1u1")),
        results = listOf(
            ExerciseResult(id = 7, exerciseId = "g1u0l1#2", timestamp = 1, success = true, score = 1, durationSec = 4),
            ExerciseResult(id = 8, exerciseId = "song:skip_to_my_lou", timestamp = 2, success = true, score = 96, durationSec = 80),
        ),
        days = listOf(DailyActivity("2026-12-10", 900, 40, goalMet = true), DailyActivity("2026-12-11", frozen = true)),
        changeRecords = listOf(ChangeRecord("A", "D", 31, "2026-12-10")),
        achievements = listOf(Achievement("first_lesson", 5)),
        completions = listOf(LessonCompletion("g1u0l1", 1, 3, 2, 0), LessonCompletion("g1u0l2", 4, 4, 0, 0, skipped = true)),
        mySongs = listOf(MySong(3, "Campfire tune", 90, 3, "G | C | D | G", 1_800_000_000_000)),
    )

    @Test
    fun `a backup survives the round trip`() {
        val text = BackupCodec.encode(backup)
        assertEquals(backup, BackupCodec.decode(text))
        assertTrue(text.contains("\"app\": \"Guitaringo\""))
        assertTrue(text.contains("\"version\": 2"))
        assertEquals("1 lesson, 40 XP, 1 day with the goal met, 1 song of your own", backup.summary)
    }

    @Test
    fun `missing fields from older backups get defaults`() {
        val old = """{"app":"Guitaringo","version":1,"exportedAt":5,"settings":{"dailyGoalMinutes":5},"futureField":true}"""
        val b = BackupCodec.decode(old)
        assertEquals(5, b.settings.dailyGoalMinutes)
        assertTrue(b.settings.soundEffects)
        assertTrue(b.units.isEmpty())
    }

    @Test
    fun `other files are refused with a readable message`() {
        val notOurs = assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("""{"hello": 1}""") }
        assertEquals("This file isn't a Guitaringo backup.", notOurs.message)
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("not json at all") }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode("""{"app":"Something else","version":1,"exportedAt":5,"settings":{}}""")
        }
        val newer = assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode("""{"app":"Guitaringo","version":99,"exportedAt":5,"settings":{}}""")
        }
        assertTrue(newer.message!!.contains("newer version"))
    }
}
