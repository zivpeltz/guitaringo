package io.github.zivpeltz.guitaringo.data.curriculum

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class Curriculum(
    val chords: Map<String, Chord>,
    val units: List<CourseUnit>,
    val songs: List<Song> = emptyList(),
) {
    fun lesson(id: String): Lesson? = units.firstNotNullOfOrNull { u -> u.lessons.find { it.id == id } }
    fun unitOfLesson(id: String): CourseUnit? = units.find { u -> u.lessons.any { it.id == id } }
}

object CurriculumParser {
    val TOOLS = setOf("tuner", "metronome")
    val TEMPO = 40..208

    private val json = Json { ignoreUnknownKeys = true }

    /** Parses chords.json plus every unit file (already ordered). */
    fun parse(chordsJson: String, unitJsons: List<String>, songsJson: String? = null): Curriculum {
        val chords = json.decodeFromString<ChordFile>(chordsJson).chords
        val units = unitJsons.flatMap { json.decodeFromString<UnitFile>(it).units }
        val songs = songsJson?.let { json.decodeFromString<SongFile>(it).songs }.orEmpty()
        return Curriculum(chords.associateBy { it.id }, units, songs)
    }

    /** Content checks, so a typo in the JSON fails the unit tests instead of crashing the app. */
    fun validate(c: Curriculum): List<String> {
        val errors = mutableListOf<String>()
        fun chordRef(where: String, id: String) {
            if (id !in c.chords) errors += "$where: unknown chord '$id'"
        }
        c.chords.values.forEach { ch ->
            if (ch.frets.size != 6 || ch.fingers.size != 6) errors += "chord ${ch.id}: needs 6 frets and 6 fingers"
        }
        val lessonIds = mutableSetOf<String>()
        val unitIds = mutableSetOf<String>()
        c.units.forEach { u ->
            if (!unitIds.add(u.id)) errors += "duplicate unit id ${u.id}"
            if (u.lessons.isEmpty()) errors += "unit ${u.id} has no lessons"
            u.lessons.forEach { l ->
                if (!lessonIds.add(l.id)) errors += "duplicate lesson id ${l.id}"
                if (l.exercises.isEmpty()) errors += "lesson ${l.id} has no exercises"
                l.exercises.forEachIndexed { i, e ->
                    val where = "${l.id}#$i"
                    when (e) {
                        is Exercise.LearnChord -> chordRef(where, e.chord)
                        is Exercise.ChordCheck -> chordRef(where, e.chord)
                        is Exercise.Choice -> {
                            if (e.options.size < 2) errors += "$where: needs at least 2 options"
                            if (e.answer !in e.options.indices) errors += "$where: answer out of range"
                        }
                        is Exercise.IdentifyChord -> {
                            (e.options + e.chord).forEach { chordRef(where, it) }
                            if (e.chord !in e.options) errors += "$where: options must include the answer"
                        }
                        is Exercise.FindDiagram -> {
                            (e.options + e.chord).forEach { chordRef(where, it) }
                            if (e.chord !in e.options) errors += "$where: options must include the answer"
                        }
                        is Exercise.Changes -> {
                            if (e.chords.size != 2) errors += "$where: changes needs exactly 2 chords"
                            e.chords.forEach { chordRef(where, it) }
                        }
                        is Exercise.Practice -> {
                            if (e.seconds <= 0) errors += "$where: seconds must be > 0"
                            if (e.tool != null && e.tool !in TOOLS) errors += "$where: unknown tool '${e.tool}'"
                            if (e.bpm != null && e.bpm !in TEMPO) errors += "$where: bpm out of range"
                        }
                        is Exercise.StrumAlong -> {
                            e.chords.forEach { chordRef(where, it) }
                            if (e.chords.isEmpty() || e.loops < 1) errors += "$where: needs chords and loops >= 1"
                            if (e.bpm !in TEMPO) errors += "$where: bpm out of range"
                            if (e.beatsPerBar !in 2..6) errors += "$where: beatsPerBar must be 2-6"
                        }
                        is Exercise.PlayNotes -> {
                            val positions = runCatching { e.positions }.getOrNull()
                            if (positions == null || positions.isEmpty()) {
                                errors += "$where: notes must look like \"6-5\" (string-fret)"
                            } else {
                                if (positions.any { it.string !in 1..6 || it.fret !in 0..15 }) errors += "$where: string 1-6, fret 0-15"
                                if (positions.zipWithNext().any { (a, b) -> a.midi == b.midi }) errors += "$where: the same note twice in a row can't be told apart"
                            }
                        }
                        is Exercise.Info -> Unit
                    }
                }
            }
        }
        val songIds = mutableSetOf<String>()
        c.songs.forEach { s ->
            val where = "song ${s.id}"
            if (!songIds.add(s.id)) errors += "duplicate song id ${s.id}"
            if (s.bpm !in TEMPO) errors += "$where: bpm out of range"
            if (s.beatsPerBar !in 2..6) errors += "$where: beatsPerBar must be 2-6"
            s.form.filter { it !in s.parts }.forEach { errors += "$where: form names unknown part '$it'" }
            if (s.bars.isEmpty()) errors += "$where: no bars"
            s.bars.forEach { bar ->
                bar.chords.forEach { chordRef(where, it) }
                if (s.beatsPerBar % bar.chords.size != 0) errors += "$where: ${bar.chords} doesn't split ${s.beatsPerBar} beats evenly"
            }
        }
        return errors
    }
}

/** Loads the curriculum from assets/curriculum once. Unit files are named grade*.json. */
class CurriculumRepository(private val assets: AssetManager) {
    private val cached by lazy {
        val dir = "curriculum"
        val unitFiles = assets.list(dir).orEmpty().filter { it.startsWith("grade") && it.endsWith(".json") }.sorted()
        CurriculumParser.parse(
            chordsJson = read("$dir/chords.json"),
            unitJsons = unitFiles.map { read("$dir/$it") },
            songsJson = read("$dir/songs.json"),
        )
    }

    private fun read(path: String) = assets.open(path).bufferedReader().use { it.readText() }

    suspend fun get(): Curriculum = withContext(Dispatchers.IO) { cached }
}
