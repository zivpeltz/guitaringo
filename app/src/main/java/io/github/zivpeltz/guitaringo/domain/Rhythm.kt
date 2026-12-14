package io.github.zivpeltz.guitaringo.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** How well strums lined up with the beat. */
data class RhythmResult(
    /** Beats in the exercise. */
    val beats: Int,
    /** Beats with a strum close enough to count. */
    val onBeat: Int,
    /** Strums between the first and last beat that didn't land on one. */
    val extra: Int,
    /** Typical distance of a strum from the beat, in ms (RMS). */
    val spreadMs: Int,
) {
    val percent: Int get() = if (beats == 0) 0 else onBeat * 100 / beats

    val verdict: String
        get() = when {
            onBeat == 0 -> "The mic didn't hear any strums on the beat. Strum a little harder, or hold the phone closer."
            percent >= 90 -> "Rock solid. You're locked to the beat."
            percent >= 70 -> "Good timing. A few strums drifted."
            percent >= 40 -> "Getting there. Try it slower and count out loud."
            else -> "Tricky one. Lower the tempo until it feels easy, then build up."
        }
}

/**
 * Scores strums against a steady beat. Phones add an unknown delay between the speaker and the
 * microphone, so the scorer first finds the player's consistent offset from the beat and removes it:
 * what counts is being steady, not how late the phone heard you.
 */
object RhythmScorer {
    /** Most strums can be this far from the beat (after removing the offset) and still count. */
    fun tolerance(period: Double): Double = minOf(0.07, period * 0.2)

    /**
     * [onsets] and [firstBeat] are seconds on the same clock; [firstBeat] may be off by the phone's
     * latency. [period] = seconds per beat.
     */
    fun score(onsets: List<Double>, firstBeat: Double, period: Double, beats: Int): RhythmResult {
        val inWindow = onsets.filter { it >= firstBeat - period / 2 && it < firstBeat + beats * period + period / 2 }
        if (inWindow.isEmpty() || beats <= 0) return RhythmResult(beats, 0, inWindow.size, 0)

        // Typical offset: circular mean of the strums' phase within the beat, then a median for robustness.
        var s = 0.0
        var c = 0.0
        for (t in inWindow) {
            val angle = 2 * PI * (t - firstBeat) / period
            s += sin(angle)
            c += cos(angle)
        }
        var offset = atan2(s, c) / (2 * PI) * period // (-P/2, P/2]
        // Latency makes strums late, not early: prefer reading a big offset as "late".
        if (offset < -period / 3) offset += period
        val deviations = inWindow.map { deviation(it, firstBeat + offset, period) }
        offset += deviations.sorted()[deviations.size / 2]

        val tol = tolerance(period)
        val best = HashMap<Int, Double>() // beat -> deviation of the closest strum
        var extra = 0
        for (t in inWindow) {
            val rel = t - firstBeat - offset
            val k = (rel / period).roundToInt()
            val d = rel - k * period
            // Before the first beat or after the last (a final chord, say) doesn't count either way.
            if (k < 0 || k >= beats || (k == beats - 1 && d > tol)) continue
            if (abs(d) > tol) {
                extra++
                continue
            }
            val old = best[k]
            if (old == null) {
                best[k] = d
            } else {
                extra++
                if (abs(d) < abs(old)) best[k] = d
            }
        }
        val devs = best.values
        val spread = if (devs.isEmpty()) 0.0 else sqrt(devs.sumOf { it * it } / devs.size)
        return RhythmResult(beats, best.size, extra, (spread * 1000).roundToInt())
    }

    private fun deviation(t: Double, grid: Double, period: Double): Double {
        val rel = t - grid
        return rel - (rel / period).roundToInt() * period
    }
}

/** Works out a tempo from taps on a button. */
class TapTempo(private val maxGapMs: Long = 2000) {
    private val taps = ArrayDeque<Long>()

    /** Returns the tempo once there are at least two taps close enough together. */
    fun tap(nowMs: Long): Int? {
        if (taps.isNotEmpty() && nowMs - taps.last() > maxGapMs) taps.clear()
        taps.addLast(nowMs)
        if (taps.size > 6) taps.removeFirst()
        if (taps.size < 2) return null
        val gaps = taps.zipWithNext { a, b -> b - a }.sorted()
        val median = gaps[gaps.size / 2].coerceAtLeast(1)
        return (60_000.0 / median).roundToInt().coerceIn(MIN_BPM, MAX_BPM)
    }

    companion object {
        const val MIN_BPM = 40
        const val MAX_BPM = 208
    }
}
