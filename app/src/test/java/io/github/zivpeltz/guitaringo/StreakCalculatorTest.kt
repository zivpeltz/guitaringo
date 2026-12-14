package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.domain.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {
    private val today = LocalDate.of(2026, 12, 14)
    private fun daysAgo(vararg n: Long) = n.map { today.minusDays(it) }.toSet()

    @Test
    fun `no practice means no streak`() {
        val s = StreakCalculator.compute(emptySet(), today)
        assertEquals(0, s.current)
        assertFalse(s.inDanger)
    }

    @Test
    fun `today not done yet keeps yesterday's streak alive but in danger`() {
        val s = StreakCalculator.compute(daysAgo(1, 2, 3), today)
        assertEquals(3, s.current)
        assertFalse(s.todayDone)
        assertTrue(s.inDanger)
    }

    @Test
    fun `today done extends the streak`() {
        val s = StreakCalculator.compute(daysAgo(0, 1, 2), today)
        assertEquals(3, s.current)
        assertTrue(s.todayDone)
        assertFalse(s.inDanger)
    }

    @Test
    fun `a missed day without a freeze resets the streak`() {
        val s = StreakCalculator.compute(daysAgo(0, 2, 3, 4), today)
        assertEquals(1, s.current)
        assertEquals(3, s.longest)
    }

    @Test
    fun `seven days earn a freeze that covers the next missed day`() {
        // Days 10..4 ago = 7 in a row (earns a freeze), 3 ago missed, 2..0 done.
        val met = daysAgo(10, 9, 8, 7, 6, 5, 4, 2, 1, 0)
        val s = StreakCalculator.compute(met, today)
        assertEquals(10, s.current)
        assertEquals(0, s.freezes)
        assertEquals(daysAgo(3), s.frozenDays)
    }

    @Test
    fun `freezes cap at two`() {
        val met = (0L..29L).map { today.minusDays(it) }.toSet()
        assertEquals(StreakCalculator.MAX_FREEZES, StreakCalculator.compute(met, today).freezes)
    }

    @Test
    fun `two missed days need two freezes`() {
        // 14 days in a row earns 2 freezes, then 2 missed days use both.
        val met = (4L..17L).map { today.minusDays(it) }.toSet() + daysAgo(1, 0)
        val s = StreakCalculator.compute(met, today)
        assertEquals(16, s.current)
        assertEquals(0, s.freezes)
    }
}
