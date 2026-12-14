package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.audio.GuitarSynth
import io.github.zivpeltz.guitaringo.audio.PitchTracker
import io.github.zivpeltz.guitaringo.audio.SlidingWindow
import io.github.zivpeltz.guitaringo.audio.Yin
import io.github.zivpeltz.guitaringo.domain.Tuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class PitchTest {
    private val rate = 44_100
    private val yin = Yin(rate)

    private fun tone(freq: Double, size: Int = 2048, noise: Double = 0.0, offset: Int = 0, seed: Int = 1): FloatArray {
        val r = Random(seed)
        return FloatArray(size) { i ->
            (0.2 * GuitarSynth.sample(freq, (i + offset).toDouble() / rate) + noise * (r.nextDouble() * 2 - 1)).toFloat()
        }
    }

    @Test
    fun `detects every open string within 2 cents`() {
        Tuning.STANDARD.forEach { s ->
            val result = yin.detect(tone(s.frequency))
            assertNotNull("string ${s.number}", result)
            val cents = Tuning.cents(result!!.frequency, s.frequency)
            assertTrue("string ${s.number}: $cents cents", abs(cents) < 2)
            assertTrue(result.confidence > 0.9)
        }
    }

    @Test
    fun `detects detuned strings and reads the right direction`() {
        val flatA = Tuning.midiToFrequency(45 - 0.2) // 20 cents flat
        val r = Tuning.read(yin.detect(tone(flatA))!!.frequency)
        assertEquals(5, r.string.number)
        assertTrue("${r.cents}", r.cents in -23.0..-17.0)
        val sharpHighE = Tuning.midiToFrequency(64 + 0.08)
        val r2 = Tuning.read(yin.detect(tone(sharpHighE))!!.frequency)
        assertEquals(1, r2.string.number)
        assertTrue("${r2.cents}", r2.cents in 5.0..11.0)
    }

    @Test
    fun `copes with background noise`() {
        val result = yin.detect(tone(110.0, noise = 0.05))
        assertNotNull(result)
        assertTrue(abs(Tuning.cents(result!!.frequency, 110.0)) < 5)
    }

    @Test
    fun `silence and pure noise give no pitch`() {
        assertNull(yin.detect(FloatArray(2048)))
        val r = Random(3)
        val noise = FloatArray(2048) { (r.nextDouble() * 2 - 1).toFloat() * 0.3f }
        val result = yin.detect(noise)
        assertTrue("noise gave $result", result == null || result.confidence < 0.8)
    }

    @Test
    fun `reading names notes and strings`() {
        val a = Tuning.read(110.0)
        assertEquals("A2", a.note)
        assertEquals(5, a.string.number)
        assertTrue(a.inTune)
        assertEquals("E4", Tuning.read(329.63).note)
        assertEquals("E2", Tuning.STANDARD.first().name)
        assertEquals(82.41, Tuning.STANDARD.first().frequency, 0.01)
    }

    @Test
    fun `tracker smooths blips and resets on a new string`() {
        val t = PitchTracker(size = 5)
        listOf(110.0, 110.2, 220.0, 110.1, 109.9).forEach { t.update(it) }
        // The octave blip reset the history, so the median is over the readings since then.
        val steady = PitchTracker(size = 5)
        listOf(110.0, 110.2, 110.1, 112.0, 109.9).forEach { steady.update(it) }
        assertEquals(110.1, steady.update(110.0)!!, 0.01)
        assertEquals(146.8, t.update(146.8)!!, 0.01)
        // Brief dropouts hold the last value.
        assertNotNull(t.update(null))
    }

    @Test
    fun `sliding window keeps the newest samples`() {
        val w = SlidingWindow(4)
        w.push(floatArrayOf(1f, 2f, 3f), 3)
        w.push(floatArrayOf(4f, 5f), 2)
        assertTrue(w.isFull)
        assertEquals(listOf(2f, 3f, 4f, 5f), w.samples.toList())
    }
}
