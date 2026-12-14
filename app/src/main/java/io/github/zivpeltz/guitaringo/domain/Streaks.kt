package io.github.zivpeltz.guitaringo.domain

import java.time.LocalDate

data class StreakState(
    /** Days in a row the daily goal was met (today counts once it's met). */
    val current: Int,
    val longest: Int,
    /** Streak freezes banked for future missed days. */
    val freezes: Int,
    /** Missed days that a freeze covered. */
    val frozenDays: Set<LocalDate>,
    val todayDone: Boolean,
) {
    /** There's a streak to lose and today's goal isn't met yet. */
    val inDanger: Boolean get() = current > 0 && !todayDone

    companion object {
        val NONE = StreakState(0, 0, 0, emptySet(), false)
    }
}

/**
 * Works out streaks by replaying history day by day, so no extra state has to be stored:
 * every [DAYS_PER_FREEZE] days of streak earns a freeze (up to [MAX_FREEZES]), and a missed day
 * uses one up automatically instead of breaking the streak. Today never breaks a streak: it is
 * still in progress.
 */
object StreakCalculator {
    const val MAX_FREEZES = 2
    const val DAYS_PER_FREEZE = 7

    fun compute(goalMetDays: Set<LocalDate>, today: LocalDate): StreakState {
        val start = goalMetDays.filter { !it.isAfter(today) }.minOrNull() ?: return StreakState.NONE
        var streak = 0
        var longest = 0
        var freezes = 0
        val frozen = mutableSetOf<LocalDate>()
        var day = start
        while (!day.isAfter(today)) {
            when {
                day in goalMetDays -> {
                    streak++
                    longest = maxOf(longest, streak)
                    if (streak % DAYS_PER_FREEZE == 0 && freezes < MAX_FREEZES) freezes++
                }
                day == today -> Unit
                streak > 0 && freezes > 0 -> {
                    freezes--
                    frozen += day
                }
                else -> streak = 0
            }
            day = day.plusDays(1)
        }
        return StreakState(streak, longest, freezes, frozen, today in goalMetDays)
    }
}
