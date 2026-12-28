package com.pvmarcon.amp.player

import com.pvmarcon.amp.domain.model.RepeatMode
import com.pvmarcon.amp.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class GaplessQueueSyncTest {

    private fun testSong(id: String): Song = Song(
        id = id,
        title = "Track $id",
        artist = "Artist",
        artistId = "artist-1",
        album = "Album",
        albumId = "album-1",
        trackNumber = 1,
        durationSeconds = 180,
        year = 2025,
        genre = "Electronic",
        coverArtId = null
    )

    @Test
    fun `appends next track when only current track is in player window`() {
        val action = GaplessLookaheadPlanner.planLookaheadAction(
            currentMediaIndex = 0,
            mediaItemIds = listOf("s1"),
            desiredNextSongId = "s2"
        )
        assertEquals(GaplessLookaheadPlanner.LookaheadAction.AppendNext("s2"), action)
    }

    @Test
    fun `returns NoOp when desired next track is already queued immediately after current`() {
        val action = GaplessLookaheadPlanner.planLookaheadAction(
            currentMediaIndex = 0,
            mediaItemIds = listOf("s1", "s2"),
            desiredNextSongId = "s2"
        )
        assertEquals(GaplessLookaheadPlanner.LookaheadAction.NoOp, action)
    }

    @Test
    fun `replaces stale lookahead item when queue is reordered or playNext inserts a different track`() {
        val action = GaplessLookaheadPlanner.planLookaheadAction(
            currentMediaIndex = 0,
            mediaItemIds = listOf("s1", "s2"),
            desiredNextSongId = "s3"
        )
        assertEquals(
            GaplessLookaheadPlanner.LookaheadAction.ReplaceAfter(
                removeFromIndex = 1,
                removeToIndexExclusive = 2,
                songId = "s3"
            ),
            action
        )
    }

    @Test
    fun `trims extra trailing items while preserving matching next lookahead item`() {
        val action = GaplessLookaheadPlanner.planLookaheadAction(
            currentMediaIndex = 0,
            mediaItemIds = listOf("s1", "s2", "s3"),
            desiredNextSongId = "s2"
        )
        assertEquals(
            GaplessLookaheadPlanner.LookaheadAction.ClearAfter(
                fromIndex = 2,
                toIndexExclusive = 3
            ),
            action
        )
    }

    @Test
    fun `clears stale lookahead item at end of queue when desiredNextSongId is null`() {
        val action = GaplessLookaheadPlanner.planLookaheadAction(
            currentMediaIndex = 0,
            mediaItemIds = listOf("s1", "s2"),
            desiredNextSongId = null
        )
        assertEquals(
            GaplessLookaheadPlanner.LookaheadAction.ClearAfter(
                fromIndex = 1,
                toIndexExclusive = 2
            ),
            action
        )
    }

    @Test
    fun `returns NoOp at end of queue when no lookahead item exists`() {
        val action = GaplessLookaheadPlanner.planLookaheadAction(
            currentMediaIndex = 0,
            mediaItemIds = listOf("s1"),
            desiredNextSongId = null
        )
        assertEquals(GaplessLookaheadPlanner.LookaheadAction.NoOp, action)
    }

    @Test
    fun `resolves normal album advance on auto transition`() {
        val state = QueueManager.setQueue(
            songs = listOf(testSong("s1"), testSong("s2"), testSong("s3")),
            startIndex = 0,
            repeatMode = RepeatMode.OFF
        )
        val nextIdx = GaplessLookaheadPlanner.resolveAutoTransitionIndex(state, "s2")
        assertEquals(1, nextIdx)
    }

    @Test
    fun `resolves repeat ONE transition back to same index`() {
        val state = QueueManager.setQueue(
            songs = listOf(testSong("s1"), testSong("s2")),
            startIndex = 0,
            repeatMode = RepeatMode.ONE
        )
        val nextIdx = GaplessLookaheadPlanner.resolveAutoTransitionIndex(state, "s1")
        assertEquals(0, nextIdx)
    }

    @Test
    fun `resolves repeat ALL wrap-around from last track to index 0`() {
        val state = QueueManager.setQueue(
            songs = listOf(testSong("s1"), testSong("s2"), testSong("s3")),
            startIndex = 2,
            repeatMode = RepeatMode.ALL
        )
        val nextIdx = GaplessLookaheadPlanner.resolveAutoTransitionIndex(state, "s1")
        assertEquals(0, nextIdx)
    }

    @Test
    fun `returns null when transitioned mediaId does not match expected next track`() {
        val state = QueueManager.setQueue(
            songs = listOf(testSong("s1"), testSong("s2"), testSong("s3")),
            startIndex = 0,
            repeatMode = RepeatMode.OFF
        )
        assertNull(GaplessLookaheadPlanner.resolveAutoTransitionIndex(state, "s3"))
    }

    @Test
    fun `RustDspNative gracefully reports unavailable on JVM without native library`() {
        assertFalse(RustDspNative.isAvailable)
    }
}
