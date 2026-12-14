package io.github.zivpeltz.guitaringo.data.curriculum

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class Curriculum(
    val chords: Map<String, Chord>,
    val units: List<CourseUnit>,
) {
    fun lesson(id: String): Lesson? = units.firstNotNullOfOrNull { u -> u.lessons.find { it.id == id } }
    fun unitOfLesson(id: String): CourseUnit? = units.find { u -> u.lessons.any { it.id == id } }
}

object CurriculumParser {
    val TOOLS = setOf("tuner")

    private val json = Json { ignoreUnknownKeys = true }

    /** Parses chords.json plus every unit file (already ordered). */
    fun parse(chordsJson: String, unitJsons: List<String>): Curriculum {
        val chords = json.decodeFromString<ChordFile>(chordsJson).chords
        val units = unitJsons.flatMap { json.decodeFromString<UnitFile>(it).units }
        return Curriculum(chords.associateBy { it.id }, units)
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
                        }
                        is Exercise.Info -> Unit
                    }
                }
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
        )
    }

    private fun read(path: String) = assets.open(path).bufferedReader().use { it.readText() }

    suspend fun get(): Curriculum = withContext(Dispatchers.IO) { cached }
}
