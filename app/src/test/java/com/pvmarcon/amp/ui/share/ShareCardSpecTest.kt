package com.pvmarcon.amp.ui.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareCardSpecTest {

    @Test
    fun `stories format has 9 to 16 dimensions and aspect ratio`() {
        val format = ShareCardFormat.STORIES_9_16
        assertEquals(1080, format.widthPx)
        assertEquals(1920, format.heightPx)
        assertEquals("Stories (9:16)", format.label)
        assertEquals(9f / 16f, format.aspectRatio, 0.0001f)
    }

    @Test
    fun `square format has 1 to 1 dimensions and aspect ratio`() {
        val format = ShareCardFormat.SQUARE_1_1
        assertEquals(1080, format.widthPx)
        assertEquals(1080, format.heightPx)
        assertEquals("Quadrado (1:1)", format.label)
        assertEquals(1f, format.aspectRatio, 0.0001f)
    }

    @Test
    fun `buildShareCaption formats title and artist in PT-BR`() {
        val data = ShareCardData(
            songId = "song-1",
            title = "Midnight City",
            artist = "M83",
            album = "Hurry Up, We're Dreaming",
            qualityBadge = "FLAC · 1411 kbps",
            coverArtId = "cover-1",
            coverArtUrl = null
        )

        assertEquals(
            "Ouvindo \"Midnight City\" — M83 no amp",
            buildShareCaption(data)
        )
    }

    @Test
    fun `buildShareCaption trims whitespace and handles blank artist`() {
        val data = ShareCardData(
            songId = "song-2",
            title = "  Resonance  ",
            artist = "   ",
            album = "Odyssey",
            qualityBadge = "",
            coverArtId = null,
            coverArtUrl = null
        )

        assertEquals(
            "Ouvindo \"Resonance\" no amp",
            buildShareCaption(data)
        )
    }

    @Test
    fun `buildShareCaption appends trimmed shareUrl on a new line when provided`() {
        val data = ShareCardData(
            songId = "song-1",
            title = "Midnight City",
            artist = "M83",
            album = "Hurry Up, We're Dreaming",
            qualityBadge = "FLAC · 1411 kbps",
            coverArtId = "cover-1",
            coverArtUrl = null
        )

        assertEquals(
            "Ouvindo \"Midnight City\" — M83 no amp\nhttps://music.example.com/share/abc123",
            buildShareCaption(data, shareUrl = "  https://music.example.com/share/abc123  ")
        )
    }

    @Test
    fun `buildShareCaption ignores null and blank shareUrl`() {
        val data = ShareCardData(
            songId = "song-1",
            title = "Midnight City",
            artist = "M83",
            album = "Hurry Up, We're Dreaming",
            qualityBadge = "FLAC · 1411 kbps",
            coverArtId = "cover-1",
            coverArtUrl = null
        )

        assertEquals(
            "Ouvindo \"Midnight City\" — M83 no amp",
            buildShareCaption(data, shareUrl = null)
        )
        assertEquals(
            "Ouvindo \"Midnight City\" — M83 no amp",
            buildShareCaption(data, shareUrl = "   ")
        )
    }

    @Test
    fun `sanitizeFileName strips slashes and special characters`() {
        val name = sanitizeFileName("../../etc/passwd?foo=bar & baz!", ShareCardFormat.STORIES_9_16)

        assertFalse(name.contains("/"))
        assertFalse(name.contains("\\"))
        assertFalse(name.contains(".."))
        assertFalse(name.contains(" "))
        assertTrue(name.matches(Regex("^[A-Za-z0-9_-]+$")))
        assertTrue(name.endsWith("_stories"))
    }

    @Test
    fun `sanitizeFileName handles empty and blank song ids safely`() {
        val emptyName = sanitizeFileName("", ShareCardFormat.SQUARE_1_1)
        val blankName = sanitizeFileName("   ///   ", ShareCardFormat.SQUARE_1_1)

        assertEquals("amp_share_track_square", emptyName)
        assertEquals("amp_share_track_square", blankName)
    }

    @Test
    fun `sanitizeFileName produces distinct names per format and caps long ids`() {
        val longId = "a".repeat(120)
        val storiesName = sanitizeFileName(longId, ShareCardFormat.STORIES_9_16)
        val squareName = sanitizeFileName(longId, ShareCardFormat.SQUARE_1_1)

        assertNotEquals(storiesName, squareName)
        assertTrue(storiesName.length <= "amp_share_".length + 48 + "_stories".length)
        assertTrue(squareName.endsWith("_square"))
    }

    @Test
    fun `colorChannelsToHex formats RGB channels and clamps bounds`() {
        assertEquals("#000000", colorChannelsToHex(0f, 0f, 0f))
        assertEquals("#FFFFFF", colorChannelsToHex(1f, 1f, 1f))
        assertEquals("#FF0080", colorChannelsToHex(1.5f, -0.2f, 0.502f))
    }
}
