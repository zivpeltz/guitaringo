package io.github.zivpeltz.guitaringo.domain

import io.github.zivpeltz.guitaringo.data.curriculum.CourseUnit
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import kotlin.random.Random

/** One review question, remembering where it came from. */
data class ReviewItem(val exercise: Exercise, val lessonId: String, val index: Int, val unitId: String)

/**
 * Spaced repetition, kept simple: a review mixes quiz questions from finished lessons, picking
 * more often from units that haven't been practised for a while, and ends with one chord check and one changes drill.
 */
object ReviewBuilder {
    const val QUIZ_ITEMS = 7

    fun build(
        statuses: List<UnitStatus>,
        completedLessons: Set<String>,
        onlyUnit: String? = null,
        random: Random = Random.Default,
    ): List<ReviewItem> {
        val weighted = statuses
            .filter { onlyUnit == null || it.unit.id == onlyUnit }
            .flatMap { status ->
                // Older practice = higher weight, capped so one stale unit doesn't take over.
                val weight = 1.0 + (status.daysSincePractice ?: 0L).coerceAtMost(30L)
                status.unit.lessons
                    .filter { it.id in completedLessons }
                    .flatMap { lesson ->
                        lesson.exercises.mapIndexedNotNull { i, e ->
                            if (e.gradable || e is Exercise.Changes || e is Exercise.ChordCheck) ReviewItem(e, lesson.id, i, status.unit.id) to weight
                            else null
                        }
                    }
            }
        val quizzes = sample(weighted.filter { it.first.exercise.gradable }, QUIZ_ITEMS, random)
        val check = sample(weighted.filter { it.first.exercise is Exercise.ChordCheck }, 1, random)
        val drill = sample(weighted.filter { it.first.exercise is Exercise.Changes }, 1, random)
        return quizzes + check + drill
    }

    /**
     * A quick check before jumping to [targetLessonId]: [PLACEMENT_ITEMS] quiz questions from the
     * lessons that would be skipped, leaning towards the most recent ones.
     */
    fun placement(units: List<CourseUnit>, targetLessonId: String, random: Random = Random.Default): List<ReviewItem> {
        val before = mutableListOf<Pair<ReviewItem, Double>>()
        var position = 0
        loop@ for (unit in units) {
            for (lesson in unit.lessons) {
                if (lesson.id == targetLessonId) break@loop
                position++
                lesson.exercises.forEachIndexed { i, e ->
                    if (e.gradable) before += ReviewItem(e, lesson.id, i, unit.id) to position.toDouble()
                }
            }
        }
        return sample(before, PLACEMENT_ITEMS, random)
    }

    const val PLACEMENT_ITEMS = 8

    /** Weighted sampling without replacement. */
    private fun <T> sample(items: List<Pair<T, Double>>, count: Int, random: Random): List<T> {
        val pool = items.toMutableList()
        val out = mutableListOf<T>()
        while (out.size < count && pool.isNotEmpty()) {
            var r = random.nextDouble() * pool.sumOf { it.second }
            val index = pool.indexOfFirst { r -= it.second; r <= 0 }.takeIf { it >= 0 } ?: pool.lastIndex
            out += pool.removeAt(index).first
        }
        return out
    }
}
