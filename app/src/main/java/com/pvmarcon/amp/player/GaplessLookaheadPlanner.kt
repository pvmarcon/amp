package com.pvmarcon.amp.player

/**
 * Pure planner for maintaining ExoPlayer's 2-track gapless lookahead window
 * (`[currentMediaItem, nextMediaItem]`) and resolving automatic track transitions.
 */
internal object GaplessLookaheadPlanner {

    sealed interface LookaheadAction {
        data object NoOp : LookaheadAction
        data class ClearAfter(val fromIndex: Int, val toIndexExclusive: Int) : LookaheadAction
        data class AppendNext(val songId: String) : LookaheadAction
        data class ReplaceAfter(
            val removeFromIndex: Int,
            val removeToIndexExclusive: Int,
            val songId: String
        ) : LookaheadAction
    }

    fun planLookaheadAction(
        currentMediaIndex: Int,
        mediaItemIds: List<String>,
        desiredNextSongId: String?
    ): LookaheadAction {
        if (currentMediaIndex !in mediaItemIds.indices) {
            return LookaheadAction.NoOp
        }

        val nextSlotIndex = currentMediaIndex + 1

        if (desiredNextSongId == null) {
            return if (nextSlotIndex < mediaItemIds.size) {
                LookaheadAction.ClearAfter(
                    fromIndex = nextSlotIndex,
                    toIndexExclusive = mediaItemIds.size
                )
            } else {
                LookaheadAction.NoOp
            }
        }

        if (nextSlotIndex >= mediaItemIds.size) {
            return LookaheadAction.AppendNext(desiredNextSongId)
        }

        if (mediaItemIds[nextSlotIndex] == desiredNextSongId) {
            return if (mediaItemIds.size > nextSlotIndex + 1) {
                LookaheadAction.ClearAfter(
                    fromIndex = nextSlotIndex + 1,
                    toIndexExclusive = mediaItemIds.size
                )
            } else {
                LookaheadAction.NoOp
            }
        }

        return LookaheadAction.ReplaceAfter(
            removeFromIndex = nextSlotIndex,
            removeToIndexExclusive = mediaItemIds.size,
            songId = desiredNextSongId
        )
    }

    fun resolveAutoTransitionIndex(
        queueState: QueueState,
        transitionedMediaId: String
    ): Int? {
        val expectedNextIdx = QueueManager.nextIndex(
            currentIndex = queueState.currentIndex,
            size = queueState.queue.size,
            repeatMode = queueState.repeatMode,
            isManualSkip = false
        ) ?: return null

        val expectedSong = queueState.queue.getOrNull(expectedNextIdx) ?: return null
        return if (expectedSong.id == transitionedMediaId) expectedNextIdx else null
    }
}
