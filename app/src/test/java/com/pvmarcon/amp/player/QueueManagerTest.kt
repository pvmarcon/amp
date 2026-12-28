package com.pvmarcon.amp.player

import com.pvmarcon.amp.domain.model.RepeatMode
import com.pvmarcon.amp.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QueueManagerTest {

    private fun song(id: String, title: String = "Track $id") = Song(
        id = id,
        title = title,
        artist = "Artist",
        artistId = "artist-1",
        album = "Album",
        albumId = "album-1",
        trackNumber = id.toIntOrNull(),
        durationSeconds = 200,
        year = 2024,
        genre = "Rock",
        coverArtId = "cover-1"
    )

    private val sampleSongs = listOf(song("1"), song("2"), song("3"), song("4"), song("5"))

    @Test
    fun `setQueue initializes queue and clamps startIndex`() {
        val state = QueueManager.setQueue(sampleSongs, startIndex = 2, shuffle = false)

        assertEquals(sampleSongs, state.queue)
        assertEquals(sampleSongs, state.originalQueue)
        assertEquals(2, state.currentIndex)
        assertEquals("3", state.currentSong?.id)
        assertFalse(state.shuffleEnabled)
    }

    @Test
    fun `setQueue with empty list returns empty state`() {
        val state = QueueManager.setQueue(emptyList(), startIndex = 0, shuffle = true)

        assertTrue(state.isEmpty)
        assertEquals(-1, state.currentIndex)
        assertNull(state.currentSong)
        assertTrue(state.shuffleEnabled)
    }

    @Test
    fun `setQueue with shuffle pins starting song at index 0 and preserves original order`() {
        val state = QueueManager.setQueue(
            songs = sampleSongs,
            startIndex = 3,
            shuffle = true,
            random = Random(42)
        )

        assertTrue(state.shuffleEnabled)
        assertEquals(0, state.currentIndex)
        assertEquals("4", state.queue.first().id)
        assertEquals(sampleSongs.size, state.queue.size)
        assertEquals(sampleSongs.map { it.id }.toSet(), state.queue.map { it.id }.toSet())
        assertEquals(sampleSongs, state.originalQueue)
    }

    @Test
    fun `toggleShuffle pins current song at index 0 and restores original order on unshuffle`() {
        val initial = QueueManager.setQueue(sampleSongs, startIndex = 2, shuffle = false)

        val shuffled = QueueManager.toggleShuffle(initial, random = Random(99))
        assertTrue(shuffled.shuffleEnabled)
        assertEquals(0, shuffled.currentIndex)
        assertEquals("3", shuffled.currentSong?.id)
        assertEquals(sampleSongs, shuffled.originalQueue)

        // Move to another song in the shuffled queue, then unshuffle
        val advanced = QueueManager.selectIndex(shuffled, 2)
        val selectedId = advanced.currentSong?.id

        val unshuffled = QueueManager.toggleShuffle(advanced, random = Random(99))
        assertFalse(unshuffled.shuffleEnabled)
        assertEquals(sampleSongs, unshuffled.queue)
        assertEquals(selectedId, unshuffled.currentSong?.id)
        assertEquals(sampleSongs.indexOfFirst { it.id == selectedId }, unshuffled.currentIndex)
    }

    @Test
    fun `cycleRepeatMode transitions OFF to ALL to ONE to OFF`() {
        var state = QueueManager.setQueue(sampleSongs)
        assertEquals(RepeatMode.OFF, state.repeatMode)

        state = QueueManager.cycleRepeatMode(state)
        assertEquals(RepeatMode.ALL, state.repeatMode)

        state = QueueManager.cycleRepeatMode(state)
        assertEquals(RepeatMode.ONE, state.repeatMode)

        state = QueueManager.cycleRepeatMode(state)
        assertEquals(RepeatMode.OFF, state.repeatMode)
    }

    @Test
    fun `nextIndex and previousIndex handle repeat modes correctly`() {
        // Repeat OFF
        assertEquals(1, QueueManager.nextIndex(0, 3, RepeatMode.OFF))
        assertNull(QueueManager.nextIndex(2, 3, RepeatMode.OFF))
        assertNull(QueueManager.previousIndex(0, 3, RepeatMode.OFF))
        assertEquals(1, QueueManager.previousIndex(2, 3, RepeatMode.OFF))

        // Repeat ALL
        assertEquals(0, QueueManager.nextIndex(2, 3, RepeatMode.ALL))
        assertEquals(2, QueueManager.previousIndex(0, 3, RepeatMode.ALL))

        // Repeat ONE (auto-advance repeats current, manual skip moves forward)
        assertEquals(1, QueueManager.nextIndex(1, 3, RepeatMode.ONE, isManualSkip = false))
        assertEquals(2, QueueManager.nextIndex(1, 3, RepeatMode.ONE, isManualSkip = true))
        assertNull(QueueManager.nextIndex(2, 3, RepeatMode.ONE, isManualSkip = true))
        assertNull(QueueManager.previousIndex(0, 3, RepeatMode.ONE))
        assertEquals(1, QueueManager.previousIndex(2, 3, RepeatMode.ONE))

        // Empty queue
        assertNull(QueueManager.nextIndex(0, 0, RepeatMode.ALL))
        assertNull(QueueManager.previousIndex(0, 0, RepeatMode.ALL))
    }

    @Test
    fun `reorder moving item before currentIndex to after currentIndex decrements currentIndex`() {
        val state = QueueManager.setQueue(sampleSongs, startIndex = 2) // current = "3"
        val reordered = QueueManager.reorder(state, fromIndex = 0, toIndex = 3)

        assertEquals(listOf("2", "3", "4", "1", "5"), reordered.queue.map { it.id })
        assertEquals(1, reordered.currentIndex)
        assertEquals("3", reordered.currentSong?.id)
    }

    @Test
    fun `reorder moving item after currentIndex to before currentIndex increments currentIndex`() {
        val state = QueueManager.setQueue(sampleSongs, startIndex = 2) // current = "3"
        val reordered = QueueManager.reorder(state, fromIndex = 4, toIndex = 1)

        assertEquals(listOf("1", "5", "2", "3", "4"), reordered.queue.map { it.id })
        assertEquals(3, reordered.currentIndex)
        assertEquals("3", reordered.currentSong?.id)
    }

    @Test
    fun `reorder moving currentIndex updates currentIndex to destination`() {
        val state = QueueManager.setQueue(sampleSongs, startIndex = 1) // current = "2"
        val reordered = QueueManager.reorder(state, fromIndex = 1, toIndex = 4)

        assertEquals(listOf("1", "3", "4", "5", "2"), reordered.queue.map { it.id })
        assertEquals(4, reordered.currentIndex)
        assertEquals("2", reordered.currentSong?.id)
    }

    @Test
    fun `reorder moving items on same side of currentIndex keeps currentIndex unchanged`() {
        val state = QueueManager.setQueue(sampleSongs, startIndex = 2) // current = "3"
        val reordered = QueueManager.reorder(state, fromIndex = 3, toIndex = 4)

        assertEquals(listOf("1", "2", "3", "5", "4"), reordered.queue.map { it.id })
        assertEquals(2, reordered.currentIndex)
        assertEquals("3", reordered.currentSong?.id)
    }

    @Test
    fun `playNext inserts song immediately after currentIndex`() {
        val state = QueueManager.setQueue(sampleSongs, startIndex = 1) // current = "2"
        val extra = song("99")

        val updated = QueueManager.playNext(state, extra)

        assertEquals(listOf("1", "2", "99", "3", "4", "5"), updated.queue.map { it.id })
        assertEquals(1, updated.currentIndex)
        assertEquals("2", updated.currentSong?.id)
    }

    @Test
    fun `playNext on empty queue sets song as current at index 0`() {
        val extra = song("99")
        val updated = QueueManager.playNext(QueueState(), extra)

        assertEquals(listOf("99"), updated.queue.map { it.id })
        assertEquals(0, updated.currentIndex)
    }

    @Test
    fun `addToQueue appends song to end without changing currentIndex`() {
        val state = QueueManager.setQueue(sampleSongs, startIndex = 2)
        val extra = song("99")

        val updated = QueueManager.addToQueue(state, extra)

        assertEquals(listOf("1", "2", "3", "4", "5", "99"), updated.queue.map { it.id })
        assertEquals(2, updated.currentIndex)
    }

    @Test
    fun `removeAt before currentIndex decrements currentIndex`() {
        val state = QueueManager.setQueue(sampleSongs, startIndex = 2) // current = "3"
        val updated = QueueManager.removeAt(state, 0)

        assertEquals(listOf("2", "3", "4", "5"), updated.queue.map { it.id })
        assertEquals(1, updated.currentIndex)
        assertEquals("3", updated.currentSong?.id)
    }

    @Test
    fun `removeAt at currentIndex keeps index clamped to next available song`() {
        val state = QueueManager.setQueue(sampleSongs, startIndex = 4) // last song "5"
        val updated = QueueManager.removeAt(state, 4)

        assertEquals(listOf("1", "2", "3", "4"), updated.queue.map { it.id })
        assertEquals(3, updated.currentIndex)
        assertEquals("4", updated.currentSong?.id)
    }

    @Test
    fun `removeAt last remaining song empties queue`() {
        val state = QueueManager.setQueue(listOf(song("1")), startIndex = 0)
        val updated = QueueManager.removeAt(state, 0)

        assertTrue(updated.isEmpty)
        assertEquals(-1, updated.currentIndex)
        assertNull(updated.currentSong)
    }
}
