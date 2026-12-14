package io.github.zivpeltz.guitaringo.domain

import io.github.zivpeltz.guitaringo.data.curriculum.Exercise

/**
 * Runs one lesson: hands out exercises in order and puts missed gradable ones back at the end
 * of the queue. There are no hearts: a lesson always ends once everything has been answered right.
 */
class LessonEngine(private val exercises: List<Exercise>) {
    init {
        require(exercises.isNotEmpty()) { "A lesson needs at least one exercise" }
    }

    private val queue = ArrayDeque(exercises.indices.toList())
    private val completed = mutableSetOf<Int>()
    private val missed = mutableSetOf<Int>()
    private val skipped = mutableSetOf<Int>()

    /** Number of answers given so far. Changes on every submit, so the UI can key on it. */
    var step = 0
        private set

    val currentIndex: Int? get() = queue.firstOrNull()
    val current: Exercise? get() = currentIndex?.let(exercises::get)
    val isFinished: Boolean get() = queue.isEmpty()
    val progress: Float get() = completed.size / exercises.size.toFloat()

    /** True if the current exercise was missed before (it's a retry). */
    val isRetry: Boolean get() = currentIndex in missed

    /** Gradable exercises missed at least once. */
    val mistakes: Int get() = missed.size
    val gradableCount: Int get() = exercises.count { it.gradable }

    /** [skipped] = the user chose to skip a practice step; it earns no XP. */
    fun submit(correct: Boolean, skipped: Boolean = false) {
        val i = queue.removeFirstOrNull() ?: return
        step++
        if (skipped) this.skipped += i
        if (correct || !exercises[i].gradable) {
            completed += i
        } else {
            missed += i
            queue.addLast(i)
        }
    }

    fun xp(): Int = XpRules.lessonXp(exercises, missed, skipped)
}

data class Level(val level: Int, val xpIntoLevel: Int, val xpForNext: Int)

object XpRules {
    const val LESSON_COMPLETE = 10
    const val FREE_PRACTICE_MAX_XP = 60

    /** Free practice: 1 XP per full minute, capped per session. */
    fun freePracticeXp(seconds: Int): Int = (seconds / 60).coerceIn(0, FREE_PRACTICE_MAX_XP)

    /** Level 1 starts at 0 XP; each level needs 100 XP more than the one before (100, 200, 300…). */
    fun level(totalXp: Int): Level {
        var level = 1
        var floor = 0
        while (totalXp >= floor + 100 * level) {
            floor += 100 * level
            level++
        }
        return Level(level, totalXp - floor, 100 * level)
    }

    const val FIRST_TRY_CORRECT = 2
    const val PRACTICE_DONE = 5
    const val PERFECT_BONUS = 5

    fun lessonXp(exercises: List<Exercise>, missedIndices: Set<Int>, skippedIndices: Set<Int> = emptySet()): Int {
        var xp = LESSON_COMPLETE
        exercises.forEachIndexed { i, e ->
            when {
                e.gradable && i !in missedIndices -> xp += FIRST_TRY_CORRECT
                (e is Exercise.Practice || e is Exercise.Changes || e is Exercise.ChordCheck) && i !in skippedIndices -> xp += PRACTICE_DONE
            }
        }
        if (missedIndices.isEmpty() && exercises.any { it.gradable }) xp += PERFECT_BONUS
        return xp
    }
}
