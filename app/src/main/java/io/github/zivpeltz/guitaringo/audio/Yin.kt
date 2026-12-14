package io.github.zivpeltz.guitaringo.audio

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * YIN pitch detection (de Cheveigné & Kawahara, 2002): finds the period where the signal best
 * matches a shifted copy of itself. Good at avoiding octave errors on guitar, whose low strings
 * often have a weaker fundamental than their second harmonic.
 */
class Yin(
    private val sampleRate: Int,
    minFrequency: Double = 60.0,
    maxFrequency: Double = 1200.0,
    private val threshold: Double = 0.15,
) {
    private val tauMin = floor(sampleRate / maxFrequency).toInt().coerceAtLeast(2)
    private val tauMax = ceil(sampleRate / minFrequency).toInt()

    data class Result(val frequency: Double, /** 0–1, higher is more periodic. */ val confidence: Double)

    /** Frames must be longer than the longest period searched (sampleRate / minFrequency). */
    fun detect(frame: FloatArray): Result? {
        val window = frame.size - tauMax
        require(window > tauMax / 2) { "Frame too short for the lowest frequency" }
        val diff = DoubleArray(tauMax + 1)
        for (tau in 1..tauMax) {
            var sum = 0.0
            for (i in 0 until window) {
                val d = (frame[i] - frame[i + tau]).toDouble()
                sum += d * d
            }
            diff[tau] = sum
        }
        // Cumulative mean normalised difference.
        val cmnd = DoubleArray(tauMax + 1)
        cmnd[0] = 1.0
        var running = 0.0
        for (tau in 1..tauMax) {
            running += diff[tau]
            cmnd[tau] = if (running == 0.0) 1.0 else diff[tau] * tau / running
        }
        // First dip below the threshold, then walk down to its bottom.
        var tau = tauMin
        var found = -1
        while (tau <= tauMax) {
            if (cmnd[tau] < threshold) {
                while (tau + 1 <= tauMax && cmnd[tau + 1] < cmnd[tau]) tau++
                found = tau
                break
            }
            tau++
        }
        if (found < 0) return null
        // Parabolic interpolation for sub-sample accuracy.
        val refined = if (found in 1 until tauMax) {
            val s0 = cmnd[found - 1]
            val s1 = cmnd[found]
            val s2 = cmnd[found + 1]
            val denom = s0 + s2 - 2 * s1
            if (denom != 0.0) found + (s0 - s2) / (2 * denom) else found.toDouble()
        } else found.toDouble()
        return Result(sampleRate / refined, (1 - cmnd[found]).coerceIn(0.0, 1.0))
    }

    companion object {
        fun rms(frame: FloatArray): Double {
            var sum = 0.0
            for (s in frame) sum += s * s
            return sqrt(sum / frame.size)
        }
    }
}
