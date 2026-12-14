package io.github.zivpeltz.guitaringo.domain

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

object Tuning {
    data class GuitarString(
        /** 6 = thickest (low E) … 1 = thinnest (high E). */
        val number: Int,
        val midi: Int,
    ) {
        val frequency: Double get() = midiToFrequency(midi.toDouble())
        val name: String get() = noteName(midi)
        val letter: String get() = ChordTheory.NOTE_NAMES[midi % 12]
    }

    /** Standard tuning E2 A2 D3 G3 B3 E4, thickest string first. */
    val STANDARD = listOf(GuitarString(6, 40), GuitarString(5, 45), GuitarString(4, 50), GuitarString(3, 55), GuitarString(2, 59), GuitarString(1, 64))

    /** Within this many cents counts as in tune. */
    const val IN_TUNE_CENTS = 5.0

    fun frequencyToMidi(f: Double): Double = 69 + 12 * ln(f / 440.0) / ln(2.0)
    fun midiToFrequency(m: Double): Double = 440.0 * 2.0.pow((m - 69) / 12)
    fun noteName(midi: Int): String = ChordTheory.NOTE_NAMES[midi % 12] + (midi / 12 - 1)
    fun cents(f: Double, reference: Double): Double = 1200 * ln(f / reference) / ln(2.0)

    data class Reading(
        val frequency: Double,
        /** The nearest note of any kind, e.g. "A2". */
        val note: String,
        /** The guitar string this is closest to. */
        val string: GuitarString,
        /** How far from that string's target, in cents (negative = too low). */
        val cents: Double,
    ) {
        val inTune: Boolean get() = abs(cents) <= IN_TUNE_CENTS
    }

    fun read(frequency: Double): Reading {
        val midi = frequencyToMidi(frequency)
        val string = STANDARD.minBy { abs(midi - it.midi) }
        return Reading(frequency, noteName(midi.roundToInt()), string, (midi - string.midi) * 100)
    }
}
