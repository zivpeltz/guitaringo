package io.github.zivpeltz.guitaringo.domain

import io.github.zivpeltz.guitaringo.data.curriculum.CourseUnit
import io.github.zivpeltz.guitaringo.data.curriculum.Lesson
import io.github.zivpeltz.guitaringo.data.db.LessonCompletion
import io.github.zivpeltz.guitaringo.data.db.UnitProgress

enum class LessonState { Locked, Available, Done, Skipped }

data class UnitStatus(
    val unit: CourseUnit,
    val unlocked: Boolean,
    val lessonStates: List<LessonState>,
    /** 0–3: how many full rounds of the unit's lessons are done. */
    val crowns: Int,
    val complete: Boolean,
    /** Lessons marked as skipped rather than done. */
    val skippedCount: Int = 0,
    /** Whole days since anything in this unit was practised, or null if never. */
    val daysSincePractice: Long?,
) {
    /** Complete units fade if they aren't practised: time for a review. */
    val needsReview: Boolean
        get() = complete && (daysSincePractice ?: 0) >= PathLogic.REVIEW_AFTER_DAYS
}

/**
 * Unlocking rules: units open in order once the previous unit is finished (or when unlocked by
 * hand, for people who already know the material). Inside a unit, lessons open in order.
 */
object PathLogic {
    const val REVIEW_AFTER_DAYS = 10
    const val MAX_CROWNS = 3
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun statuses(
        units: List<CourseUnit>,
        completions: Map<String, LessonCompletion>,
        unitProgress: Map<String, UnitProgress>,
        nowMillis: Long,
    ): List<UnitStatus> {
        var previousComplete = true
        return units.map { unit ->
            val done = unit.lessons.map { it.id in completions }
            val complete = done.all { it }
            val unlocked = previousComplete || unitProgress[unit.id]?.unlocked == true || done.any { it }
            val states = unit.lessons.mapIndexed { i, _ ->
                when {
                    completions[unit.lessons[i].id]?.skipped == true -> LessonState.Skipped
                    done[i] -> LessonState.Done
                    unlocked && (i == 0 || done[i - 1]) -> LessonState.Available
                    else -> LessonState.Locked
                }
            }
            val crowns = if (complete) {
                unit.lessons.minOf { completions.getValue(it.id).timesCompleted }.coerceAtMost(MAX_CROWNS)
            } else 0
            val lastPracticed = listOfNotNull(
                unitProgress[unit.id]?.lastPracticedAt,
                unit.lessons.mapNotNull { completions[it.id]?.lastCompletedAt }.maxOrNull(),
            ).maxOrNull()
            previousComplete = complete
            UnitStatus(
                unit = unit,
                unlocked = unlocked,
                lessonStates = states,
                crowns = crowns,
                complete = complete,
                skippedCount = unit.lessons.count { completions[it.id]?.skipped == true },
                daysSincePractice = lastPracticed?.let { ((nowMillis - it) / DAY_MS).coerceAtLeast(0) },
            )
        }
    }

    /** The first lesson that's open but not done yet. */
    fun nextLesson(statuses: List<UnitStatus>): Pair<CourseUnit, Lesson>? {
        for (s in statuses) {
            val i = s.lessonStates.indexOf(LessonState.Available)
            if (i >= 0) return s.unit to s.unit.lessons[i]
        }
        return null
    }

    /**
     * Lessons to mark as skipped when jumping to [lessonId]: every earlier lesson in the course
     * that isn't in [done] yet. Throws for an unknown lesson.
     */
    fun lessonsToSkip(units: List<CourseUnit>, done: Set<String>, lessonId: String): List<String> {
        val lessons = units.flatMap { it.lessons }
        val target = lessons.indexOfFirst { it.id == lessonId }
        require(target >= 0) { "Unknown lesson $lessonId" }
        return lessons.take(target).map { it.id }.filter { it !in done }
    }
}
