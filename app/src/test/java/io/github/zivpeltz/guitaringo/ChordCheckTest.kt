package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.audio.ChordMatcher
import io.github.zivpeltz.guitaringo.audio.SlidingWindow
import io.github.zivpeltz.guitaringo.audio.StrumListener
import io.github.zivpeltz.guitaringo.data.curriculum.Chord
import io.github.zivpeltz.guitaringo.data.curriculum.CurriculumParser
import io.github.zivpeltz.guitaringo.domain.ChordTheory
import io.github.zivpeltz.guitaringo.domain.Tuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Chord recognition on synthetic strums. Each strum varies like a real one: strings slightly out of
 * tune, uneven loudness, stiff-string inharmonicity, random harmonic phases, a strum sweep, and noise.
 */
class ChordCheckTest {
    private val rate = 44_100
    private val chords: Map<String, Chord> = File("src/main/assets/curriculum/chords.json").readText().let {
        CurriculumParser.parse(it, emptyList()).chords
    }
    private val matcher = ChordMatcher(chords)
    private val essentials = listOf("A", "D", "E", "Am", "Em", "Dm", "C", "G")

    /** 2.5 s of audio: a little room noise, then a down-strum of [midiNotes]. */
    private fun strum(midiNotes: List<Int>, seed: Int, noise: Double = 0.003): FloatArray {
        val r = Random(seed)
        val start = 0.4
        val strings = midiNotes.mapIndexed { n, midi ->
            val freq = Tuning.midiToFrequency(midi + r.nextDouble(-0.08, 0.08))
            val amp = r.nextDouble(0.6, 1.0)
            val phases = DoubleArray(8) { r.nextDouble(0.0, 2 * PI) }
            val harmonicAmp = DoubleArray(8) { h -> (if (h == 0) r.nextDouble(0.4, 1.0) else 1.0 / (h + 1)) * r.nextDouble(0.6, 1.2) }
            Triple(freq, amp, Pair(phases, harmonicAmp)) to start + n * 0.012
        }
        return FloatArray((2.5 * rate).toInt()) { i ->
            val t = i.toDouble() / rate
            var v = 0.0
            for ((s, at) in strings) {
                val since = t - at
                if (since < 0) continue
                val (freq, amp, ph) = s
                for (h in 0 until 8) {
                    val hn = h + 1
                    val f = freq * hn * sqrt(1 + 1e-4 * hn * hn)
                    if (f > 8000) break
                    v += amp * ph.second[h] * exp(-since * (1.0 + 0.6 * h)) * sin(2 * PI * f * since + ph.first[h])
                }
            }
            (v * 0.08 + noise * (r.nextDouble() * 2 - 1)).toFloat()
        }
    }

    private fun listen(audio: FloatArray): DoubleArray? {
        val listener = StrumListener(rate)
        val window = SlidingWindow(StrumListener.FRAME)
        var i = 0
        while (i + StrumListener.HOP <= audio.size) {
            window.push(audio.copyOfRange(i, i + StrumListener.HOP), StrumListener.HOP)
            i += StrumListener.HOP
            if (window.isFull) listener.process(window.samples)?.let { return it }
        }
        return null
    }

    private fun notes(id: String) = ChordTheory.midiNotes(chords.getValue(id)).toSortedMap().values.toList()

    @Test
    fun `recognises every chord in the library`() {
        val misses = mutableListOf<String>()
        for (seed in 1..4) for (id in chords.keys) {
            val chroma = listen(strum(notes(id), seed)) ?: run { misses += "$id/$seed: no strum heard"; null } ?: continue
            val v = matcher.judge(id, chroma)
            if (!v.correct) misses += "$id/$seed: score %.2f, sounds like ${v.soundsLike}".format(v.score)
        }
        println("misses: $misses")
        // Every one of the eight essential chords must always pass; allow a couple of misses elsewhere.
        assertTrue(misses.toString(), misses.none { m -> essentials.any { m.startsWith("$it/") } })
        assertTrue(misses.toString(), misses.size <= 2)
    }

    @Test
    fun `rejects the wrong essential chord`() {
        val wrong = mutableListOf<String>()
        for (played in essentials) {
            val chroma = listen(strum(notes(played), seed = 11))!!
            for (asked in essentials) {
                if (asked != played && matcher.judge(asked, chroma).correct) wrong += "played $played, accepted as $asked"
            }
        }
        assertTrue(wrong.toString(), wrong.isEmpty())
    }

    @Test
    fun `says which chord it sounded like`() {
        val chroma = listen(strum(notes("Am"), seed = 5))!!
        val v = matcher.judge("C", chroma)
        assertFalse(v.correct)
        assertEquals("Am", v.soundsLike)
    }

    @Test
    fun `hint names an extra open string`() {
        // D, but the low E string was strummed too.
        val chroma = listen(strum(listOf(40) + notes("D"), seed = 3))!!
        val v = matcher.judge("D", chroma)
        println(v)
        assertFalse(v.correct)
        assertTrue(v.hints.toString(), v.hints.any { "low E" in it })
    }

    @Test
    fun `hint names a missing note and its finger`() {
        // D without the F# on the high E string (finger 2 muted it).
        val chroma = listen(strum(notes("D").dropLast(1), seed = 4))!!
        val v = matcher.judge("D", chroma)
        println(v)
        assertFalse(v.correct)
        assertTrue(v.hints.toString(), v.hints.any { "F#" in it && "finger 2" in it })
    }

    @Test
    fun `silence and noise are not strums`() {
        assertNull(listen(FloatArray(rate * 2)))
        val r = Random(9)
        assertNull(listen(FloatArray(rate * 2) { (r.nextDouble() * 2 - 1).toFloat() * 0.01f }))
    }

    @Test
    fun `templates include harmonics`() {
        val t = ChordMatcher.template(chords.getValue("D"))
        // D major: D, F#, A dominate; E shows up as the A strings' third harmonic.
        val top = t.indices.sortedByDescending { t[it] }.take(3).map { ChordTheory.NOTE_NAMES[it] }.toSet()
        assertEquals(setOf("D", "F#", "A"), top)
        assertTrue(t[4] > 0)
        assertNotNull(ChordMatcher.stringName(0))
    }
}
