package io.github.zivpeltz.guitaringo.domain

import io.github.zivpeltz.guitaringo.data.curriculum.Chord

object ChordTheory {
    val NOTE_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    /** Pitch classes of the open strings in standard tuning, low E first (C = 0). */
    private val OPEN_STRINGS = listOf(4, 9, 2, 7, 11, 4)

    private val OPEN_MIDI = listOf(40, 45, 50, 55, 59, 64)

    /** MIDI note of each played string (index 0 = low E), skipping muted strings. */
    fun midiNotes(chord: Chord): Map<Int, Int> =
        chord.frets.withIndex().filter { it.value >= 0 }.associate { (string, fret) -> string to OPEN_MIDI[string] + fret }

    /** The pitch classes a chord fingering sounds. Phase 5's chord checker matches against these. */
    fun pitchClasses(chord: Chord): Set<Int> =
        chord.frets.withIndex()
            .filter { it.value >= 0 }
            .map { (string, fret) -> (OPEN_STRINGS[string] + fret) % 12 }
            .toSet()

    /** Note names in the chord, ordered from the lowest played string up, without repeats. */
    fun noteNames(chord: Chord): List<String> =
        chord.frets.withIndex()
            .filter { it.value >= 0 }
            .map { (string, fret) -> NOTE_NAMES[(OPEN_STRINGS[string] + fret) % 12] }
            .distinct()
}
