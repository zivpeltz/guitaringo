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

    fun submit(correct: Boolean) {
        val i = queue.removeFirstOrNull() ?: return
        step++
        if (correct || !exercises[i].gradable) {
            completed += i
        } else {
            missed += i
            queue.addLast(i)
        }
    }

    fun xp(): Int = XpRules.lessonXp(exercises, missed)
}

object XpRules {
    const val LESSON_COMPLETE = 10
    const val FIRST_TRY_CORRECT = 2
    const val PRACTICE_DONE = 5
    const val PERFECT_BONUS = 5

    fun lessonXp(exercises: List<Exercise>, missedIndices: Set<Int>): Int {
        var xp = LESSON_COMPLETE
        exercises.forEachIndexed { i, e ->
            when {
                e.gradable && i !in missedIndices -> xp += FIRST_TRY_CORRECT
                e is Exercise.Practice || e is Exercise.Changes -> xp += PRACTICE_DONE
            }
        }
        if (missedIndices.isEmpty() && exercises.any { it.gradable }) xp += PERFECT_BONUS
        return xp
    }
}
