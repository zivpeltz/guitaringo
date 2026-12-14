package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.data.curriculum.CurriculumParser
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.domain.ChordTheory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the real lesson JSON shipped in assets, so content mistakes fail the build. */
class CurriculumTest {
    private val dir = File("src/main/assets/curriculum")
    private val curriculum = CurriculumParser.parse(
        chordsJson = File(dir, "chords.json").readText(),
        unitJsons = dir.listFiles { f -> f.name.startsWith("grade") && f.name.endsWith(".json") }!!
            .sortedBy { it.name }
            .map { it.readText() },
        songsJson = File(dir, "songs.json").readText(),
    )

    @Test
    fun `curriculum content is valid`() {
        val errors = CurriculumParser.validate(curriculum)
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    @Test
    fun `songs use known chords, split bars evenly and fit their patterns`() {
        assertTrue(curriculum.songs.size >= 30)
        assertEquals(curriculum.songs.size, curriculum.songs.map { it.id }.toSet().size)
        curriculum.songs.forEach { song ->
            assertTrue(song.id, curriculum.chords.keys.containsAll(song.chordIds))
            assertTrue(song.id, song.level in 1..3)
            song.bars.forEach { bar -> assertEquals(song.id, 0, song.beatsPerBar % bar.chords.size) }
            if (song.pattern != null) assertEquals(song.id, song.beatsPerBar, song.strum?.beatsPerBar)
            assertTrue(song.id, song.form.all { it in song.parts })
        }
        // Plenty to play with just the first grade's chords.
        val grade1 = curriculum.chords.values.filter { it.grade == 1 }.map { it.id }.toSet()
        assertTrue(curriculum.songs.count { grade1.containsAll(it.chordIds) } >= 20)
        val sailor = curriculum.songs.first { it.id == "drunken_sailor" }
        val split = sailor.bars.first { it.chords.size == 2 }
        assertEquals("Dm", split.chordAt(1, 4))
        assertEquals("C", split.chordAt(2, 4))
        assertEquals("Verse", sailor.bars.first().partStart)
        assertEquals(32, sailor.bars.size)
    }

    @Test
    fun `SONGS md explains every song`() {
        val doc = File("../SONGS.md").readText()
        curriculum.songs.forEach { song ->
            assertTrue("${song.id} missing from SONGS.md", doc.contains("`${song.id}`") && doc.contains("| ${song.title} |"))
        }
    }

    @Test
    fun `chords are taught before lessons use them`() {
        val learned = mutableSetOf<String>()
        val problems = mutableListOf<String>()
        for (lesson in curriculum.units.flatMap { it.lessons }) {
            for (e in lesson.exercises) {
                val used = when (e) {
                    is Exercise.LearnChord -> { learned += e.chord; emptyList() }
                    is Exercise.ChordCheck -> listOf(e.chord)
                    // Wrong options may show a chord that's still to come; the answer must be known.
                    is Exercise.IdentifyChord -> listOf(e.chord)
                    is Exercise.FindDiagram -> listOf(e.chord)
                    is Exercise.Changes -> e.chords
                    is Exercise.StrumAlong -> e.chords
                    else -> emptyList()
                }
                used.filter { it !in learned }.forEach { problems += "${lesson.id} uses $it before it's taught" }
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
        assertEquals("every chord is taught somewhere", curriculum.chords.keys, learned)
    }

    @Test
    fun `three grades, each ending in an exam`() {
        val byGrade = curriculum.units.groupBy { it.grade }
        assertEquals(setOf(1, 2, 3), byGrade.keys)
        byGrade.forEach { (grade, units) ->
            val last = units.last().lessons.last()
            assertTrue("grade $grade ends with ${last.id}", last.exam)
            assertTrue("grade $grade exam has questions", last.exercises.count { it.gradable } >= 4)
        }
        assertEquals(3, curriculum.units.flatMap { it.lessons }.count { it.exam })
    }

    @Test
    fun `grade 1 teaches the eight essential chords`() {
        val learned = curriculum.units.filter { it.grade == 1 }
            .flatMap { it.lessons }
            .flatMap { it.exercises }
            .filterIsInstance<io.github.zivpeltz.guitaringo.data.curriculum.Exercise.LearnChord>()
            .map { it.chord }
            .toSet()
        assertEquals(setOf("A", "D", "E", "Am", "Em", "Dm", "C", "G"), learned)
    }

    @Test
    fun `chord fingerings sound the right notes`() {
        val expected = mapOf(
            "A" to setOf("A", "C#", "E"),
            "D" to setOf("D", "F#", "A"),
            "E" to setOf("E", "G#", "B"),
            "Am" to setOf("A", "C", "E"),
            "Em" to setOf("E", "G", "B"),
            "Dm" to setOf("D", "F", "A"),
            "C" to setOf("C", "E", "G"),
            "G" to setOf("G", "B", "D"),
            "F" to setOf("F", "A", "C"),
            "Bm" to setOf("B", "D", "F#"),
            "Fmaj7" to setOf("F", "A", "C", "E"),
            "Cadd9" to setOf("C", "E", "G", "D"),
            "A7" to setOf("A", "C#", "E", "G"),
            "D7" to setOf("D", "F#", "A", "C"),
            "E7" to setOf("E", "G#", "B", "D"),
            "G7" to setOf("G", "B", "D", "F"),
            "C7" to setOf("C", "E", "A#"), // the open C7 shape leaves out the 5th (G)
            "B7" to setOf("B", "D#", "F#", "A"),
            "Asus2" to setOf("A", "B", "E"),
            "Asus4" to setOf("A", "D", "E"),
            "Dsus2" to setOf("D", "E", "A"),
            "Dsus4" to setOf("D", "G", "A"),
            "E5" to setOf("E", "B"),
            "A5" to setOf("A", "E"),
            "D5" to setOf("D", "A"),
            "G5" to setOf("G", "D"),
            "C5" to setOf("C", "G"),
            "Fmini" to setOf("F", "A", "C"),
        )
        assertEquals(expected.keys, curriculum.chords.keys)
        expected.forEach { (id, notes) ->
            assertEquals(id, notes, ChordTheory.noteNames(curriculum.chords.getValue(id)).toSet())
        }
    }
}
