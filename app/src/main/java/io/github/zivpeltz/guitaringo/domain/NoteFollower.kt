package io.github.zivpeltz.guitaringo.domain

import kotlin.math.abs

/**
 * Follows a player through a list of target notes (MIDI numbers) from pitch readings. A note counts
 * once it has been heard [confirm] readings in a row. Pitch detectors sometimes report a note an
 * octave off, so that's accepted too, unless the previous note had the same name (a ringing low A
 * mustn't count as the next, higher A).
 */
class NoteFollower(private val targets: List<Int>, private val confirm: Int = 2) {
    var index = 0
        private set
    private var streak = 0

    val done: Boolean get() = index >= targets.size

    /** [midi] = detected pitch as a fractional MIDI number, or null for silence. True if it moved on. */
    fun update(midi: Double?): Boolean {
        if (done || midi == null) {
            streak = 0
            return false
        }
        if (!matches(midi)) {
            streak = 0
            return false
        }
        if (++streak < confirm) return false
        index++
        streak = 0
        return true
    }

    /** Moves past the current note without hearing it. */
    fun skip() {
        if (!done) index++
        streak = 0
    }

    private fun matches(midi: Double): Boolean {
        val target = targets[index]
        if (abs(midi - target) < TOLERANCE) return true
        val previous = targets.getOrNull(index - 1)
        if (previous != null && previous % 12 == target % 12) return false
        return abs(midi - (target + 12)) < TOLERANCE || abs(midi - (target - 12)) < TOLERANCE
    }

    companion object {
        /** Half a semitone: anything closer to this note than its neighbours. */
        const val TOLERANCE = 0.5
    }
}
