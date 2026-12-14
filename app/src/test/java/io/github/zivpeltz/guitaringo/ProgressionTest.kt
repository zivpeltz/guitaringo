package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.data.curriculum.CourseUnit
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.data.curriculum.Lesson
import io.github.zivpeltz.guitaringo.data.db.LessonCompletion
import io.github.zivpeltz.guitaringo.data.db.UnitProgress
import io.github.zivpeltz.guitaringo.domain.AchievementStats
import io.github.zivpeltz.guitaringo.domain.Achievements
import io.github.zivpeltz.guitaringo.domain.LessonState
import io.github.zivpeltz.guitaringo.domain.PathLogic
import io.github.zivpeltz.guitaringo.domain.ReviewBuilder
import io.github.zivpeltz.guitaringo.domain.XpRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ProgressionTest {
    private val quiz = Exercise.Choice("q", listOf("a", "b"), 0)
    private val drill = Exercise.Changes(listOf("D", "A"))
    private fun unit(id: String, vararg lessons: String) =
        CourseUnit(id, 1, id, "", null, lessons.map { Lesson(it, it, listOf(Exercise.Info("i", "t"), quiz, drill)) })

    private val units = listOf(unit("u1", "a", "b"), unit("u2", "c", "d"), unit("u3", "e"))
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day
    private fun done(vararg ids: String, times: Int = 1, at: Long = now) =
        ids.associateWith { LessonCompletion(it, at, at, times, 0) }

    @Test
    fun `units and lessons unlock in order`() {
        val s = PathLogic.statuses(units, done("a"), emptyMap(), now)
        assertEquals(listOf(LessonState.Done, LessonState.Available), s[0].lessonStates)
        assertFalse(s[1].unlocked)
        assertEquals(listOf(LessonState.Locked, LessonState.Locked), s[1].lessonStates)
        assertEquals("b", PathLogic.nextLesson(s)?.second?.id)
    }

    @Test
    fun `finishing a unit opens the next, and manual unlock skips ahead`() {
        val s = PathLogic.statuses(units, done("a", "b"), mapOf("u3" to UnitProgress("u3", unlocked = true)), now)
        assertTrue(s[0].complete)
        assertTrue(s[1].unlocked)
        assertTrue(s[2].unlocked)
        assertEquals(LessonState.Available, s[2].lessonStates[0])
    }

    @Test
    fun `crowns count full rounds and stale units need review`() {
        val s = PathLogic.statuses(units, done("a", "b", times = 2, at = now - 12 * day), emptyMap(), now)
        assertEquals(2, s[0].crowns)
        assertEquals(12L, s[0].daysSincePractice)
        assertTrue(s[0].needsReview)
        val fresh = PathLogic.statuses(units, done("a", "b", times = 5), emptyMap(), now)
        assertEquals(PathLogic.MAX_CROWNS, fresh[0].crowns)
        assertFalse(fresh[0].needsReview)
    }

    @Test
    fun `review only uses finished lessons and ends with one drill`() {
        val completions = done("a", "b", "c")
        val s = PathLogic.statuses(units, completions, emptyMap(), now)
        val items = ReviewBuilder.build(s, completions.keys, random = Random(1))
        assertEquals(3, items.count { it.exercise.gradable }) // one quiz per finished lesson
        assertTrue(items.last().exercise is Exercise.Changes)
        assertTrue(items.all { it.lessonId in completions.keys })
        val onlyU2 = ReviewBuilder.build(s, completions.keys, onlyUnit = "u2", random = Random(1))
        assertTrue(onlyU2.all { it.unitId == "u2" })
        assertTrue(ReviewBuilder.build(s, emptySet()).isEmpty())
    }

    @Test
    fun `levels need 100 more XP each time`() {
        assertEquals(1, XpRules.level(0).level)
        assertEquals(1, XpRules.level(99).level)
        assertEquals(2, XpRules.level(100).level)
        assertEquals(3, XpRules.level(300).level)
        assertEquals(50, XpRules.level(350).xpIntoLevel)
        assertEquals(300, XpRules.level(350).xpForNext)
        assertEquals(0, XpRules.freePracticeXp(59))
        assertEquals(XpRules.FREE_PRACTICE_MAX_XP, XpRules.freePracticeXp(5 * 3600))
    }

    @Test
    fun `achievements follow the stats`() {
        val none = AchievementStats(0, 0, 0, 0, 0, 0, emptySet(), mapOf(1 to setOf("g1u0")))
        assertTrue(Achievements.earned(none).isEmpty())
        val some = AchievementStats(12, 1, 8, 31, 1200, 4000, setOf("g1u0", "g1u6"), mapOf(1 to setOf("g1u0", "g1u6"), 2 to setOf("g2u0")), songsCompleted = 1, bestRhythmPercent = 92)
        assertEquals(
            setOf(
                "first_lesson", "lessons_10", "perfect", "streak_3", "streak_7", "changes_20", "changes_30",
                "xp_100", "xp_1000", "practice_1h", "all_8_chords", "grade_1", "first_song", "on_the_beat",
            ),
            Achievements.earned(some),
        )
        assertTrue(Achievements.earned(some).all { Achievements.def(it) != null })
    }
}
