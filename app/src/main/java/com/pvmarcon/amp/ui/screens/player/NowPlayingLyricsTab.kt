package com.pvmarcon.amp.ui.screens.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.LyricsLine
import com.pvmarcon.amp.domain.model.PlaybackState
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.parser.LrcParser
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.share.extractSelectableLines
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpMotion
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.LocalReducedMotion
import kotlin.math.abs

private const val LYRIC_LINE_ANIMATION_MS = 380
private const val LYRIC_SCROLL_ANIMATION_MS = 480
private const val LYRIC_VIEWPORT_TARGET_FRACTION = 0.30f

@Composable
internal fun LyricsModeContent(
    song: Song,
    playbackState: PlaybackState,
    lyricsState: LyricsUiState,
    coverArtUrl: String?,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCollapse: () -> Unit,
    onShareLyrics: () -> Unit = {}
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val reducedMotion = LocalReducedMotion.current
    val listState = rememberLazyListState()
    val lyrics = lyricsState.lyrics
    val sourceLabel = lyrics?.source?.trim().takeUnless { it.isNullOrEmpty() }
    val hasShareableLyrics = remember(lyrics) {
        extractSelectableLines(lyrics).isNotEmpty()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AmpSpacing.Md)
            .testTag("now_playing_lyrics_fullscreen")
    ) {
        // Fullscreen top bar with track metadata, optional source badge, share lyrics, play/pause, and collapse button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = AmpSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            ArtworkImage(
                coverArtId = song.coverArtId,
                coverArtUrl = coverArtUrl,
                contentDescription = null,
                cornerRadius = AmpRadii.Small,
                modifier = Modifier.size(44.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = song.title,
                    style = AmpTextStyles.Headline,
                    color = AmpColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
                ) {
                    Text(
                        text = song.artist,
                        style = AmpTextStyles.Footnote,
                        color = AmpColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (sourceLabel != null) {
                        LyricsSourceBadge(source = sourceLabel)
                    }
                }
            }
            if (hasShareableLyrics) {
                IconButton(
                    onClick = onShareLyrics,
                    modifier = Modifier
                        .size(AmpSpacing.TouchTargetMin)
                        .testTag("lyrics_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.lshare_entry_cd),
                        tint = AmpColors.TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            IconButton(
                onClick = onPlayPause,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_lyrics_play_pause")
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) {
                        stringResource(R.string.ps_now_playing_pause_cd)
                    } else {
                        stringResource(R.string.ps_now_playing_play_cd)
                    },
                    tint = AmpColors.TextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_lyrics_collapse")
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AmpColors.Canvas.copy(alpha = 0.36f))
                        .border(width = 1.dp, color = AmpColors.Hairline, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloseFullscreen,
                        contentDescription = stringResource(R.string.ps_lyrics_collapse_cd),
                        tint = AmpColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

        when {
            lyricsState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = dynamicColors.accent)
                }
            }

            lyrics == null || lyrics.lines.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(AmpSpacing.Xl),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = AmpColors.TextTertiary,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(AmpSpacing.Sm))
                    Text(
                        text = stringResource(R.string.ps_lyrics_unavailable),
                        style = AmpTextStyles.Body,
                        color = AmpColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            else -> {
                val activeLineIndex = remember(lyrics, playbackState.positionMs) {
                    LrcParser.findActiveLineIndex(lyrics, playbackState.positionMs)
                }

                LaunchedEffect(song.id, lyrics.isSynced, activeLineIndex) {
                    if (lyrics.isSynced && activeLineIndex >= 0) {
                        val layoutInfo = listState.layoutInfo
                        val viewportHeight = layoutInfo.viewportSize.height
                        val targetOffsetPx = (viewportHeight * LYRIC_VIEWPORT_TARGET_FRACTION).toInt()

                        if (reducedMotion) {
                            if (viewportHeight > 0) {
                                listState.scrollToItem(
                                    index = activeLineIndex,
                                    scrollOffset = -targetOffsetPx
                                )
                            } else {
                                listState.scrollToItem((activeLineIndex - 2).coerceAtLeast(0))
                            }
                        } else {
                            val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull {
                                it.index == activeLineIndex
                            }
                            if (visibleItem != null && viewportHeight > 0) {
                                val itemTopInViewport =
                                    visibleItem.offset - layoutInfo.viewportStartOffset
                                val scrollDelta = itemTopInViewport - targetOffsetPx.toFloat()
                                if (abs(scrollDelta) >= 1f) {
                                    listState.animateScrollBy(
                                        value = scrollDelta,
                                        animationSpec = tween(
                                            durationMillis = LYRIC_SCROLL_ANIMATION_MS,
                                            easing = AmpMotion.AmpEasing
                                        )
                                    )
                                }
                            } else if (viewportHeight > 0) {
                                listState.animateScrollToItem(
                                    index = activeLineIndex,
                                    scrollOffset = -targetOffsetPx
                                )
                            } else {
                                listState.animateScrollToItem((activeLineIndex - 2).coerceAtLeast(0))
                            }
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("now_playing_lyrics_list"),
                    contentPadding = PaddingValues(vertical = AmpSpacing.Xl),
                    verticalArrangement = Arrangement.spacedBy(AmpSpacing.Md)
                ) {
                    itemsIndexed(
                        items = lyrics.lines,
                        key = { index, line -> "${index}_${line.timeMs}" },
                        contentType = { _, _ -> "lyric_line" }
                    ) { index, line ->
                        LyricLineRow(
                            index = index,
                            line = line,
                            isSynced = lyrics.isSynced,
                            activeLineIndex = activeLineIndex,
                            accentColor = dynamicColors.accent,
                            reducedMotion = reducedMotion,
                            onSeekTo = onSeekTo
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricLineRow(
    index: Int,
    line: LyricsLine,
    isSynced: Boolean,
    activeLineIndex: Int,
    accentColor: Color,
    reducedMotion: Boolean,
    onSeekTo: (Long) -> Unit
) {
    val isActive = isSynced && index == activeLineIndex
    val targetAlpha = when {
        !isSynced -> 0.85f
        isActive -> 1.0f
        index < activeLineIndex -> 0.34f
        index == activeLineIndex + 1 -> 0.58f
        else -> 0.40f
    }
    val animSpec = remember(reducedMotion) {
        if (reducedMotion) {
            tween<Float>(durationMillis = AmpMotion.ReducedMotionDurationMs)
        } else {
            tween<Float>(
                durationMillis = LYRIC_LINE_ANIMATION_MS,
                easing = AmpMotion.AmpEasing
            )
        }
    }

    val lineAlphaState = animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = animSpec,
        label = "lyric_line_alpha"
    )
    val lineScaleState = animateFloatAsState(
        targetValue = if (isActive && !reducedMotion) 1.04f else 1.0f,
        animationSpec = animSpec,
        label = "lyric_line_scale"
    )
    val indicatorAlphaState = animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = animSpec,
        label = "lyric_indicator_alpha"
    )
    val indicatorScaleYState = animateFloatAsState(
        targetValue = if (isActive || reducedMotion) 1f else 0.4f,
        animationSpec = animSpec,
        label = "lyric_indicator_scale_y"
    )

    val seekLineLabel = stringResource(R.string.ps_lyrics_seek_line_cd)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AmpRadii.SmallShape)
            .then(
                if (isSynced) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = seekLineLabel,
                        onClick = { onSeekTo(line.timeMs) }
                    )
                } else {
                    Modifier
                }
            )
            .padding(
                start = AmpSpacing.Xs,
                end = AmpSpacing.Md,
                top = AmpSpacing.Xs,
                bottom = AmpSpacing.Xs
            )
            .testTag("now_playing_lyric_line_$index"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        if (isSynced) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(24.dp)
                    .graphicsLayer {
                        alpha = indicatorAlphaState.value
                        scaleY = indicatorScaleYState.value
                    }
                    .clip(AmpRadii.PillShape)
                    .background(accentColor)
            )
        }
        Text(
            text = line.text,
            style = AmpTextStyles.Title2,
            color = AmpColors.TextPrimary,
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    alpha = lineAlphaState.value
                    val scale = lineScaleState.value
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
        )
    }
}
