package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.data.curriculum.CourseUnit
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.data.curriculum.Lesson
import io.github.zivpeltz.guitaringo.data.db.LessonCompletion
import io.github.zivpeltz.guitaringo.domain.AchievementStats
import io.github.zivpeltz.guitaringo.domain.Achievements
import io.github.zivpeltz.guitaringo.domain.LessonState
import io.github.zivpeltz.guitaringo.domain.PathLogic
import io.github.zivpeltz.guitaringo.domain.ReviewBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Phase 8a: jumping ahead, the quick check, and what skipped lessons count for. */
class SkipAheadTest {
    private fun quiz(n: Int) = Exercise.Choice("q$n", listOf("a", "b"), 0)
    private fun unit(id: String, vararg lessons: String) =
        CourseUnit(id, 1, id, "", null, lessons.map { Lesson(it, it, listOf(Exercise.Info("i", "t"), quiz(1), quiz(2))) })

    private val units = listOf(unit("u1", "a", "b"), unit("u2", "c", "d"), unit("u3", "e", "f"))
    private val now = 1_000_000L
    private fun skipped(vararg ids: String) = ids.associateWith { LessonCompletion(it, now, now, 0, 0, skipped = true) }
    private fun done(vararg ids: String) = ids.associateWith { LessonCompletion(it, now, now, 1, 0) }

    @Test
    fun `skipping marks only earlier lessons that aren't done`() {
        assertEquals(listOf("a", "b", "c", "d"), PathLogic.lessonsToSkip(units, emptySet(), "e"))
        assertEquals(listOf("b", "d"), PathLogic.lessonsToSkip(units, setOf("a", "c"), "e"))
        assertEquals(emptyList<String>(), PathLogic.lessonsToSkip(units, emptySet(), "a"))
        assertEquals(listOf("a", "b", "c"), PathLogic.lessonsToSkip(units, emptySet(), "d"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `skipping to an unknown lesson fails`() {
        PathLogic.lessonsToSkip(units, emptySet(), "zzz")
    }

    @Test
    fun `skipped lessons look skipped but open what comes next`() {
        val s = PathLogic.statuses(units, skipped("a", "b", "c") + done("d"), emptyMap(), now)
        assertEquals(listOf(LessonState.Skipped, LessonState.Skipped), s[0].lessonStates)
        assertEquals(listOf(LessonState.Skipped, LessonState.Done), s[1].lessonStates)
        assertTrue(s[2].unlocked)
        assertEquals(LessonState.Available, s[2].lessonStates[0])
        assertEquals(2, s[0].skippedCount)
        // A skipped unit is "finished" for unlocking but earns no crowns.
        assertEquals(0, s[0].crowns)
        assertEquals("e", PathLogic.nextLesson(s)?.second?.id)
    }

    @Test
    fun `the quick check only asks about lessons before the target`() {
        val items = ReviewBuilder.placement(units, "e", Random(1))
        assertEquals(ReviewBuilder.PLACEMENT_ITEMS, items.size)
        assertTrue(items.all { it.lessonId in setOf("a", "b", "c", "d") })
        assertEquals(items.size, items.distinctBy { it.lessonId to it.index }.size)
        // Too little before the second lesson for a real check.
        assertTrue(ReviewBuilder.placement(units, "b", Random(1)).size < 4)
        assertTrue(ReviewBuilder.placement(units, "a", Random(1)).isEmpty())
    }

    @Test
    fun `a grade badge needs its exam passed for real`() {
        val grade = mapOf(1 to setOf("u1"))
        val stats = AchievementStats(1, 0, 0, 0, 0, 0, setOf("u1"), grade)
        assertTrue("grade_1" in Achievements.earned(stats))
        assertFalse("grade_1" in Achievements.earned(stats.copy(examsPassed = emptySet())))
        assertTrue("grade_1" in Achievements.earned(stats.copy(examsPassed = setOf(1))))
    }
}
