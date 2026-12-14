package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.domain.LessonEngine
import io.github.zivpeltz.guitaringo.domain.XpRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonEngineTest {
    private val info = Exercise.Info("t", "x")
    private fun quiz(n: Int) = Exercise.Choice("q$n", listOf("a", "b"), 0)
    private val practice = Exercise.Practice("p", "x", 60)

    @Test
    fun `missed quiz goes to the back of the queue`() {
        val q1 = quiz(1)
        val q2 = quiz(2)
        val engine = LessonEngine(listOf(q1, q2))
        engine.submit(false)
        assertEquals(q2, engine.current)
        assertEquals(0f, engine.progress)
        engine.submit(true)
        assertEquals(q1, engine.current)
        assertTrue(engine.isRetry)
        engine.submit(true)
        assertTrue(engine.isFinished)
        assertEquals(1, engine.mistakes)
        assertEquals(1f, engine.progress)
    }

    @Test
    fun `non-gradable steps are never re-queued`() {
        val engine = LessonEngine(listOf(info, practice))
        engine.submit(false)
        engine.submit(false)
        assertTrue(engine.isFinished)
        assertEquals(0, engine.mistakes)
    }

    @Test
    fun `xp rewards first-try answers, practice and perfect runs`() {
        val perfect = LessonEngine(listOf(info, quiz(1), quiz(2), practice))
        repeat(4) { perfect.submit(true) }
        assertEquals(
            XpRules.LESSON_COMPLETE + 2 * XpRules.FIRST_TRY_CORRECT + XpRules.PRACTICE_DONE + XpRules.PERFECT_BONUS,
            perfect.xp(),
        )

        val sloppy = LessonEngine(listOf(quiz(1), quiz(2)))
        sloppy.submit(false)
        sloppy.submit(true)
        sloppy.submit(true)
        assertEquals(XpRules.LESSON_COMPLETE + XpRules.FIRST_TRY_CORRECT, sloppy.xp())
    }

    @Test
    fun `step counts every answer`() {
        val engine = LessonEngine(listOf(quiz(1)))
        engine.submit(false)
        engine.submit(true)
        assertEquals(2, engine.step)
        assertFalse(engine.isRetry)
    }

    @Test
    fun `skipped practice earns no practice xp`() {
        val engine = LessonEngine(listOf(practice, info))
        engine.submit(false, skipped = true)
        engine.submit(true)
        assertTrue(engine.isFinished)
        assertEquals(XpRules.LESSON_COMPLETE, engine.xp())
    }
}
