package io.github.zivpeltz.guitaringo

import io.github.zivpeltz.guitaringo.data.curriculum.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 8b: the player's own chord charts. */
class SongsTest {
    private val known = listOf("A", "D", "E", "Em", "Am", "G", "C", "Dsus4")

    @Test
    fun `charts are cleaned and chord names fixed`() {
        assertEquals(Result.success("G | C D | Em | D"), Song.checkChart("g |c  d| EM |\nD|", known, 4))
        assertEquals(Result.success("Dsus4 D"), Song.checkChart("dsus4 d", known, 4))
    }

    @Test
    fun `bad charts say what's wrong`() {
        fun error(text: String, beats: Int = 4) = Song.checkChart(text, known, beats).exceptionOrNull()?.message.orEmpty()
        assertTrue(error("").startsWith("Type some bars"))
        assertTrue(error("G | Hm7"), error("G | Hm7").contains("Bar 2") && error("G | Hm7").contains("Hm7"))
        assertTrue(error("G C D", 4).contains("don't split 4 beats"))
        assertTrue(error("G C", 3).contains("don't split 3 beats"))
        assertEquals(Result.success("G C D"), Song.checkChart("G C D", known, 3))
    }

    @Test
    fun `my songs play as one unlabelled part`() {
        val song = Song.mine(5, "Mine", 90, 4, "G | C | D | G")
        assertEquals("my:5", song.id)
        assertTrue(song.mine)
        assertEquals(4, song.bars.size)
        assertTrue(song.bars.all { it.partStart == null })
        assertEquals(listOf("G", "C", "D"), song.chordIds)
    }
}
