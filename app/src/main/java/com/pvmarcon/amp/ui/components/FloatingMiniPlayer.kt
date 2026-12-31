package com.pvmarcon.amp.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import kotlin.math.abs

/**
 * Persistent floating mini-player anchored above the bottom bar.
 * Reads playback progress in the draw phase (`drawBehind`) to avoid per-frame recomposition.
 */
@Composable
fun FloatingMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    progressProvider: () -> Float,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    coverArtUrl: String? = null,
    onPrevious: (() -> Unit)? = null,
    reduceTransparency: Boolean = false
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val haptic = LocalHapticFeedback.current
    val useGlass = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !reduceTransparency
    val baseSurfaceColor = if (useGlass) AmpColors.GlassRegular else AmpColors.Surface1
    val artworkRadius = remember { AmpRadii.concentricInner(AmpRadii.Medium, 6.dp) }

    val swipeModifier = Modifier.pointerInput(onExpand, onNext, onPrevious, haptic) {
        var totalDragX = 0f
        var totalDragY = 0f
        detectDragGestures(
            onDragStart = {
                totalDragX = 0f
                totalDragY = 0f
            },
            onDragEnd = {
                val verticalThresholdPx = 36.dp.toPx()
                val horizontalThresholdPx = 72.dp.toPx()
                if (abs(totalDragY) > abs(totalDragX)) {
                    if (totalDragY <= -verticalThresholdPx) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onExpand()
                    }
                } else {
                    if (totalDragX <= -horizontalThresholdPx) {
                        onNext()
                    } else if (totalDragX >= horizontalThresholdPx && onPrevious != null) {
                        onPrevious()
                    }
                }
                totalDragX = 0f
                totalDragY = 0f
            },
            onDragCancel = {
                totalDragX = 0f
                totalDragY = 0f
            },
            onDrag = { _, dragAmount ->
                totalDragX += dragAmount.x
                totalDragY += dragAmount.y
            }
        )
    }

    val openFullscreenLabel = stringResource(R.string.mini_player_open_fullscreen)
    val coverArtCd = stringResource(R.string.artwork_cover_cd, song.album)
    val playingCd = stringResource(R.string.mini_player_playing_cd, song.title, song.artist)
    val playPauseCd = stringResource(
        if (isPlaying) R.string.action_pause else R.string.action_play_track
    )
    val nextTrackCd = stringResource(R.string.mini_player_next_cd)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Sm)
            .height(AmpSpacing.MiniPlayerHeight)
            .shadow(elevation = 10.dp, shape = AmpRadii.MediumShape, clip = false)
            .clip(AmpRadii.MediumShape)
            .background(baseSurfaceColor)
            .background(dynamicColors.miniPlayerTint)
            .border(
                width = 1.dp,
                color = AmpColors.GlassBorder,
                shape = AmpRadii.MediumShape
            )
            .drawBehind {
                val barHeight = 2.dp.toPx()
                val y = size.height - barHeight
                drawRect(
                    color = AmpColors.Hairline,
                    topLeft = Offset(0f, y),
                    size = Size(size.width, barHeight)
                )
                val clamped = progressProvider().coerceIn(0f, 1f)
                if (clamped > 0f) {
                    drawRect(
                        color = dynamicColors.scrubberActive,
                        topLeft = Offset(0f, y),
                        size = Size(size.width * clamped, barHeight)
                    )
                }
            }
            .then(swipeModifier)
            .clickable(
                role = Role.Button,
                onClickLabel = openFullscreenLabel,
                onClick = onExpand
            )
            .testTag("mini_player_container")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(AmpSpacing.MiniPlayerHeight)
                .padding(start = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            ArtworkImage(
                coverArtId = song.coverArtId,
                coverArtUrl = coverArtUrl,
                contentDescription = coverArtCd,
                cornerRadius = artworkRadius,
                modifier = Modifier.size(44.dp)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {
                        contentDescription = playingCd
                    },
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = song.title,
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = AmpColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee()
                )
                Text(
                    text = song.artist,
                    style = AmpTextStyles.Footnote,
                    color = AmpColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier
                        .size(AmpSpacing.TouchTargetMin)
                        .testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = playPauseCd,
                        tint = AmpColors.TextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(AmpSpacing.TouchTargetMin)
                        .testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = nextTrackCd,
                        tint = AmpColors.TextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}
