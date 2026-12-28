package com.pvmarcon.amp.domain.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses standard LRC timestamps with 1, 2 and 3 digit fractions and sorts lines`() {
        val raw = """
            [ti:Neon na Avenida]
            [00:15.5]Terceira linha
            [00:02.05]Primeira linha
            [01:05.123]Quarta linha
            [00:08.50]Segunda linha
        """.trimIndent()

        val result = LrcParser.parse(songId = "song-1", rawText = raw, source = "Test")

        assertEquals("song-1", result.songId)
        assertTrue(result.isSynced)
        assertEquals("Test", result.source)
        assertEquals(4, result.lines.size)

        assertEquals(2_050L, result.lines[0].timeMs)
        assertEquals("Primeira linha", result.lines[0].text)

        assertEquals(8_500L, result.lines[1].timeMs)
        assertEquals("Segunda linha", result.lines[1].text)

        assertEquals(15_500L, result.lines[2].timeMs)
        assertEquals("Terceira linha", result.lines[2].text)

        assertEquals(65_123L, result.lines[3].timeMs)
        assertEquals("Quarta linha", result.lines[3].text)
    }

    @Test
    fun `expands multiple timestamps on a single line`() {
        val raw = "[00:10.00][00:30.00]Refrão repetido"

        val result = LrcParser.parse(songId = "song-2", rawText = raw)

        assertTrue(result.isSynced)
        assertEquals(2, result.lines.size)
        assertEquals(10_000L, result.lines[0].timeMs)
        assertEquals(30_000L, result.lines[1].timeMs)
        assertEquals("Refrão repetido", result.lines[0].text)
        assertEquals("Refrão repetido", result.lines[1].text)
    }

    @Test
    fun `falls back to unsynced plain lines when no timestamps exist`() {
        val raw = """
            [ar:Artista]
            Linha um

            Linha dois
        """.trimIndent()

        val result = LrcParser.parse(songId = "song-3", rawText = raw)

        assertFalse(result.isSynced)
        assertEquals(2, result.lines.size)
        assertEquals("Linha um", result.lines[0].text)
        assertEquals("Linha dois", result.lines[1].text)
    }

    @Test
    fun `findActiveLineIndex returns expected index across playback timeline`() {
        val raw = """
            [00:05.00]Linha A
            [00:10.00]Linha B
            [00:20.00]Linha C
        """.trimIndent()
        val lyrics = LrcParser.parse(songId = "song-4", rawText = raw)

        assertEquals(-1, LrcParser.findActiveLineIndex(lyrics, 4_999L))
        assertEquals(0, LrcParser.findActiveLineIndex(lyrics, 5_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(lyrics, 9_999L))
        assertEquals(1, LrcParser.findActiveLineIndex(lyrics, 10_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(lyrics, 45_000L))
    }

    @Test
    fun `findActiveLineIndex returns -1 for unsynced lyrics`() {
        val lyrics = LrcParser.parse(songId = "song-5", rawText = "Sem marcação de tempo")
        assertEquals(-1, LrcParser.findActiveLineIndex(lyrics, 5_000L))
    }
}
