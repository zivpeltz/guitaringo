package io.github.zivpeltz.guitaringo.audio

import io.github.zivpeltz.guitaringo.domain.Tuning
import kotlin.math.abs

/**
 * Smooths raw pitch readings: median of the last few, reset when the note jumps (a new string),
 * and holds the last value briefly through dropouts so the display doesn't flicker.
 */
class PitchTracker(private val size: Int = 5, private val holdFrames: Int = 8) {
    private val recent = ArrayDeque<Double>()
    private var missed = 0

    fun update(frequency: Double?): Double? {
        if (frequency == null) {
            missed++
            if (missed > holdFrames) recent.clear()
            return median()
        }
        missed = 0
        val current = median()
        if (current != null && abs(Tuning.cents(frequency, current)) > 150) recent.clear()
        recent.addLast(frequency)
        if (recent.size > size) recent.removeFirst()
        return median()
    }

    private fun median(): Double? = recent.sorted().let { if (it.isEmpty()) null else it[it.size / 2] }
}
