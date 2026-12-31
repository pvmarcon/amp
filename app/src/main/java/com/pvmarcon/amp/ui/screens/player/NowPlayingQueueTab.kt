package com.pvmarcon.amp.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.PlaybackState
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueueModeContent(
    playbackState: PlaybackState,
    coverArtUrlBuilder: (String?) -> String?,
    onPlayIndex: (Int) -> Unit,
    onReorder: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val haptics = LocalHapticFeedback.current
    val currentSong = playbackState.currentSong
    val queue = playbackState.queue
    val currentIndex = playbackState.currentIndex

    val upcomingSongs = remember(queue, currentIndex) {
        if (currentIndex in queue.indices && currentIndex + 1 < queue.size) {
            queue.subList(currentIndex + 1, queue.size)
        } else {
            emptyList()
        }
    }

    val upcomingKeyed = remember(upcomingSongs) {
        val seen = mutableMapOf<String, Int>()
        upcomingSongs.map { song ->
            val occurrence = seen.getOrDefault(song.id, 0)
            seen[song.id] = occurrence + 1
            "${song.id}#$occurrence" to song
        }
    }

    var draggedItemKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val latestUpcomingKeyed by rememberUpdatedState(upcomingKeyed)
    val latestCurrentIndex by rememberUpdatedState(currentIndex)
    val latestOnReorder by rememberUpdatedState(onReorder)
    val latestOnRemove by rememberUpdatedState(onRemove)
    val rowStepPx = with(LocalDensity.current) {
        (AmpSpacing.TrackRowMinHeight + AmpSpacing.Xs).toPx()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("now_playing_queue_list"),
        contentPadding = PaddingValues(
            start = AmpSpacing.Md,
            end = AmpSpacing.Md,
            top = AmpSpacing.Xs,
            bottom = AmpSpacing.Lg
        ),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
    ) {
        if (currentSong != null) {
            item(key = "queue_now_header", contentType = "section_header") {
                Text(
                    text = stringResource(R.string.ps_queue_now_playing),
                    style = AmpTextStyles.Headline,
                    color = AmpColors.TextSecondary,
                    modifier = Modifier.padding(vertical = AmpSpacing.Xxs)
                )
            }

            item(key = "queue_current_${currentSong.id}", contentType = "queue_current") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AmpRadii.MediumShape)
                        .background(AmpColors.Surface1.copy(alpha = 0.85f))
                        .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
                        .padding(AmpSpacing.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                ) {
                    ArtworkImage(
                        coverArtId = currentSong.coverArtId,
                        coverArtUrl = coverArtUrlBuilder(currentSong.coverArtId),
                        contentDescription = null,
                        cornerRadius = AmpRadii.Small,
                        modifier = Modifier.size(46.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSong.title,
                            style = AmpTextStyles.Body.copy(fontWeight = FontWeight.SemiBold),
                            color = dynamicColors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentSong.artist,
                            style = AmpTextStyles.Footnote,
                            color = AmpColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                        contentDescription = if (playbackState.isPlaying) {
                            stringResource(R.string.ps_queue_now_playing)
                        } else {
                            stringResource(R.string.ps_queue_paused_cd)
                        },
                        tint = dynamicColors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        item(key = "queue_next_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(AmpSpacing.Sm))
            Text(
                text = stringResource(R.string.ps_queue_up_next),
                style = AmpTextStyles.Headline,
                color = AmpColors.TextSecondary,
                modifier = Modifier.padding(vertical = AmpSpacing.Xxs)
            )
        }

        if (upcomingKeyed.isEmpty()) {
            item(key = "queue_empty", contentType = "empty_state") {
                Text(
                    text = stringResource(R.string.ps_queue_empty),
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary,
                    modifier = Modifier.padding(vertical = AmpSpacing.Md)
                )
            }
        } else {
            itemsIndexed(
                items = upcomingKeyed,
                key = { _, (itemKey, _) -> itemKey },
                contentType = { _, _ -> "queue_item" }
            ) { offset, (itemKey, song) ->
                val actualIndex = currentIndex + 1 + offset
                val latestActualIndex by rememberUpdatedState(actualIndex)
                val canMoveUp = actualIndex > currentIndex + 1
                val canMoveDown = actualIndex < queue.lastIndex
                val isBeingDragged = draggedItemKey == itemKey

                val moveUpLabel = stringResource(R.string.ps_queue_move_up_cd, song.title)
                val moveDownLabel = stringResource(R.string.ps_queue_move_down_cd, song.title)
                val removeTrackLabel = stringResource(R.string.ps_queue_remove_track_cd, song.title)
                val playTrackLabel = stringResource(R.string.ps_queue_play_track_cd, song.title)
                val dragReorderLabel = stringResource(R.string.ps_queue_drag_reorder_cd, song.title)

                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { targetValue ->
                        if (targetValue == SwipeToDismissBoxValue.EndToStart) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnRemove(latestActualIndex)
                            true
                        } else {
                            false
                        }
                    }
                )

                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    enableDismissFromEndToStart = !isBeingDragged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isBeingDragged) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isBeingDragged) dragOffsetY else 0f
                            scaleX = if (isBeingDragged) 1.02f else 1f
                            scaleY = if (isBeingDragged) 1.02f else 1f
                            shadowElevation = if (isBeingDragged) 12f else 0f
                        },
                    backgroundContent = {
                        val isSwipingLeft = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(AmpRadii.MediumShape)
                                .background(if (isSwipingLeft) AmpColors.ErrorFill else Color.Transparent)
                                .padding(horizontal = AmpSpacing.Md),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            if (isSwipingLeft) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = AmpColors.TextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.ps_queue_remove),
                                        style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                                        color = AmpColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = AmpSpacing.TrackRowMinHeight)
                            .clip(AmpRadii.MediumShape)
                            .background(if (isBeingDragged) AmpColors.Surface2 else Color.Transparent)
                            .semantics {
                                val actions = mutableListOf<CustomAccessibilityAction>()
                                if (canMoveUp) {
                                    actions += CustomAccessibilityAction(moveUpLabel) {
                                        onReorder(actualIndex, actualIndex - 1)
                                        true
                                    }
                                }
                                if (canMoveDown) {
                                    actions += CustomAccessibilityAction(moveDownLabel) {
                                        onReorder(actualIndex, actualIndex + 1)
                                        true
                                    }
                                }
                                actions += CustomAccessibilityAction(removeTrackLabel) {
                                    onRemove(actualIndex)
                                    true
                                }
                                customActions = actions
                            }
                            .clickable(
                                role = Role.Button,
                                onClickLabel = playTrackLabel,
                                onClick = { onPlayIndex(actualIndex) }
                            )
                            .padding(vertical = AmpSpacing.Xxs)
                            .testTag("queue_item_$actualIndex"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(AmpSpacing.TouchTargetMin)
                                .pointerInput(itemKey) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggedItemKey = itemKey
                                            dragOffsetY = 0f
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDragEnd = {
                                            draggedItemKey = null
                                            dragOffsetY = 0f
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        },
                                        onDragCancel = {
                                            draggedItemKey = null
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val items = latestUpcomingKeyed
                                            val fromOffset = items.indexOfFirst { it.first == itemKey }
                                            if (fromOffset < 0) return@detectDragGestures
                                            val threshold = rowStepPx * 0.55f
                                            if (dragOffsetY > threshold && fromOffset < items.lastIndex) {
                                                val fromActual = latestCurrentIndex + 1 + fromOffset
                                                latestOnReorder(fromActual, fromActual + 1)
                                                dragOffsetY -= rowStepPx
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else if (dragOffsetY < -threshold && fromOffset > 0) {
                                                val fromActual = latestCurrentIndex + 1 + fromOffset
                                                latestOnReorder(fromActual, fromActual - 1)
                                                dragOffsetY += rowStepPx
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    )
                                }
                                .testTag("queue_item_${actualIndex}_drag"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = dragReorderLabel,
                                tint = if (isBeingDragged) dynamicColors.accent else AmpColors.TextTertiary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        ArtworkImage(
                            coverArtId = song.coverArtId,
                            coverArtUrl = coverArtUrlBuilder(song.coverArtId),
                            contentDescription = null,
                            cornerRadius = AmpRadii.Small,
                            modifier = Modifier.size(44.dp)
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = AmpSpacing.Xxs)
                        ) {
                            Text(
                                text = song.title,
                                style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                                color = AmpColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artist,
                                style = AmpTextStyles.Footnote,
                                color = AmpColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { onRemove(actualIndex) },
                            modifier = Modifier
                                .size(AmpSpacing.TouchTargetMin)
                                .testTag("queue_item_${actualIndex}_remove")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = removeTrackLabel,
                                tint = AmpColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
