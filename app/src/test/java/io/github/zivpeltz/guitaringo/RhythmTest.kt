package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.domain.StrumPattern
import io.github.zivpeltz.guitaringo.audio.ClickTrack
import io.github.zivpeltz.guitaringo.audio.OnsetDetector
import io.github.zivpeltz.guitaringo.audio.SlidingWindow
import io.github.zivpeltz.guitaringo.data.curriculum.CurriculumParser
import io.github.zivpeltz.guitaringo.domain.ChordTheory
import io.github.zivpeltz.guitaringo.domain.RhythmScorer
import io.github.zivpeltz.guitaringo.domain.TapTempo
import io.github.zivpeltz.guitaringo.domain.Tuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class RhythmTest {
    private val rate = 44_100
    private val chords = File("src/main/assets/curriculum/chords.json").readText().let {
        CurriculumParser.parse(it, emptyList()).chords
    }
    private val essentials = listOf("A", "D", "E", "Am", "Em", "Dm", "C", "G")

    /** [chord] null = a random essential chord, different from the one before. */
    private data class Strum(val at: Double, val loudness: Double = 1.0, val chord: String? = null)

    /**
     * Renders strums of random essential chords like a real guitar: a strum re-strikes each string,
     * replacing whatever it was playing, and strings left out of a chord are muted by the hand.
     */
    private fun render(audio: FloatArray, strums: List<Strum>, r: Random) {
        val sorted = strums.sortedBy { it.at }
        var previous = ""
        sorted.forEachIndexed { s, strum ->
            val next = sorted.getOrNull(s + 1)?.at
            val chord = strum.chord ?: essentials.filter { it != previous }.random(r)
            previous = chord
            val frets = chords.getValue(chord).frets
            val sweep = r.nextDouble(0.006, 0.015)
            var n = 0
            for (string in 0 until 6) {
                if (frets[string] < 0) continue
                val midi = intArrayOf(40, 45, 50, 55, 59, 64)[string] + frets[string]
                val f0 = Tuning.midiToFrequency(midi + r.nextDouble(-0.05, 0.05))
                val amp = r.nextDouble(0.6, 1.0) * strum.loudness
                val start = ((strum.at + n++ * sweep) * rate).toInt()
                // Rings until this string is struck again (or muted) by the next strum.
                val end = minOf(audio.size, next?.let { ((it + string * 0.002) * rate).toInt() } ?: Int.MAX_VALUE, start + 3 * rate)
                val phases = DoubleArray(8) { r.nextDouble(0.0, 2 * PI) }
                for (i in start until end) {
                    val t = (i - start).toDouble() / rate
                    val fadeOut = ((end - i) / (0.005 * rate)).coerceAtMost(1.0)
                    var v = 0.0
                    for (h in 0 until 8) {
                        val f = f0 * (h + 1)
                        if (f > 8000) break
                        v += (1.0 / (h + 1)) * exp(-t * (1.5 + 0.7 * h)) * sin(2 * PI * f * t + phases[h])
                    }
                    audio[i] += (amp * fadeOut * v * 0.06).toFloat()
                }
            }
        }
    }

    private fun noise(seconds: Double, level: Double = 0.003, seed: Int = 1): FloatArray {
        val r = Random(seed)
        return FloatArray((seconds * rate).toInt()) { (level * (r.nextDouble() * 2 - 1)).toFloat() }
    }

    private fun onsets(audio: FloatArray): List<Double> {
        val detector = OnsetDetector(rate)
        val window = SlidingWindow(OnsetDetector.FRAME)
        val found = mutableListOf<Double>()
        var i = 0
        while (i + OnsetDetector.HOP <= audio.size) {
            window.push(audio.copyOfRange(i, i + OnsetDetector.HOP), OnsetDetector.HOP)
            i += OnsetDetector.HOP
            if (window.isFull) detector.process(window.samples)?.let { found += it }
        }
        return found
    }

    /** Every true strum matched by exactly one detection, all with about the same small delay. */
    private fun assertMatches(truth: List<Double>, found: List<Double>, jitter: Double = 0.025) {
        assertEquals("found $found", truth.size, found.size)
        val delays = truth.zip(found) { t, f -> f - t }
        val bias = delays.sorted()[delays.size / 2]
        assertTrue("bias $bias", abs(bias) < 0.04)
        delays.forEach { assertTrue("delays $delays", abs(it - bias) < jitter) }
    }

    @Test
    fun `click track puts every beat on its exact sample`() {
        val track = ClickTrack(rate).apply { bpm = 120.0; beatsPerBar = 4 }
        val out = FloatArray(3 * rate)
        val chunk = FloatArray(256)
        var pos = 0
        while (pos < out.size) {
            val n = minOf(256, out.size - pos)
            track.render(chunk, n)
            System.arraycopy(chunk, 0, out, pos, n)
            pos += n
        }
        for (k in 0 until 6) {
            val beat = track.beatAt(k * 22_050L)!!
            assertEquals(k, beat.index)
            assertEquals(k % 4, beat.inBar)
            assertEquals(k * 22_050L, beat.sample)
            if (k > 0) {
                assertEquals(k - 1, track.beatAt(k * 22_050L - 1)!!.index)
                assertTrue((k * 22_050 - 1000 until k * 22_050).all { out[it] == 0f })
            }
            assertTrue((k * 22_050 until k * 22_050 + 500).any { abs(out[it]) > 0.1f })
        }
        assertNull(ClickTrack(rate).beatAt(0))
    }

    @Test
    fun `click track tempo changes from the next beat and stops at max beats`() {
        val track = ClickTrack(rate).apply { bpm = 60.0; maxBeats = 3 }
        val buf = FloatArray(1000)
        track.render(buf)
        track.bpm = 120.0
        repeat(200) { track.render(buf) } // ~4.5 s
        assertEquals(44_100L, track.beatAt(44_100)!!.sample)
        assertEquals(66_150L, track.beatAt(70_000)!!.sample)
        assertEquals(2, track.beatAt(190_000)!!.index)
    }

    @Test
    fun `finds strums at a steady beat`() {
        val r = Random(3)
        val audio = noise(13.0)
        val truth = (0 until 16).map { 0.5 + it * 60.0 / 90 + r.nextDouble(-0.015, 0.015) }
        render(audio, truth.map { Strum(it) }, r)
        assertMatches(truth, onsets(audio))
    }

    @Test
    fun `finds repeated strums of one chord`() {
        for (bpm in listOf(70, 120)) {
            val r = Random(bpm)
            val audio = noise(2.0 + 16 * 60.0 / bpm)
            // Four even down strums per chord, like the Grade 1 strum-alongs.
            val truth = (0 until 16).map { 0.5 + it * 60.0 / bpm }
            render(audio, truth.mapIndexed { i, t -> Strum(t, r.nextDouble(0.8, 1.0), listOf("D", "A", "E", "A")[i / 4]) }, r)
            assertMatches(truth, onsets(audio))
        }
    }

    @Test
    fun `finds fast accented strums when the chord changes`() {
        val r = Random(4)
        val audio = noise(4.0)
        val truth = (0 until 12).map { 0.4 + it * 0.25 }
        render(audio, truth.mapIndexed { i, t -> Strum(t, if (i % 2 == 0) 1.0 else 0.6) }, r)
        // A soft strum under a loud one's ringing is heard a little later (~30 ms): fine for scoring.
        assertMatches(truth, onsets(audio), jitter = 0.04)
    }

    @Test
    fun `ignores the metronome's own clicks`() {
        val audio = noise(6.0)
        val clicks = ClickTrack(rate).apply { bpm = 100.0 }
        val buf = FloatArray(audio.size)
        clicks.render(buf)
        for (i in audio.indices) audio[i] += buf[i] * 0.4f
        assertEquals(emptyList<Double>(), onsets(audio))

        // With strums on top, only the strums count.
        val r = Random(5)
        val truth = (0 until 8).map { 0.62 + it * 0.6 }
        render(audio, truth.map { Strum(it) }, r)
        assertMatches(truth, onsets(audio))
    }

    @Test
    fun `silence and room noise have no onsets`() {
        assertEquals(emptyList<Double>(), onsets(FloatArray(3 * rate)))
        assertEquals(emptyList<Double>(), onsets(noise(3.0, level = 0.02, seed = 9)))
    }

    @Test
    fun `perfect strums score full marks whatever the latency`() {
        val period = 0.75
        for (latency in listOf(0.0, 0.12, 0.3, 0.45, -0.05)) {
            val onsets = (0 until 16).map { 2.0 + latency + it * period }
            val result = RhythmScorer.score(onsets, firstBeat = 2.0, period = period, beats = 16)
            assertEquals("latency $latency", 16, result.onBeat)
            assertEquals(0, result.extra)
            assertEquals(0, result.spreadMs)
        }
    }

    @Test
    fun `pattern strums are expected, not extra, whatever the latency`() {
        val period = 0.6
        val pattern = StrumPattern("D-DU-UDU")
        val bars = 4
        // Strum times in eighth notes for the whole run.
        val slots = (0 until bars * 8).filter { pattern.strumAt(it) }
        for (latency in listOf(0.0, 0.1, 0.25, 0.4)) {
            val onsets = slots.map { 2.0 + latency + it * period / 2 }
            val r = RhythmScorer.score(onsets, 2.0, period, bars * 4, pattern)
            assertEquals("latency $latency", slots.size, r.beats)
            assertEquals("latency $latency", slots.size, r.onBeat)
            assertEquals("latency $latency", 0, r.extra)
        }
        // Only down strums on every beat: the "and"s are missed, and beat 3 (tied in the pattern) is extra.
        val downs = (0 until bars * 4).map { 2.0 + 0.15 + it * period }
        val r = RhythmScorer.score(downs, 2.0, period, bars * 4, pattern)
        assertEquals(bars * 3, r.onBeat)
        assertEquals(bars, r.extra)
        assertTrue(r.percent < 60)
        // Without a pattern (or one with no up strums) nothing changes.
        assertEquals(RhythmScorer.score(downs, 2.0, period, 16), RhythmScorer.score(downs, 2.0, period, 16, StrumPattern("D-D-D-D-")))
    }

    @Test
    fun `strum patterns parse and describe themselves`() {
        val p = StrumPattern.parse(" d-du -udu ")!!
        assertEquals("D-DU-UDU", p.slots)
        assertEquals(4, p.beatsPerBar)
        assertTrue(p.hasOffbeats)
        assertEquals(listOf("1", "&", "2", "&", "3", "&", "4", "&"), p.counts())
        assertEquals(null, StrumPattern.parse(null))
        assertEquals(false, StrumPattern("D-D-D-").hasOffbeats)
    }

    @Test
    fun `scores misses, extras and wobble`() {
        val period = 0.6
        val r = Random(2)
        // 16 beats: miss four, strum twice during the count-in, add two off-beat strums.
        val onsets = (0 until 16).filter { it % 4 != 3 }.map { 3.0 + 0.15 + it * period + r.nextDouble(-0.02, 0.02) } +
            listOf(1.5, 2.1, 3.0 + 0.15 + 5.5 * period, 3.0 + 0.15 + 9.5 * period)
        val result = RhythmScorer.score(onsets.sorted(), firstBeat = 3.0, period = period, beats = 16)
        assertEquals(12, result.onBeat)
        assertEquals(75, result.percent)
        assertEquals(2, result.extra)
        assertTrue("spread ${result.spreadMs}", result.spreadMs in 3..20)

        // A final strum on the beat after the end isn't an extra.
        val withEnding = (0..16).map { 3.0 + 0.15 + it * period }
        assertEquals(RhythmScorer.score(withEnding, 3.0, period, 16), RhythmScorer.score(withEnding.dropLast(1), 3.0, period, 16))

        val sloppy = (0 until 16).map { 3.0 + it * period + r.nextDouble(-0.2, 0.2) }
        assertTrue(RhythmScorer.score(sloppy, 3.0, period, 16).percent < 70)
        assertEquals(0, RhythmScorer.score(emptyList(), 3.0, period, 16).onBeat)
    }

    @Test
    fun `strum-along from audio to score`() {
        val r = Random(8)
        val period = 60.0 / 80
        val audio = noise(16.0)
        // Count-in of 4 beats from 0.3 s, then 16 beats; the phone hears strums 0.2 s late.
        val firstBeat = 0.3 + 4 * period
        render(audio, (0 until 16).map { Strum(firstBeat + 0.2 + it * period + r.nextDouble(-0.025, 0.025)) }, r)
        val result = RhythmScorer.score(onsets(audio), firstBeat, period, 16)
        assertEquals(16, result.onBeat)
        assertEquals(0, result.extra)
    }

    @Test
    fun `hears the debug build's synthetic strums`() {
        // The emulator checks rely on this: SyntheticInput strumming D every 0.75 s.
        val input = io.github.zivpeltz.guitaringo.audio.SyntheticInput(rate).apply {
            frequencies = ChordTheory.midiNotes(chords.getValue("D")).values.map { Tuning.midiToFrequency(it.toDouble()) }
            strumEverySeconds = 0.75
        }
        val audio = FloatArray(6 * rate)
        input.render(0, audio)
        // The strum at 0 s starts with the stream itself, so its timing is fuzzy: check the rest.
        assertMatches((1 until 8).map { it * 0.75 }, onsets(audio).filter { it > 0.3 })
    }

    @Test
    fun `tap tempo`() {
        val tap = TapTempo()
        assertNull(tap.tap(0))
        assertEquals(120, tap.tap(500))
        assertEquals(120, tap.tap(1000))
        assertEquals(120, tap.tap(1510))
        assertNull(tap.tap(9000)) // a long pause starts over
        assertEquals(60, tap.tap(10_000))
    }
}
