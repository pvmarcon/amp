package com.pvmarcon.amp.domain.slskd

import com.pvmarcon.amp.domain.model.SlskdQualityFilter
import com.pvmarcon.amp.domain.model.SlskdRemoteFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlskdAlbumGrouperTest {

    @Test
    fun `parseFolderDisplayInfo parses Windows and Unix Soulseek folder paths`() {
        assertEquals(
            "Pink Floyd" to "Dark Side of the Moon",
            SlskdAlbumGrouper.parseFolderDisplayInfo(
                "Music\\Pink Floyd\\1973 - Dark Side of the Moon [FLAC]"
            )
        )
        assertEquals(
            "Radiohead" to "OK Computer",
            SlskdAlbumGrouper.parseFolderDisplayInfo(
                "/mnt/media/music/Radiohead/1997 - OK Computer (FLAC 24-bit)"
            )
        )
        assertEquals(
            "Tame Impala" to "Currents",
            SlskdAlbumGrouper.parseFolderDisplayInfo(
                "Downloads/Tame Impala - Currents [FLAC]"
            )
        )
        assertEquals(
            "Pink Floyd" to "The Wall",
            SlskdAlbumGrouper.parseFolderDisplayInfo(
                "Music\\Pink Floyd\\1979 - The Wall [FLAC]\\CD1"
            )
        )
        assertEquals(
            "Miles Davis" to "Kind of Blue",
            SlskdAlbumGrouper.parseFolderDisplayInfo(
                "C:\\Soulseek\\Miles Davis\\Kind of Blue"
            )
        )
    }

    @Test
    fun `groupAndRank groups by peer and folder while ignoring non-audio files`() {
        val responses = listOf(
            RawPeerSearchResponse(
                username = "peer_one",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 1_500_000L,
                files = listOf(
                    SlskdRemoteFile("Music\\Daft Punk\\2001 - Discovery [FLAC]\\01 - One More Time.flac", 35_000_000L, 950, 44100, 16),
                    SlskdRemoteFile("Music\\Daft Punk\\2001 - Discovery [FLAC]\\02 - Aerodynamic.flac", 28_000_000L, 920, 44100, 16),
                    SlskdRemoteFile("Music\\Daft Punk\\2001 - Discovery [FLAC]\\cover.jpg", 450_000L),
                    SlskdRemoteFile("Music\\Daft Punk\\2001 - Discovery [FLAC]\\rip.log", 12_000L),
                    SlskdRemoteFile("Music\\Daft Punk\\2013 - Random Access Memories [FLAC]\\01 - Give Life Back to Music.flac", 40_000_000L, 1020, 44100, 16)
                )
            )
        )

        val results = SlskdAlbumGrouper.groupAndRank(responses, SlskdQualityFilter.FLAC_ONLY)

        assertEquals(2, results.size)
        val discovery = results.first { it.displayTitle == "Discovery" }
        assertEquals("Daft Punk", discovery.displayArtist)
        assertEquals(2, discovery.trackCount)
        assertEquals(63_000_000L, discovery.totalSizeBytes)
        assertEquals("FLAC", discovery.formatLabel)
        assertTrue(discovery.isFlac)
        assertTrue(discovery.isLossless)
        assertEquals(935, discovery.avgBitRateKbps)
    }

    @Test
    fun `groupAndRank filters correctly across FLAC_ONLY, LOSSLESS, MP3_320_PLUS, and ANY`() {
        val responses = listOf(
            RawPeerSearchResponse(
                username = "flac_peer",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 2_000_000L,
                files = listOf(
                    SlskdRemoteFile("Music/Artist/Album FLAC/01.flac", 30_000_000L, 1000, 44100, 16)
                )
            ),
            RawPeerSearchResponse(
                username = "alac_peer",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 2_000_000L,
                files = listOf(
                    SlskdRemoteFile("Music/Artist/Album ALAC/01.alac", 28_000_000L, 980, 44100, 16)
                )
            ),
            RawPeerSearchResponse(
                username = "mp3_320_peer",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 2_000_000L,
                files = listOf(
                    SlskdRemoteFile("Music/Artist/Album MP3 320/01.mp3", 9_000_000L, 320, 44100, null)
                )
            ),
            RawPeerSearchResponse(
                username = "mp3_128_peer",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 2_000_000L,
                files = listOf(
                    SlskdRemoteFile("Music/Artist/Album MP3 128/01.mp3", 3_500_000L, 128, 44100, null)
                )
            ),
            RawPeerSearchResponse(
                username = "opus_peer",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 2_000_000L,
                files = listOf(
                    SlskdRemoteFile("Music/Artist/Album OPUS/01.opus", 4_500_000L, 192, 48000, null)
                )
            )
        )

        val flacOnly = SlskdAlbumGrouper.groupAndRank(responses, SlskdQualityFilter.FLAC_ONLY)
        assertEquals(listOf("flac_peer"), flacOnly.map { it.username })

        val lossless = SlskdAlbumGrouper.groupAndRank(responses, SlskdQualityFilter.LOSSLESS)
        assertEquals(setOf("flac_peer", "alac_peer"), lossless.map { it.username }.toSet())

        val mp3320Plus = SlskdAlbumGrouper.groupAndRank(responses, SlskdQualityFilter.MP3_320_PLUS)
        assertEquals(setOf("flac_peer", "alac_peer", "mp3_320_peer"), mp3320Plus.map { it.username }.toSet())
        val mp3Result = mp3320Plus.first { it.username == "mp3_320_peer" }
        assertEquals("MP3 320", mp3Result.formatLabel)
        assertFalse(mp3Result.isLossless)

        val any = SlskdAlbumGrouper.groupAndRank(responses, SlskdQualityFilter.ANY)
        assertEquals(5, any.size)
        assertEquals("OPUS", any.first { it.username == "opus_peer" }.formatLabel)
    }

    @Test
    fun `groupAndRank detects 24-bit FLAC and awards higher score than 16-bit FLAC`() {
        val responses = listOf(
            RawPeerSearchResponse(
                username = "peer_16bit",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 1_000_000L,
                files = (1..8).map { i ->
                    SlskdRemoteFile("Music/Artist/Album/$i.flac", 30_000_000L, 950, 44100, 16)
                }
            ),
            RawPeerSearchResponse(
                username = "peer_24bit",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 1_000_000L,
                files = (1..8).map { i ->
                    SlskdRemoteFile("Music/Artist/Album/$i.flac", 65_000_000L, 2400, 96000, 24)
                }
            )
        )

        val results = SlskdAlbumGrouper.groupAndRank(responses, SlskdQualityFilter.FLAC_ONLY)

        assertEquals(2, results.size)
        assertEquals("peer_24bit", results[0].username)
        assertEquals("FLAC 24-bit", results[0].formatLabel)
        assertEquals("peer_16bit", results[1].username)
        assertEquals("FLAC", results[1].formatLabel)
        assertEquals(5.0, results[0].score - results[1].score, 0.001)
    }

    @Test
    fun `groupAndRank prioritizes free upload slot, shorter queue, and full album completeness`() {
        val responses = listOf(
            RawPeerSearchResponse(
                username = "queued_peer",
                hasFreeUploadSlot = false,
                queueLength = 40,
                uploadSpeedBytesPerSec = 5_000_000L,
                files = (1..12).map { i ->
                    SlskdRemoteFile("Music/Artist/Full Album/$i.flac", 30_000_000L, 950, 44100, 16)
                }
            ),
            RawPeerSearchResponse(
                username = "single_track_free_slot",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 1_000_000L,
                files = listOf(
                    SlskdRemoteFile("Music/Artist/Single Track/01.flac", 30_000_000L, 950, 44100, 16)
                )
            ),
            RawPeerSearchResponse(
                username = "full_album_free_slot",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 1_000_000L,
                files = (1..12).map { i ->
                    SlskdRemoteFile("Music/Artist/Full Album/$i.flac", 30_000_000L, 950, 44100, 16)
                }
            )
        )

        val results = SlskdAlbumGrouper.groupAndRank(responses, SlskdQualityFilter.FLAC_ONLY)

        assertEquals(
            listOf("full_album_free_slot", "single_track_free_slot", "queued_peer"),
            results.map { it.username }
        )
    }

    @Test
    fun `groupAndRank caps output at 40 results`() {
        val responses = (1..55).map { idx ->
            RawPeerSearchResponse(
                username = "peer_$idx",
                hasFreeUploadSlot = true,
                queueLength = idx,
                uploadSpeedBytesPerSec = 1_000_000L,
                files = listOf(
                    SlskdRemoteFile("Music/Artist/Album $idx/01.flac", 25_000_000L, 900, 44100, 16)
                )
            )
        }

        val results = SlskdAlbumGrouper.groupAndRank(responses, SlskdQualityFilter.FLAC_ONLY)
        assertEquals(40, results.size)
    }
}
