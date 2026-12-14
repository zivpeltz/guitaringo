package io.github.zivpeltz.guitaringo.data.curriculum

import kotlinx.serialization.Serializable

/**
 * A song to play along with: chord progression only, no lyrics, and only songs in the public domain.
 * [parts] maps a part's name to its bars, e.g. "D | D | A | A D" (a bar with two chords splits it evenly).
 */
@Serializable
data class Song(
    val id: String,
    val title: String,
    val credit: String,
    val bpm: Int,
    val beatsPerBar: Int = 4,
    val parts: Map<String, String>,
    /** Part names in playing order; empty = each part once, in order. */
    val form: List<String> = emptyList(),
) {
    val bars: List<SongBar> by lazy {
        form.ifEmpty { parts.keys.toList() }.flatMap { name ->
            parseBars(parts[name].orEmpty()).mapIndexed { i, chords -> SongBar(chords, if (i == 0) name else null) }
        }
    }

    val chordIds: List<String> get() = bars.flatMap { it.chords }.distinct()

    companion object {
        fun parseBars(text: String): List<List<String>> =
            text.split("|").map { bar -> bar.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } }.filter { it.isNotEmpty() }
    }
}

/** One bar: its chords (sharing the bar's beats evenly), and the part name if a part starts here. */
data class SongBar(val chords: List<String>, val partStart: String? = null) {
    /** Chord on beat [beatInBar] of a bar with [beatsPerBar] beats. */
    fun chordAt(beatInBar: Int, beatsPerBar: Int): String = chords[(beatInBar * chords.size / beatsPerBar).coerceIn(chords.indices)]
}

@Serializable
data class SongFile(val songs: List<Song>)
