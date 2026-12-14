package io.github.zivpeltz.guitaringo.data.curriculum

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A barre: one finger pressing several strings at the same fret.
 * String indices run 0 (low E, thickest) to 5 (high e, thinnest).
 */
@Serializable
data class Barre(val fret: Int, val from: Int, val to: Int, val finger: Int = 1)

/**
 * A chord fingering. [frets] and [fingers] have one entry per string, low E first.
 * Fret -1 = don't play the string, 0 = play it open. Finger 0 = no finger, 1 = index … 4 = pinky.
 */
@Serializable
data class Chord(
    val id: String,
    val name: String,
    val quality: String,
    val frets: List<Int>,
    val fingers: List<Int>,
    val barre: Barre? = null,
    val grade: Int = 1,
) {
    val playedStrings: Int get() = frets.count { it >= 0 }
}

@Serializable
data class ChordFile(val chords: List<Chord>)

@Serializable
data class UnitFile(val units: List<CourseUnit>)

@Serializable
data class CourseUnit(
    val id: String,
    val grade: Int,
    val title: String,
    val description: String,
    /** Optional link to free external video lessons covering the same material. */
    val externalUrl: String? = null,
    val lessons: List<Lesson>,
)

@Serializable
data class Lesson(
    val id: String,
    val title: String,
    val exercises: List<Exercise>,
    /** An end-of-grade exam: only passes with at most [MAX_EXAM_MISTAKES] mistakes. */
    val exam: Boolean = false,
) {
    companion object {
        const val MAX_EXAM_MISTAKES = 2
    }
}

/** A note on the fretboard. Strings are numbered the way guitarists do: 6 = low E … 1 = high E. */
data class NotePosition(val string: Int, val fret: Int) {
    val midi: Int get() = OPEN_MIDI[6 - string] + fret

    companion object {
        private val OPEN_MIDI = intArrayOf(40, 45, 50, 55, 59, 64)

        /** "6-5" = 6th string, 5th fret. */
        fun parse(text: String): NotePosition {
            val (s, f) = text.split("-").map { it.trim().toInt() }
            return NotePosition(s, f)
        }
    }
}

/** One step of a lesson. The JSON "type" field picks the subclass. */
@Serializable
sealed class Exercise {
    /** Gradable exercises have a right answer and get re-queued when missed. */
    open val gradable: Boolean get() = false

    /** Playing activities: earn practice XP unless skipped. */
    open val activity: Boolean get() = false

    @Serializable
    @SerialName("info")
    data class Info(val title: String, val text: String) : Exercise()

    @Serializable
    @SerialName("learn_chord")
    data class LearnChord(val chord: String, val text: String) : Exercise()

    /** Multiple choice. [answer] is the index of the right option in [options]. */
    @Serializable
    @SerialName("choice")
    data class Choice(
        val question: String,
        val options: List<String>,
        val answer: Int,
        val explanation: String? = null,
    ) : Exercise() {
        override val gradable get() = true
    }

    /** Show a diagram of [chord], pick its name from [options] (chord ids). */
    @Serializable
    @SerialName("identify_chord")
    data class IdentifyChord(val chord: String, val options: List<String>) : Exercise() {
        override val gradable get() = true
    }

    /** Show the name of [chord], pick its diagram from [options] (chord ids). */
    @Serializable
    @SerialName("find_diagram")
    data class FindDiagram(val chord: String, val options: List<String>) : Exercise() {
        override val gradable get() = true
    }

    /** Play something on the guitar for a while, with an optional timer. */
    @Serializable
    @SerialName("practice")
    data class Practice(
        val title: String,
        val text: String,
        val seconds: Int,
        /** Optional tool shown in the step: "tuner" or "metronome". */
        val tool: String? = null,
        /** Starting tempo for the metronome tool. */
        val bpm: Int? = null,
    ) : Exercise() {
        override val activity get() = true
    }

    /** Play [chord]; the app listens and checks it. */
    @Serializable
    @SerialName("chord_check")
    data class ChordCheck(val chord: String) : Exercise() {
        override val activity get() = true
    }

    /** Play single notes in order, a scale or a riff; the app listens for each one. [notes]: "string-fret". */
    @Serializable
    @SerialName("play_notes")
    data class PlayNotes(val title: String, val text: String, val notes: List<String>) : Exercise() {
        override val activity get() = true

        val positions: List<NotePosition> get() = notes.map(NotePosition::parse)
    }

    /** The one-minute changes drill: switch between two chords and count the changes. */
    @Serializable
    @SerialName("changes")
    data class Changes(val chords: List<String>, val seconds: Int = 60) : Exercise() {
        override val activity get() = true
    }

    /**
     * Strum along with the metronome: one bar of each chord in [chords], the whole list [loops] times.
     * With the microphone on, the app scores how steady the strums were.
     */
    @Serializable
    @SerialName("strum_along")
    data class StrumAlong(
        val title: String,
        val text: String,
        val chords: List<String>,
        val bpm: Int,
        val beatsPerBar: Int = 4,
        val loops: Int = 2,
    ) : Exercise() {
        override val activity get() = true

        val bars: List<SongBar> get() = List(loops) { chords }.flatten().map { SongBar(listOf(it)) }
    }
}
