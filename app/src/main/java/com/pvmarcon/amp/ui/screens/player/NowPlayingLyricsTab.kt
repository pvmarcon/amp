package com.pvmarcon.amp.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.domain.model.PlaybackState
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.parser.LrcParser
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.LocalReducedMotion

@Composable
internal fun LyricsModeContent(
    song: Song,
    playbackState: PlaybackState,
    lyricsState: LyricsUiState,
    coverArtUrl: String?,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCollapse: () -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val reducedMotion = LocalReducedMotion.current
    val listState = rememberLazyListState()
    val lyrics = lyricsState.lyrics
    val sourceLabel = lyrics?.source?.trim().takeUnless { it.isNullOrEmpty() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AmpSpacing.Md)
            .testTag("now_playing_lyrics_fullscreen")
    ) {
        // Fullscreen top bar with track metadata, optional source badge, play/pause, and collapse button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = AmpSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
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
            IconButton(
                onClick = onPlayPause,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_lyrics_play_pause")
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) "Pausar" else "Tocar",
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
                        contentDescription = "Recolher letras",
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
                        text = "Letra indisponível para esta faixa",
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

                LaunchedEffect(activeLineIndex) {
                    if (lyrics.isSynced && activeLineIndex >= 0) {
                        val targetIndex = (activeLineIndex - 2).coerceAtLeast(0)
                        if (reducedMotion) {
                            listState.scrollToItem(targetIndex)
                        } else {
                            listState.animateScrollToItem(targetIndex)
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
                        val isActive = lyrics.isSynced && index == activeLineIndex
                        val lineAlpha = when {
                            !lyrics.isSynced -> 0.85f
                            isActive -> 1.0f
                            index < activeLineIndex -> 0.36f
                            else -> 0.44f
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AmpRadii.SmallShape)
                                .then(
                                    if (lyrics.isSynced) {
                                        Modifier.clickable(
                                            role = Role.Button,
                                            onClickLabel = "Ir para este verso",
                                            onClick = { onSeekTo(line.timeMs) }
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = AmpSpacing.Xs, vertical = AmpSpacing.Xs)
                                .testTag("now_playing_lyric_line_$index"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                        ) {
                            if (isActive) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(24.dp)
                                        .clip(AmpRadii.PillShape)
                                        .background(dynamicColors.accent)
                                )
                            }
                            Text(
                                text = line.text,
                                style = if (isActive) {
                                    AmpTextStyles.Title2
                                } else {
                                    AmpTextStyles.Title3
                                },
                                color = AmpColors.TextPrimary,
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer {
                                        alpha = lineAlpha
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}
