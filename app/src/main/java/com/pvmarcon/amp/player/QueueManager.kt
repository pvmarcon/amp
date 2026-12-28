package com.pvmarcon.amp.player

import com.pvmarcon.amp.domain.model.RepeatMode
import com.pvmarcon.amp.domain.model.Song
import kotlin.random.Random

data class QueueState(
    val queue: List<Song> = emptyList(),
    val originalQueue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF
) {
    val currentSong: Song?
        get() = queue.getOrNull(currentIndex)

    val isEmpty: Boolean
        get() = queue.isEmpty()
}

/**
 * Pure Kotlin immutable state helper for playback queue management.
 */
object QueueManager {

    fun setQueue(
        songs: List<Song>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        repeatMode: RepeatMode = RepeatMode.OFF,
        random: Random = Random.Default
    ): QueueState {
        if (songs.isEmpty()) {
            return QueueState(
                queue = emptyList(),
                originalQueue = emptyList(),
                currentIndex = -1,
                shuffleEnabled = shuffle,
                repeatMode = repeatMode
            )
        }

        val original = songs.toList()
        val clampedStart = startIndex.coerceIn(0, original.lastIndex)

        return if (!shuffle) {
            QueueState(
                queue = original,
                originalQueue = original,
                currentIndex = clampedStart,
                shuffleEnabled = false,
                repeatMode = repeatMode
            )
        } else {
            val pinned = original[clampedStart]
            val remaining = original
                .filterIndexed { index, _ -> index != clampedStart }
                .shuffled(random)
            QueueState(
                queue = listOf(pinned) + remaining,
                originalQueue = original,
                currentIndex = 0,
                shuffleEnabled = true,
                repeatMode = repeatMode
            )
        }
    }

