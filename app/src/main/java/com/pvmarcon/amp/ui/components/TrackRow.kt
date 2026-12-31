package com.pvmarcon.amp.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.AudioQualityInfo
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular
import java.util.Locale

/**
 * Formats seconds into `m:ss` or `h:mm:ss` for tabular display.
 */
fun formatDurationSeconds(totalSeconds: Int): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val hours = safeSeconds / 3600
    val minutes = (safeSeconds % 3600) / 60
    val seconds = safeSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

/**
 * Formats milliseconds into `m:ss` or `h:mm:ss` for tabular display.
 */
fun formatDurationMs(durationMs: Long): String =
    formatDurationSeconds((durationMs.coerceAtLeast(0L) / 1000L).toInt())

/**
 * Compact pill badge displaying audio format/quality (e.g., FLAC, OPUS, MP3 · 320 kbps).
 */
@Composable
fun AudioQualityBadge(
    quality: AudioQualityInfo,
    modifier: Modifier = Modifier,
    compact: Boolean = true
) {
    val label = if (compact) quality.format.uppercase(Locale.US) else quality.badgeLabel
    Box(
        modifier = modifier
            .clip(AmpRadii.PillShape)
            .background(AmpColors.Surface2)
            .border(width = 1.dp, color = AmpColors.Hairline, shape = AmpRadii.PillShape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AmpTextStyles.Caption2.tabular(),
            color = AmpColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Reusable track row for Album detail, Playlists, Songs library, Search, and Queue.
 * Meets >= 56dp row height, >= 48dp icon targets, tabular numerals, and redundant playing indicator.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackRow(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrentTrack: Boolean = false,
    isPlaying: Boolean = false,
    showArtwork: Boolean = false,
    showTrackNumber: Boolean = true,
    showSubtitle: Boolean = true,
    showQualityBadge: Boolean = false,
    coverArtUrl: String? = null,
    accentColor: Color = LocalDynamicAlbumColors.current.accent,
    onToggleStar: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    onSwipePlayNext: (() -> Unit)? = null,
    onSwipeAddToQueue: (() -> Unit)? = null,
    testTagPrefix: String = "track_row",
    onLongClick: (() -> Unit)? = onMoreClick
) {
    if (onSwipePlayNext == null && onSwipeAddToQueue == null) {
        TrackRowContent(
            song = song,
            onClick = onClick,
            modifier = modifier,
            isCurrentTrack = isCurrentTrack,
            isPlaying = isPlaying,
            showArtwork = showArtwork,
            showTrackNumber = showTrackNumber,
            showSubtitle = showSubtitle,
            showQualityBadge = showQualityBadge,
            coverArtUrl = coverArtUrl,
            accentColor = accentColor,
            onToggleStar = onToggleStar,
            onMoreClick = onMoreClick,
            onLongClick = onLongClick,
            testTagPrefix = testTagPrefix
        )
        return
    }

    val haptic = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (onSwipePlayNext != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSwipePlayNext()
                    }
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (onSwipeAddToQueue != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSwipeAddToQueue()
                    }
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = onSwipePlayNext != null,
        enableDismissFromEndToStart = onSwipeAddToQueue != null,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val isStartToEnd = direction == SwipeToDismissBoxValue.StartToEnd
            val isEndToStart = direction == SwipeToDismissBoxValue.EndToStart
            val bgColor = when {
                isStartToEnd -> accentColor.copy(alpha = 0.22f)
                isEndToStart -> AmpColors.Surface2
                else -> Color.Transparent
            }
            val alignment = if (isStartToEnd) Alignment.CenterStart else Alignment.CenterEnd

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = AmpSpacing.Lg),
                contentAlignment = alignment
            ) {
                if (isStartToEnd) {
                    val playNextLabel = stringResource(R.string.action_play_next)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            contentDescription = playNextLabel,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = playNextLabel,
                            style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                            color = AmpColors.TextPrimary
                        )
                    }
                } else if (isEndToStart) {
                    val addToQueueLabel = stringResource(R.string.action_add_to_queue)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
                    ) {
                        Text(
                            text = addToQueueLabel,
                            style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                            color = AmpColors.TextPrimary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = addToQueueLabel,
                            tint = AmpColors.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        },
        content = {
            Box(modifier = Modifier.background(AmpColors.Canvas)) {
                TrackRowContent(
                    song = song,
                    onClick = onClick,
                    modifier = Modifier,
                    isCurrentTrack = isCurrentTrack,
                    isPlaying = isPlaying,
                    showArtwork = showArtwork,
                    showTrackNumber = showTrackNumber,
                    showSubtitle = showSubtitle,
                    showQualityBadge = showQualityBadge,
                    coverArtUrl = coverArtUrl,
                    accentColor = accentColor,
                    onToggleStar = onToggleStar,
                    onMoreClick = onMoreClick,
                    onLongClick = onLongClick,
                    testTagPrefix = testTagPrefix
                )
            }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackRowContent(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    showArtwork: Boolean,
    showTrackNumber: Boolean,
    showSubtitle: Boolean,
    showQualityBadge: Boolean,
    coverArtUrl: String?,
    accentColor: Color,
    onToggleStar: (() -> Unit)?,
    onMoreClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    testTagPrefix: String
) {
    val titleColor = if (isCurrentTrack) accentColor else AmpColors.TextPrimary
    val haptic = LocalHapticFeedback.current
    val effectiveLongClick = onLongClick
    val playSongLabel = stringResource(R.string.track_row_play_cd, song.title)
    val moreActionsLabel = stringResource(R.string.action_more_for_item_cd, song.title)
    val trackStatusCd = stringResource(
        if (isPlaying) R.string.track_status_playing_cd else R.string.track_status_paused_cd
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TrackRowMinHeight)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = playSongLabel,
                onLongClickLabel = effectiveLongClick?.let { moreActionsLabel },
                onClick = onClick,
                onLongClick = effectiveLongClick?.let { cb ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        cb()
                    }
                }
            )
            .padding(
                start = AmpSpacing.Md,
                end = if (onToggleStar != null || onMoreClick != null) AmpSpacing.Xs else AmpSpacing.Md,
                top = AmpSpacing.Xs,
                bottom = AmpSpacing.Xs
            )
            .testTag("${testTagPrefix}_${song.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        if (showArtwork) {
            Box(
                modifier = Modifier.size(44.dp),
                contentAlignment = Alignment.Center
            ) {
                ArtworkImage(
                    coverArtId = song.coverArtId,
                    coverArtUrl = coverArtUrl,
                    contentDescription = null,
                    cornerRadius = AmpRadii.Small,
                    modifier = Modifier.size(44.dp)
                )
                if (isCurrentTrack) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(AmpRadii.SmallShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                            contentDescription = trackStatusCd,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        } else if (showTrackNumber) {
            Box(
                modifier = Modifier.width(28.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isCurrentTrack) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                        contentDescription = trackStatusCd,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = song.trackNumber?.toString() ?: "–",
                        style = AmpTextStyles.Subhead.tabular(),
                        color = AmpColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = song.title,
                style = AmpTextStyles.Body.copy(
                    fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (showSubtitle || showQualityBadge || song.downloadStatus == DownloadStatus.DOWNLOADED) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (song.downloadStatus == DownloadStatus.DOWNLOADED) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = stringResource(R.string.track_available_offline_cd),
                            tint = AmpColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (showSubtitle) {
                        val subtitleText = if (showArtwork && song.album.isNotBlank()) {
                            "${song.artist} · ${song.album}"
                        } else {
                            song.artist
                        }
                        Text(
                            text = subtitleText,
                            style = AmpTextStyles.Footnote,
                            color = AmpColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (showQualityBadge) {
                        AudioQualityBadge(quality = song.quality, compact = true)
                    }
                }
            }
        }

        Text(
            text = formatDurationSeconds(song.durationSeconds),
            style = AmpTextStyles.Footnote.tabular(),
            color = AmpColors.TextSecondary,
            maxLines = 1
        )

        if (onToggleStar != null) {
            IconButton(
                onClick = onToggleStar,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("${testTagPrefix}_${song.id}_star")
            ) {
                Icon(
                    imageVector = if (song.isStarred) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(
                        if (song.isStarred) {
                            R.string.action_remove_favorite_cd
                        } else {
                            R.string.action_add_favorite_cd
                        }
                    ),
                    tint = if (song.isStarred) accentColor else AmpColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("${testTagPrefix}_${song.id}_more")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = moreActionsLabel,
                    tint = AmpColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
