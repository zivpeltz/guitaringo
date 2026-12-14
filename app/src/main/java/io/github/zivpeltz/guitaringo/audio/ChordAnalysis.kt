package io.github.zivpeltz.guitaringo.audio

import io.github.zivpeltz.guitaringo.data.curriculum.Chord
import io.github.zivpeltz.guitaringo.domain.ChordTheory
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 12-bin pitch-class profiles ("chroma"), index 0 = C. */
object Chroma {
    /**
     * Chroma from spectral peaks between [minHz] and [maxHz]. Each peak's frequency is refined by
     * quadratic interpolation, so even low notes land in the right semitone; peaks that fall between
     * semitones (noise, buzz) count less.
     */
    fun fromSpectrum(mag: DoubleArray, sampleRate: Int, fftSize: Int, minHz: Double = 75.0, maxHz: Double = 2500.0): DoubleArray {
        val chroma = DoubleArray(12)
        val binHz = sampleRate.toDouble() / fftSize
        val lo = ceil(minHz / binHz).toInt().coerceAtLeast(1)
        val hi = floor(maxHz / binHz).toInt().coerceAtMost(mag.size - 2)
        var peak = 0.0
        for (k in lo..hi) if (mag[k] > peak) peak = mag[k]
        if (peak == 0.0) return chroma
        val floorLevel = peak * 0.03
        for (k in lo..hi) {
            val m = mag[k]
            if (m <= floorLevel || m <= mag[k - 1] || m < mag[k + 1]) continue
            val a = ln(mag[k - 1] + 1e-12)
            val b = ln(m)
            val c = ln(mag[k + 1] + 1e-12)
            val denom = a - 2 * b + c
            val offset = if (denom != 0.0) (0.5 * (a - c) / denom).coerceIn(-0.5, 0.5) else 0.0
            val freq = (k + offset) * binHz
            val midi = 69 + 12 * ln(freq / 440.0) / ln(2.0)
            val nearest = midi.roundToInt()
            val deviation = abs(midi - nearest) // 0..0.5 semitones
            chroma[Math.floorMod(nearest, 12)] += sqrt(m) * (1 - deviation)
        }
        return normalize(chroma)
    }

    fun normalize(v: DoubleArray): DoubleArray {
        val n = sqrt(v.sumOf { it * it })
        return if (n == 0.0) v else DoubleArray(v.size) { v[it] / n }
    }

    fun cosine(a: DoubleArray, b: DoubleArray): Double {
        var dot = 0.0
        for (i in a.indices) dot += a[i] * b[i]
        return dot
    }
}

/** What the chord check heard, compared with what was asked for. */
data class ChordVerdict(
    val target: String,
    val correct: Boolean,
    /** Cosine similarity with the target, 0–1. */
    val score: Double,
    /** The best-matching chord, if it isn't the target. */
    val soundsLike: String?,
    /** Plain-language tips about strings and fingers. */
    val hints: List<String>,
)

/**
 * Matches chroma against templates built from each chord's real fingering: every played string
 * contributes its note plus the harmonics a guitar string really produces (octave, fifth above…).
 */
class ChordMatcher(private val chords: Map<String, Chord>) {
    private val templates = chords.mapValues { template(it.value) }

    fun rank(chroma: DoubleArray): List<Pair<String, Double>> =
        templates.map { (id, t) -> id to Chroma.cosine(chroma, t) }.sortedByDescending { it.second }

    fun judge(target: String, chroma: DoubleArray): ChordVerdict {
        val ranking = rank(chroma)
        val targetScore = ranking.first { it.first == target }.second
        val (best, bestScore) = ranking.first()
        val chord = chords.getValue(target)
        val template = templates.getValue(target)
        // A chord tone that's nearly silent (a dead or muted string) fails the check even if
        // the rest still looks most like the target.
        val missingTone = missingTones(chord, chroma, template).isNotEmpty()
        val correct = !missingTone && targetScore >= MIN_SCORE && (best == target || targetScore >= bestScore - TIE_MARGIN)
        val hints = if (correct) emptyList() else hints(chord, chroma, template)
        return ChordVerdict(target, correct, targetScore, best.takeIf { !correct && it != target && bestScore >= MIN_SCORE }, hints)
    }

    private fun missingTones(chord: Chord, chroma: DoubleArray, template: DoubleArray): List<Int> =
        ChordTheory.midiNotes(chord).values.map { it % 12 }.distinct().filter { chroma[it] < template[it] * MISSING_RATIO }

