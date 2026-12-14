package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.audio.GuitarSynth
import io.github.zivpeltz.guitaringo.audio.PitchReader
import io.github.zivpeltz.guitaringo.audio.SlidingWindow
import io.github.zivpeltz.guitaringo.data.curriculum.NotePosition
import io.github.zivpeltz.guitaringo.domain.NoteFollower
import io.github.zivpeltz.guitaringo.domain.Tuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NotesTest {
    private val rate = 44_100
    /** A minor pentatonic, 5th position, up and back down. */
    private val scale = listOf("6-5", "6-8", "5-5", "5-7", "4-5", "4-7", "3-5", "3-7", "2-5", "2-8", "1-5", "1-8")
        .let { it + it.reversed().drop(1) }
        .map(NotePosition::parse)

    @Test
    fun `note positions use guitarists' string numbers`() {
        assertEquals(40, NotePosition.parse("6-0").midi) // low E
        assertEquals(45, NotePosition.parse("6-5").midi) // A2
        assertEquals(64, NotePosition.parse("1-0").midi) // high E
        assertEquals(72, NotePosition.parse("1-8").midi) // C5
    }

    /** Plays [midiNotes] one after another, [seconds] each, and follows along from the audio. */
    private fun follow(midiNotes: List<Int>, targets: List<Int>, seconds: Double = 0.45): NoteFollower {
        val r = Random(1)
        val audio = FloatArray(((midiNotes.size * seconds) + 0.5).times(rate).toInt())
        midiNotes.forEachIndexed { n, midi ->
            val f = Tuning.midiToFrequency(midi + r.nextDouble(-0.1, 0.1))
            val start = (n * seconds * rate).toInt()
            for (i in start until minOf(audio.size, start + (seconds * rate).toInt())) {
                audio[i] += (GuitarSynth.pluck(f, (i - start).toDouble() / rate) * 0.15).toFloat()
            }
        }
        for (i in audio.indices) audio[i] += ((r.nextDouble() * 2 - 1) * 0.002).toFloat()
        val reader = PitchReader(rate)
        val follower = NoteFollower(targets)
        val window = SlidingWindow(PitchReader.FRAME)
        var i = 0
        while (i + PitchReader.HOP <= audio.size) {
            window.push(audio.copyOfRange(i, i + PitchReader.HOP), PitchReader.HOP)
            i += PitchReader.HOP
            if (window.isFull) follower.update(reader.read(window.samples)?.let(Tuning::frequencyToMidi))
        }
        return follower
    }

    @Test
    fun `follows a scale played note by note`() {
        val midi = scale.map { it.midi }
        val f = follow(midi, midi)
        assertTrue("stopped at ${f.index} of ${midi.size}", f.done)
    }

    @Test
    fun `wrong notes don't move it on`() {
        val targets = scale.take(4).map { it.midi }
        val f = follow(listOf(targets[0], targets[1] + 1, targets[1] + 2), targets)
        assertEquals(1, f.index)
    }

    @Test
    fun `octave slips count, but not a ringing octave of the last note`() {
        val f = NoteFollower(listOf(57, 64))
        assertFalse(f.update(69.1))
        assertTrue(f.update(68.9)) // A an octave up still counts for A3
        f.update(52.0)
        assertTrue(f.update(52.0)) // E an octave down counts for E4

        val octave = NoteFollower(listOf(45, 57))
        octave.update(45.0)
        octave.update(45.0)
        assertEquals(1, octave.index)
        repeat(4) { octave.update(45.0) } // the low A still ringing
        assertEquals(1, octave.index)
        octave.update(57.0)
        assertTrue(octave.update(57.0))
        assertTrue(octave.done)
    }

    @Test
    fun `silence resets the confirmation`() {
        val f = NoteFollower(listOf(57))
        f.update(57.0)
        f.update(null)
        assertFalse(f.update(57.0))
        assertTrue(f.update(57.0))
    }
}
