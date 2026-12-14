package io.github.zivpeltz.guitaringo.data.curriculum

import io.github.zivpeltz.guitaringo.domain.StrumPattern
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
    /** Suggested strumming, one bar: D = down, U = up, - = miss, e.g. "D-DU-UDU". */
    val pattern: String? = null,
    /** Capo fret, 0 = none. */
    val capo: Int = 0,
    /** 1–3: how hard the changes are. */
    val level: Int = 1,
    /** True for charts the player typed in themselves. */
    val mine: Boolean = false,
) {
    val bars: List<SongBar> by lazy {
        form.ifEmpty { parts.keys.toList() }.flatMap { name ->
            parseBars(parts[name].orEmpty()).mapIndexed { i, chords -> SongBar(chords, if (i == 0 && name.isNotEmpty()) name else null) }
        }
    }

    val chordIds: List<String> get() = bars.flatMap { it.chords }.distinct()

    /** The suggested strumming pattern, if it has one (and it fits the bar). */
    val strum: StrumPattern?
        get() = runCatching { StrumPattern.parse(pattern) }.getOrNull()?.takeIf { it.beatsPerBar == beatsPerBar }

    companion object {
        const val MY_PREFIX = "my:"

        /** A song from the player's own chord chart. */
        fun mine(id: Long, title: String, bpm: Int, beatsPerBar: Int, chart: String) = Song(
            id = "$MY_PREFIX$id", title = title, credit = "Your chart", bpm = bpm, beatsPerBar = beatsPerBar,
            parts = mapOf("" to chart), mine = true,
        )

        /**
         * Checks a typed-in chart: bars separated by |, chords from [known] (ids, matched case-insensitively
         * and fixed to the right case). Returns the cleaned chart or a readable error.
         */
        fun checkChart(text: String, known: Collection<String>, beatsPerBar: Int): Result<String> {
            val byLower = known.associateBy { it.lowercase() }
            val bars = parseBars(text)
            if (bars.isEmpty()) return Result.failure(IllegalArgumentException("Type some bars, like G | C | D | G"))
            val fixed = bars.mapIndexed { i, bar ->
                if (beatsPerBar % bar.size != 0) {
                    return Result.failure(IllegalArgumentException("Bar ${i + 1} has ${bar.size} chords, which don't split $beatsPerBar beats evenly"))
                }
                bar.map { c ->
                    byLower[c.lowercase()] ?: return Result.failure(
                        IllegalArgumentException("Bar ${i + 1}: “$c” isn't a chord the app knows yet"),
                    )
                }
            }
            return Result.success(fixed.joinToString(" | ") { it.joinToString(" ") })
        }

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