    private fun hints(chord: Chord, chroma: DoubleArray, template: DoubleArray): List<String> {
        val muted = mutableListOf<String>()
        val tips = mutableListOf<String>()
        val notes = ChordTheory.midiNotes(chord)
        val chordTones = notes.values.map { it % 12 }.toSet()
        for (pc in missingTones(chord, chroma, template)) {
            val name = ChordTheory.NOTE_NAMES[pc]
            val strings = notes.filterValues { it % 12 == pc }.keys
            val fretted = strings.filter { chord.frets[it] > 0 }
            tips += if (fretted.isNotEmpty()) {
                val s = fretted.first()
                "The $name sounds weak: check finger ${chord.fingers[s]} on the ${stringName(s)} string. Press just behind the fret."
            } else {
                "The $name sounds weak: let the open ${stringName(strings.first())} string ring. Arch your fingers so they don't touch it."
            }
        }
        for (pc in 0 until 12) {
            if (pc in chordTones || chroma[pc] - template[pc] < EXTRA) continue
            val name = ChordTheory.NOTE_NAMES[pc]
            val mutedString = chord.frets.indices.firstOrNull { chord.frets[it] < 0 && OPEN_MIDI[it] % 12 == pc }
            if (mutedString != null) {
                muted += "There's an extra $name: don't strum the ${stringName(mutedString)} string."
            } else {
                tips += "There's a stray $name: a finger may be on the wrong fret or string."
            }
        }
        // An extra open string is the most common and clearest fix, so it goes first.
        val all = muted + tips
        return all.ifEmpty { listOf("Strum all the strings of the chord evenly and let them ring.") }.take(2)
    }

    companion object {
        /** Similarity needed to accept a chord. */
        const val MIN_SCORE = 0.80
        /** A near-tie with a similar chord (e.g. A vs Asus2) still passes. */
        const val TIE_MARGIN = 0.01
        /** A chord tone below this share of its expected level counts as missing. */
        private const val MISSING_RATIO = 0.35
        private const val EXTRA = 0.22
        val OPEN_MIDI = intArrayOf(40, 45, 50, 55, 59, 64)

        /** Harmonics 1–6 of a string, as semitones above the note. */
        private val HARMONIC_SEMITONES = intArrayOf(0, 12, 19, 24, 28, 31)

        fun template(chord: Chord): DoubleArray {
            val t = DoubleArray(12)
            for (midi in ChordTheory.midiNotes(chord).values) {
                HARMONIC_SEMITONES.forEachIndexed { h, semis ->
                    t[(midi + semis) % 12] += 1.0 / (h + 1).toDouble().pow(0.8)
                }
            }
            return Chroma.normalize(t)
        }

        fun stringName(index: Int) = when (index) {
            0 -> "low E"
            5 -> "high E"
            else -> ChordTheory.NOTE_NAMES[OPEN_MIDI[index] % 12]
        }
    }
}

/**
 * Turns a stream of audio frames into "a chord was strummed, here's its chroma" events.
 * Tracks the room's noise floor, spots a strum by a jump in loudness, then averages the chroma
 * over the ringing part of the chord (skipping the noisy attack).
 */
class StrumListener(private val sampleRate: Int, private val fftSize: Int = FRAME, private val hop: Int = HOP) {
    private val fft = Fft(fftSize)
    private var noise = -1.0
    private val recentLevels = ArrayDeque<Double>()
    private var collecting = -1
    private val sum = DoubleArray(12)
    private var frames = 0
    private var cooldown = 0

    /** Loudness of the newest samples, for a level meter. */
    var level = 0.0
        private set

    /** Feed the next frame; returns averaged chroma when a strum has been heard. */
    fun process(frame: FloatArray): DoubleArray? {
        var e = 0.0
        for (i in frame.size - hop until frame.size) e += frame[i] * frame[i]
        level = sqrt(e / hop)
        if (noise < 0) noise = level.coerceAtLeast(1e-4)
        val previous = if (recentLevels.isEmpty()) level else recentLevels.average()
        recentLevels.addLast(level)
        if (recentLevels.size > 3) recentLevels.removeFirst()
        val gate = maxOf(noise * 4, MIN_GATE)

        if (collecting < 0) {
            // Follow the noise floor only while it's quiet.
            if (level < noise * 2) noise = noise * 0.95 + level * 0.05
            if (cooldown > 0) cooldown--
            if (cooldown == 0 && level > gate && level > previous * ONSET_RATIO) {
                collecting = 0
                sum.fill(0.0)
                frames = 0
            }
            return null
        }
        collecting++
        val settled = collecting > fftSize / hop // the whole frame is after the strum
        if (settled && level > gate * 0.5) {
            val c = Chroma.fromSpectrum(fft.magnitudes(frame), sampleRate, fftSize)
            for (i in 0 until 12) sum[i] += c[i]
            frames++
        }
        val done = frames >= FRAMES_PER_STRUM || (settled && level <= gate * 0.5)
        if (!done) return null
        collecting = -1
        cooldown = COOLDOWN_HOPS
        return if (frames >= 2) Chroma.normalize(sum.copyOf()) else null
    }

    companion object {
        const val FRAME = 8192
        const val HOP = 2048
        private const val MIN_GATE = 0.004
        private const val ONSET_RATIO = 1.8
        private const val FRAMES_PER_STRUM = 8
        private const val COOLDOWN_HOPS = 4
    }
}