    fun nextIndex(
        currentIndex: Int,
        size: Int,
        repeatMode: RepeatMode,
        isManualSkip: Boolean = false
    ): Int? {
        if (size <= 0) return null
        if (currentIndex < 0) return 0

        if (repeatMode == RepeatMode.ONE && !isManualSkip) {
            return currentIndex.coerceIn(0, size - 1)
        }

        val candidate = currentIndex + 1
        return when {
            candidate < size -> candidate
            repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    fun previousIndex(
        currentIndex: Int,
        size: Int,
        repeatMode: RepeatMode
    ): Int? {
        if (size <= 0) return null
        if (currentIndex < 0) return 0

        return when {
            currentIndex > 0 -> currentIndex - 1
            repeatMode == RepeatMode.ALL -> size - 1
            else -> null
        }
    }

    fun reorder(state: QueueState, fromIndex: Int, toIndex: Int): QueueState {
        if (fromIndex !in state.queue.indices || toIndex !in state.queue.indices) {
            return state
        }
        if (fromIndex == toIndex) return state

        val updatedQueue = state.queue.toMutableList()
        val movedSong = updatedQueue.removeAt(fromIndex)
        updatedQueue.add(toIndex, movedSong)

        val newCurrentIndex = when {
            state.currentIndex == fromIndex -> toIndex
            fromIndex < state.currentIndex && toIndex >= state.currentIndex -> state.currentIndex - 1
            fromIndex > state.currentIndex && toIndex <= state.currentIndex -> state.currentIndex + 1
            else -> state.currentIndex
        }

        val updatedOriginal = if (state.shuffleEnabled) {
            state.originalQueue
        } else {
            updatedQueue.toList()
        }

        return state.copy(
            queue = updatedQueue.toList(),
            originalQueue = updatedOriginal,
            currentIndex = newCurrentIndex
        )
    }

    fun removeAt(state: QueueState, index: Int): QueueState {
        if (index !in state.queue.indices) return state

        val removedSong = state.queue[index]
        val updatedQueue = state.queue.toMutableList().apply { removeAt(index) }

        val updatedOriginal = if (state.shuffleEnabled) {
            state.originalQueue.toMutableList().apply {
                val origIndex = indexOfFirst { it.id == removedSong.id }
                if (origIndex >= 0) removeAt(origIndex)
            }.toList()
        } else {
            updatedQueue.toList()
        }

        if (updatedQueue.isEmpty()) {
            return state.copy(
                queue = emptyList(),
                originalQueue = emptyList(),
                currentIndex = -1
            )
        }

        val newCurrentIndex = when {
            index < state.currentIndex -> state.currentIndex - 1
            index == state.currentIndex -> state.currentIndex.coerceAtMost(updatedQueue.lastIndex)
            else -> state.currentIndex
        }

        return state.copy(
            queue = updatedQueue.toList(),
            originalQueue = updatedOriginal,
            currentIndex = newCurrentIndex
        )
    }

    fun playNext(state: QueueState, song: Song): QueueState {
        if (state.queue.isEmpty()) {
            return state.copy(
                queue = listOf(song),
                originalQueue = listOf(song),
                currentIndex = 0
            )
        }

        val insertIndex = (state.currentIndex + 1).coerceIn(0, state.queue.size)
        val updatedQueue = state.queue.toMutableList().apply {
            add(insertIndex, song)
        }.toList()

        val updatedOriginal = if (state.shuffleEnabled) {
            val currentId = state.currentSong?.id
            val origCurrentIndex = if (currentId != null) {
                state.originalQueue.indexOfFirst { it.id == currentId }
            } else {
                -1
            }
            val origInsertIndex = (origCurrentIndex + 1).coerceIn(0, state.originalQueue.size)
            state.originalQueue.toMutableList().apply {
                add(origInsertIndex, song)
            }.toList()
        } else {
            updatedQueue
        }

        return state.copy(
            queue = updatedQueue,
            originalQueue = updatedOriginal
        )
    }

    fun addToQueue(state: QueueState, song: Song): QueueState {
        if (state.queue.isEmpty()) {
            return state.copy(
                queue = listOf(song),
                originalQueue = listOf(song),
                currentIndex = 0
            )
        }

        val updatedQueue = state.queue + song
        val updatedOriginal = if (state.shuffleEnabled) {
            state.originalQueue + song
        } else {
            updatedQueue
        }

        return state.copy(
            queue = updatedQueue,
            originalQueue = updatedOriginal
        )
    }

    fun toggleShuffle(state: QueueState, random: Random = Random.Default): QueueState {
        if (state.queue.isEmpty()) {
            return state.copy(shuffleEnabled = !state.shuffleEnabled)
        }

        return if (!state.shuffleEnabled) {
            val currentSong = state.currentSong
            if (currentSong == null) {
                val shuffled = state.queue.shuffled(random)
                state.copy(
                    queue = shuffled,
                    originalQueue = state.queue,
                    currentIndex = 0,
                    shuffleEnabled = true
                )
            } else {
                val remaining = state.queue
                    .filterIndexed { index, _ -> index != state.currentIndex }
                    .shuffled(random)
                state.copy(
                    queue = listOf(currentSong) + remaining,
                    originalQueue = state.queue,
                    currentIndex = 0,
                    shuffleEnabled = true
                )
            }
        } else {
            val restored = state.originalQueue.ifEmpty { state.queue }
            val currentId = state.currentSong?.id
            val restoredIndex = if (currentId != null) {
                restored.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: 0
            } else {
                0
            }
            state.copy(
                queue = restored,
                originalQueue = restored,
                currentIndex = restoredIndex,
                shuffleEnabled = false
            )
        }
    }

    fun cycleRepeatMode(mode: RepeatMode): RepeatMode = when (mode) {
        RepeatMode.OFF -> RepeatMode.ALL
        RepeatMode.ALL -> RepeatMode.ONE
        RepeatMode.ONE -> RepeatMode.OFF
    }

    fun cycleRepeatMode(state: QueueState): QueueState =
        state.copy(repeatMode = cycleRepeatMode(state.repeatMode))

    fun selectIndex(state: QueueState, index: Int): QueueState {
        if (index !in state.queue.indices) return state
        return state.copy(currentIndex = index)
    }

    fun updateSongStar(state: QueueState, songId: String, isStarred: Boolean): QueueState {
        val updatedQueue = state.queue.map { song ->
            if (song.id == songId) song.copy(isStarred = isStarred) else song
        }
        val updatedOriginal = state.originalQueue.map { song ->
            if (song.id == songId) song.copy(isStarred = isStarred) else song
        }
        return state.copy(
            queue = updatedQueue,
            originalQueue = updatedOriginal
        )
    }
}
