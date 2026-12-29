package com.pvmarcon.amp.data.local.prefs

import com.pvmarcon.amp.domain.model.AudioQualityInfo
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.RepeatMode
import com.pvmarcon.amp.domain.model.ReplayGainInfo
import com.pvmarcon.amp.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSessionMapperTest {

    private fun sampleSong(
        index: Int,
        withReplayGain: Boolean = false,
        downloadStatus: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
        localPath: String? = null
    ): Song = Song(
        id = "song-$index",
        title = "Track $index",
        artist = "Artist $index",
        artistId = "artist-$index",
        album = "Album $index",
        albumId = "album-$index",
        trackNumber = index + 1,
        discNumber = 2,
        durationSeconds = 215,
        year = 2024,
        genre = "Electronic",
        coverArtId = "cover-$index",
        isStarred = index % 2 == 0,
        playCount = index.toLong() * 3L,
        quality = AudioQualityInfo(
            format = "FLAC",
            bitRateKbps = 1411,
            sampleRateHz = 44100,
            bitDepth = 16
        ),
        replayGain = if (withReplayGain) {
            ReplayGainInfo(
                trackGainDb = -6.25,
                albumGainDb = -5.5,
                trackPeak = 0.98,
                albumPeak = 0.99
            )
        } else {
            null
        },
        downloadStatus = downloadStatus,
        localPath = localPath
    )

    @Test
    fun `snapshot round trip preserves song fields quality replayGain and playback flags`() {
        val songs = listOf(
            sampleSong(
                index = 0,
                withReplayGain = true,
                downloadStatus = DownloadStatus.DOWNLOADED,
                localPath = "/data/amp/song-0.opus"
            ),
            sampleSong(index = 1, withReplayGain = false)
        )

        val snapshot = PlaybackSessionWindow.toSnapshot(
            serverBaseUrl = "https://music.example.com",
            isDemoMode = false,
            queue = songs,
            currentIndex = 1,
            positionMs = 84_500L,
            shuffleEnabled = true,
            repeatMode = RepeatMode.ALL
        )
        assertNotNull(snapshot)

        val encoded = PlaybackSessionWindow.encode(snapshot!!)
        val decoded = PlaybackSessionWindow.decode(encoded)
        assertNotNull(decoded)

        val restored = PlaybackSessionWindow.toDomainQueue(decoded!!)
        assertNotNull(restored)
        assertEquals("https://music.example.com", restored!!.serverBaseUrl)
        assertEquals(false, restored.isDemoMode)
        assertEquals(1, restored.currentIndex)
        assertEquals(84_500L, restored.positionMs)
        assertTrue(restored.shuffleEnabled)
        assertEquals(RepeatMode.ALL, restored.repeatMode)
        assertEquals(songs, restored.queue)
    }

    @Test
    fun `trimQueueAroundIndex keeps full queue when size is within limit`() {
        val songs = List(50) { sampleSong(it) }

        val (trimmed, remappedIndex) = PlaybackSessionWindow.trimQueueAroundIndex(
            queue = songs,
            currentIndex = 17,
            maxSize = PlaybackSessionWindow.MAX_PERSISTED_QUEUE_SIZE
        )

        assertEquals(50, trimmed.size)
        assertEquals(17, remappedIndex)
        assertEquals("song-17", trimmed[remappedIndex].id)
    }

    @Test
    fun `trimQueueAroundIndex preserves active song at start middle and end of large queue`() {
        val songs = List(450) { sampleSong(it) }

        val (startSlice, startIdx) = PlaybackSessionWindow.trimQueueAroundIndex(songs, currentIndex = 5)
        assertEquals(PlaybackSessionWindow.MAX_PERSISTED_QUEUE_SIZE, startSlice.size)
        assertEquals(5, startIdx)
        assertEquals("song-5", startSlice[startIdx].id)

        val (midSlice, midIdx) = PlaybackSessionWindow.trimQueueAroundIndex(songs, currentIndex = 225)
        assertEquals(PlaybackSessionWindow.MAX_PERSISTED_QUEUE_SIZE, midSlice.size)
        assertEquals(100, midIdx)
        assertEquals("song-225", midSlice[midIdx].id)

        val (endSlice, endIdx) = PlaybackSessionWindow.trimQueueAroundIndex(songs, currentIndex = 448)
        assertEquals(PlaybackSessionWindow.MAX_PERSISTED_QUEUE_SIZE, endSlice.size)
        assertEquals(198, endIdx)
        assertEquals("song-448", endSlice[endIdx].id)
    }

    @Test
    fun `toDomainQueue returns null for empty queue and clamps out of bounds index and negative position`() {
        val emptySnapshot = PlaybackSessionSnapshot(
            serverBaseUrl = "https://music.example.com",
            isDemoMode = false,
            queue = emptyList(),
            currentIndex = 0,
            positionMs = 1000L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF.name
        )
        assertNull(PlaybackSessionWindow.toDomainQueue(emptySnapshot))

        val baseSnapshot = PlaybackSessionWindow.toSnapshot(
            serverBaseUrl = "https://music.example.com",
            isDemoMode = true,
            queue = List(3) { sampleSong(it) },
            currentIndex = 1,
            positionMs = 12_000L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.ONE
        )!!

        val outOfBoundsHigh = baseSnapshot.copy(
            currentIndex = 99,
            positionMs = -500L,
            repeatMode = "UNKNOWN_MODE"
        )
        val restoredHigh = PlaybackSessionWindow.toDomainQueue(outOfBoundsHigh)
        assertNotNull(restoredHigh)
        assertEquals(2, restoredHigh!!.currentIndex)
        assertEquals(0L, restoredHigh.positionMs)
        assertEquals(RepeatMode.OFF, restoredHigh.repeatMode)

        val outOfBoundsLow = baseSnapshot.copy(currentIndex = -10)
        val restoredLow = PlaybackSessionWindow.toDomainQueue(outOfBoundsLow)
        assertNotNull(restoredLow)
        assertEquals(0, restoredLow!!.currentIndex)
    }

    @Test
    fun `decode returns null for corrupted json`() {
        assertNull(PlaybackSessionWindow.decode("{not-valid-json"))
        assertNull(PlaybackSessionWindow.decode(""))
    }
}
