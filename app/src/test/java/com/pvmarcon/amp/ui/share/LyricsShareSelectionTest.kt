package com.pvmarcon.amp.ui.share

import androidx.compose.ui.graphics.Color
import com.pvmarcon.amp.domain.model.LyricsLine
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.clampForDarkSurface
import com.pvmarcon.amp.ui.theme.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsShareSelectionTest {

    @Test
    fun `extractSelectableLines returns trimmed non-blank lines from synced lyrics`() {
        val synced = SyncedLyrics(
            songId = "song-1",
            isSynced = true,
            lines = listOf(
                LyricsLine(0L, "  First verse line  "),
                LyricsLine(1000L, "   "),
                LyricsLine(2000L, ""),
                LyricsLine(3000L, "Second verse line"),
                LyricsLine(4000L, "\tThird line\n")
            )
        )

        val result = extractSelectableLines(synced)
        assertEquals(listOf("First verse line", "Second verse line", "Third line"), result)
    }

    @Test
    fun `extractSelectableLines works for plain unsynced lyrics`() {
        val plain = SyncedLyrics(
            songId = "song-2",
            isSynced = false,
            lines = listOf(
                LyricsLine(0L, "Plain line one"),
                LyricsLine(0L, "   "),
                LyricsLine(0L, "Plain line two")
            )
        )

        assertEquals(listOf("Plain line one", "Plain line two"), extractSelectableLines(plain))
    }

    @Test
    fun `extractSelectableLines returns empty list for null or empty lyrics`() {
        assertEquals(emptyList<String>(), extractSelectableLines(null))
        assertEquals(
            emptyList<String>(),
            extractSelectableLines(SyncedLyrics(songId = "song-3", isSynced = false, lines = emptyList()))
        )
        assertEquals(
            emptyList<String>(),
            extractSelectableLines(
                SyncedLyrics(
                    songId = "song-4",
                    isSynced = true,
                    lines = listOf(LyricsLine(0L, "   "), LyricsLine(500L, ""))
                )
            )
        )
    }

    @Test
    fun `toggleLineSelection enforces max 4 lines cap and allows deselection and re-selection`() {
        var selected = emptySet<Int>()
        selected = toggleLineSelection(selected, 0)
        selected = toggleLineSelection(selected, 1)
        selected = toggleLineSelection(selected, 2)
        selected = toggleLineSelection(selected, 3)
        assertEquals(setOf(0, 1, 2, 3), selected)

        // 5th line must be ignored while at cap
        val afterCapAttempt = toggleLineSelection(selected, 4)
        assertEquals(setOf(0, 1, 2, 3), afterCapAttempt)
        assertFalse(4 in afterCapAttempt)

        // Deselecting an existing line reduces size below cap
        val afterDeselect = toggleLineSelection(afterCapAttempt, 1)
        assertEquals(setOf(0, 2, 3), afterDeselect)

        // Now selecting line 4 succeeds
        val afterReselect = toggleLineSelection(afterDeselect, 4)
        assertEquals(setOf(0, 2, 3, 4), afterReselect)
    }

    @Test
    fun `toggleLineSelection ignores negative indices`() {
        assertEquals(setOf(1), toggleLineSelection(setOf(1), -1))
    }

    @Test
    fun `orderedSelectedLines preserves natural song order even when tapped out of order`() {
        val allLines = listOf("Line A", "Line B", "Line C", "Line D", "Line E", "Line F")
        val tappedOutOfOrder = linkedSetOf(5, 1, 3, 0)

        val ordered = orderedSelectedLines(allLines, tappedOutOfOrder)
        assertEquals(listOf("Line A", "Line B", "Line D", "Line F"), ordered)
    }

    @Test
    fun `orderedSelectedLines caps result at MAX_LYRICS_SHARE_LINES and ignores out-of-bounds indices`() {
        val allLines = listOf("One", "Two", "Three", "Four", "Five")
        val oversizedSelection = setOf(-2, 0, 1, 2, 3, 4, 99)

        val ordered = orderedSelectedLines(allLines, oversizedSelection)
        assertEquals(MAX_LYRICS_SHARE_LINES, ordered.size)
        assertEquals(listOf("One", "Two", "Three", "Four"), ordered)
    }

    @Test
    fun `computeLyricFontSizePx scales down for longer lyrics and stays within bounds`() {
        val shortLines = listOf("Stay with me")
        val mediumLines = listOf(
            "City lights are fading in the midnight rain",
            "Every echo lingers down the empty lane",
            "Holding on to melodies we used to know"
        )
        val longLines = listOf(
            "We were running through the neon shadows chasing every single fleeting spark of dawn",
            "Every highway stretched before us like a ribbon woven out of silver starlight and song",
            "Even when the static tried to pull us under we kept singing louder through the storm",
            "Now the quiet room remembers every chorus that we painted on the walls before the dawn"
        )

        val shortSize = computeLyricFontSizePx(shortLines, baseSizePx = 56f, minSizePx = 36f)
        val mediumSize = computeLyricFontSizePx(mediumLines, baseSizePx = 56f, minSizePx = 36f)
        val longSize = computeLyricFontSizePx(longLines, baseSizePx = 56f, minSizePx = 36f)

        assertEquals(56f, shortSize, 0.01f)
        assertTrue("Expected medium ($mediumSize) < short ($shortSize)", mediumSize < shortSize)
        assertTrue("Expected long ($longSize) <= medium ($mediumSize)", longSize <= mediumSize)
        assertTrue("Expected long ($longSize) >= 36f", longSize >= 36f)
        assertEquals(36f, longSize, 0.01f)
    }

    @Test
    fun `deriveLyricsDynamicCardColor guarantees WCAG 4_5 contrast against white text`() {
        val sampleColors = listOf(
            Color(0xFFFFFFFF),
            Color(0xFF000000),
            Color(0xFFFFFF00),
            Color(0xFF00FFFF),
            Color(0xFFFF2D55),
            Color(0xFF1DB954)
        )

        sampleColors.forEach { raw ->
            val palette = clampForDarkSurface(raw)
            val cardBg = deriveLyricsDynamicCardColor(palette)
            val ratio = contrastRatio(AmpColors.TextPrimary, cardBg)
            assertTrue("Contrast $ratio for $raw must be >= 4.5:1", ratio >= 4.5)
        }
    }

    @Test
    fun `sanitizeLyricsFileName produces safe distinct names per format and theme`() {
        val cardBlack = sanitizeLyricsFileName("../song/1?x=2", LyricsShareFormat.CARD, LyricsCardTheme.OLED_BLACK)
        val storyAlbum = sanitizeLyricsFileName("../song/1?x=2", LyricsShareFormat.STORY, LyricsCardTheme.ALBUM_DYNAMIC)

        assertTrue(cardBlack.matches(Regex("^[A-Za-z0-9_-]+$")))
        assertTrue(storyAlbum.matches(Regex("^[A-Za-z0-9_-]+$")))
        assertTrue(cardBlack.endsWith("_card_black"))
        assertTrue(storyAlbum.endsWith("_story_album"))
    }
}
