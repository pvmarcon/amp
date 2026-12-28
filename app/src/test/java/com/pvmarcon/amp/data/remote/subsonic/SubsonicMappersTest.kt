package com.pvmarcon.amp.data.remote.subsonic

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubsonicMappersTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun `deserializes minimal Navidrome album response with missing optional fields`() {
        val payload = """
            {
              "subsonic-response": {
                "status": "ok",
                "version": "1.16.1",
                "openSubsonic": true,
                "album": {
                  "id": "al-1",
                  "name": "Frequência Noturna",
                  "artist": "Noite Elétrica",
                  "song": [
                    {
                      "id": "sg-1",
                      "title": "Neon",
                      "duration": 210,
                      "suffix": "flac",
                      "bitRate": 1411,
                      "starred": "2026-01-01T00:00:00Z"
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val envelope = json.decodeFromString<SubsonicEnvelope>(payload)
        assertTrue(envelope.response.isOk)
        assertTrue(envelope.response.openSubsonic)

        val album = envelope.response.album!!.toDomain()
        assertEquals("al-1", album.id)
        assertEquals("Frequência Noturna", album.title)
        assertEquals(1, album.songCount)
        assertEquals(1, album.songs.size)

        val song = album.songs.first()
        assertEquals("sg-1", song.id)
        assertEquals("FLAC", song.quality.format)
        assertEquals(1411, song.quality.bitRateKbps)
        assertEquals("FLAC · 1411 kbps", song.quality.badgeLabel)
        assertTrue(song.isStarred)
        assertEquals(1, song.discNumber)
    }

    @Test
    fun `maps structured synced lyrics with offset`() {
        val response = SubsonicResponseDto(
            status = "ok",
            lyricsList = LyricsListDto(
                structuredLyrics = listOf(
                    StructuredLyricsDto(
                        synced = true,
                        offset = 500L,
                        line = listOf(
                            StructuredLyricsLineDto(start = 10_000L, value = "Segunda"),
                            StructuredLyricsLineDto(start = 2_000L, value = "Primeira")
                        )
                    )
                )
            )
        )

        val lyrics = response.toSyncedLyrics(songId = "sg-10")
        assertNotNull(lyrics)
        assertTrue(lyrics!!.isSynced)
        assertEquals("OpenSubsonic", lyrics.source)
        assertEquals(2, lyrics.lines.size)
        assertEquals(2_500L, lyrics.lines[0].timeMs)
        assertEquals("Primeira", lyrics.lines[0].text)
        assertEquals(10_500L, lyrics.lines[1].timeMs)
        assertEquals("Segunda", lyrics.lines[1].text)
    }

    @Test
    fun `falls back to legacy LRC lyrics when structuredLyrics is absent`() {
        val response = SubsonicResponseDto(
            status = "ok",
            lyrics = LegacyLyricsDto(
                value = "[00:03.00]Verso um\n[00:09.50]Verso dois"
            )
        )

        val lyrics = response.toSyncedLyrics(songId = "sg-11")
        assertNotNull(lyrics)
        assertTrue(lyrics!!.isSynced)
        assertEquals("Subsonic", lyrics.source)
        assertEquals(2, lyrics.lines.size)
        assertEquals(3_000L, lyrics.lines[0].timeMs)
        assertEquals(9_500L, lyrics.lines[1].timeMs)
    }

    @Test
    fun `returns null when no lyrics are present`() {
        val response = SubsonicResponseDto(status = "ok")
        assertNull(response.toSyncedLyrics(songId = "sg-12"))
    }

    @Test
    fun `maps PlaylistDto and infers smart playlist from comment`() {
        val dto = PlaylistDto(
            id = "pl-1",
            name = "Smart Mix",
            comment = "Smart playlist gerada automaticamente",
            songCount = 2,
            duration = 400
        )

        val playlist = dto.toDomain()
        assertEquals("pl-1", playlist.id)
        assertTrue(playlist.isSmart)

        val regular = dto.copy(comment = "Para dirigir").toDomain()
        assertFalse(regular.isSmart)
    }
}
