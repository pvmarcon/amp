package com.pvmarcon.amp.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.domain.model.LyricsLine
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.DynamicAlbumPalette
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.contrastRatio

private const val MAX_PREVIEW_LINES = 5

/**
 * Spotify-style inline expandable lyrics card rendered below the transport controls
 * inside [PlayerModeContent]. Tapping the card or its corner expand button opens
 * fullscreen lyrics.
 */
@Composable
internal fun NowPlayingLyricsCard(
    lyrics: SyncedLyrics?,
    isLoadingLyrics: Boolean,
    activeLyricIndex: Int,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val cardSurface = remember(dynamicColors.ambientTop, dynamicColors.accent) {
        deriveLyricsCardSurface(dynamicColors)
    }

    val previewLines = remember(lyrics, activeLyricIndex) {
        if (lyrics == null || lyrics.lines.isEmpty()) {
            emptyList()
        } else {
            buildLyricsPreviewWindow(
                lines = lyrics.lines,
                isSynced = lyrics.isSynced,
                activeLyricIndex = activeLyricIndex,
                maxLines = MAX_PREVIEW_LINES
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AmpRadii.LargeShape)
            .background(cardSurface)
            .border(width = 1.dp, color = AmpColors.Hairline, shape = AmpRadii.LargeShape)
            .clickable(
                role = Role.Button,
                onClickLabel = "Expandir letras",
                onClick = onExpand
            )
            .padding(
                start = AmpSpacing.Lg,
                end = AmpSpacing.Sm,
                top = AmpSpacing.Sm,
                bottom = AmpSpacing.Lg
            )
            .testTag("now_playing_lyrics_card")
    ) {
        // Header row: "Letras" + optional source badge + explicit expand button (>= 48.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            Text(
                text = "Letras",
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary,
                maxLines = 1
            )

            val sourceLabel = lyrics?.source?.trim().takeUnless { it.isNullOrEmpty() }
            if (sourceLabel != null) {
                LyricsSourceBadge(source = sourceLabel)
            }

            Spacer(modifier = Modifier.weight(1f))

            IconButton(
                onClick = onExpand,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_lyrics_expand")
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
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Expandir letras",
                        tint = AmpColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Xs))

        // Body: loading, live synced/plain snippet, or unavailable state
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = AmpSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            when {
                isLoadingLyrics -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm),
                        modifier = Modifier.padding(vertical = AmpSpacing.Md)
                    ) {
                        CircularProgressIndicator(
                            color = dynamicColors.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Buscando letras...",
                            style = AmpTextStyles.Subhead,
                            color = AmpColors.TextSecondary
                        )
                    }
                }

                lyrics == null || previewLines.isEmpty() -> {
                    Text(
                        text = "Letras indisponíveis para esta faixa",
                        style = AmpTextStyles.Subhead,
                        color = AmpColors.TextSecondary,
                        modifier = Modifier.padding(vertical = AmpSpacing.Sm)
                    )
                }

                else -> {
                    previewLines.forEach { (index, line) ->
                        val isActive = lyrics.isSynced && index == activeLyricIndex
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
                        ) {
                            if (isActive) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(20.dp)
                                        .clip(AmpRadii.PillShape)
                                        .background(dynamicColors.accent)
                                )
                            }
                            Text(
                                text = line.text,
                                style = AmpTextStyles.Title3,
                                color = when {
                                    isActive -> AmpColors.TextPrimary
                                    !lyrics.isSynced -> AmpColors.TextPrimary.copy(alpha = 0.85f)
                                    else -> AmpColors.TextSecondary
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LyricsSourceBadge(
    source: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(AmpRadii.PillShape)
            .background(AmpColors.Canvas.copy(alpha = 0.28f))
            .border(width = 1.dp, color = AmpColors.Hairline, shape = AmpRadii.PillShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = source,
            style = AmpTextStyles.Caption2,
            color = AmpColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Derives a rich dark-tinted card surface from [DynamicAlbumPalette] while strictly guaranteeing
 * WCAG >= 4.5:1 contrast for white foreground typography.
 */
internal fun deriveLyricsCardSurface(palette: DynamicAlbumPalette): Color {
    val base = lerp(AmpColors.Surface1, palette.ambientTop, 0.78f)
    val tinted = palette.accent.copy(alpha = 0.12f).compositeOver(base)
    return if (contrastRatio(AmpColors.TextPrimary, tinted) >= 4.5) {
        tinted
    } else {
        AmpColors.Surface1
    }
}

/**
 * Selects a compact live window of lyrics centered around [activeLyricIndex]
 * (1 preceding line + active line + up to 3 upcoming lines when synced).
 */
internal fun buildLyricsPreviewWindow(
    lines: List<LyricsLine>,
    isSynced: Boolean,
    activeLyricIndex: Int,
    maxLines: Int = MAX_PREVIEW_LINES
): List<Pair<Int, LyricsLine>> {
    if (lines.isEmpty() || maxLines <= 0) return emptyList()
    val startIndex = if (isSynced && activeLyricIndex >= 0) {
        val maxStart = (lines.size - maxLines).coerceAtLeast(0)
        (activeLyricIndex - 1).coerceIn(0, maxStart)
    } else {
        0
    }
    val endExclusive = (startIndex + maxLines).coerceAtMost(lines.size)
    return (startIndex until endExclusive).map { index -> index to lines[index] }
}
