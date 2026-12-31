package com.pvmarcon.amp.ui.screens.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.LyricsLine
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.ui.share.extractSelectableLines
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpMotion
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.DynamicAlbumPalette
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.LocalReducedMotion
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
    onShareLyrics: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val reducedMotion = LocalReducedMotion.current
    val cardSurface = remember(dynamicColors.ambientTop, dynamicColors.accent) {
        deriveLyricsCardSurface(dynamicColors)
    }
    val hasShareableLyrics = remember(lyrics) {
        extractSelectableLines(lyrics).isNotEmpty()
    }

    val expandLyricsLabel = stringResource(R.string.ps_lyrics_expand_cd)
    val shareLyricsLabel = stringResource(R.string.lshare_entry_cd)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AmpRadii.LargeShape)
            .background(cardSurface)
            .border(width = 1.dp, color = AmpColors.Hairline, shape = AmpRadii.LargeShape)
            .clickable(
                role = Role.Button,
                onClickLabel = expandLyricsLabel,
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
        // Header row: Lyrics + optional source badge + Share lyrics + expand button (>= 48.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            Text(
                text = stringResource(R.string.ps_lyrics_title),
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary,
                maxLines = 1
            )

            val sourceLabel = lyrics?.source?.trim().takeUnless { it.isNullOrEmpty() }
            if (sourceLabel != null) {
                LyricsSourceBadge(source = sourceLabel)
            }

            Spacer(modifier = Modifier.weight(1f))

            if (hasShareableLyrics) {
                IconButton(
                    onClick = onShareLyrics,
                    modifier = Modifier
                        .size(AmpSpacing.TouchTargetMin)
                        .testTag("lyrics_share_button")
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
                            imageVector = Icons.Rounded.Share,
                            contentDescription = shareLyricsLabel,
                            tint = AmpColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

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
                        contentDescription = expandLyricsLabel,
                        tint = AmpColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Xs))

        // Body: loading, live synced/plain snippet, or unavailable state
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = AmpSpacing.Sm)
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
                            text = stringResource(R.string.ps_lyrics_loading),
                            style = AmpTextStyles.Subhead,
                            color = AmpColors.TextSecondary
                        )
                    }
                }

                lyrics == null || lyrics.lines.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.ps_lyrics_card_unavailable),
                        style = AmpTextStyles.Subhead,
                        color = AmpColors.TextSecondary,
                        modifier = Modifier.padding(vertical = AmpSpacing.Sm)
                    )
                }

                lyrics.isSynced -> {
                    AnimatedContent(
                        targetState = activeLyricIndex,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(AmpMotion.ReducedMotionDurationMs)) togetherWith
                                    fadeOut(tween(AmpMotion.ReducedMotionDurationMs))
                            } else if (targetState >= initialState) {
                                (slideInVertically(tween(380, easing = AmpMotion.AmpEasing)) { it / 5 } +
                                    fadeIn(tween(360, easing = AmpMotion.AmpEasing))) togetherWith
                                    (slideOutVertically(tween(280, easing = AmpMotion.AmpEasing)) { -it / 5 } +
                                        fadeOut(tween(240)))
                            } else {
                                (slideInVertically(tween(380, easing = AmpMotion.AmpEasing)) { -it / 5 } +
                                    fadeIn(tween(360, easing = AmpMotion.AmpEasing))) togetherWith
                                    (slideOutVertically(tween(280, easing = AmpMotion.AmpEasing)) { it / 5 } +
                                        fadeOut(tween(240)))
                            }
                        },
                        label = "lyrics_card_synced_window"
                    ) { targetActiveIndex ->
                        val windowLines = remember(lyrics, targetActiveIndex) {
                            buildLyricsPreviewWindow(
                                lines = lyrics.lines,
                                isSynced = true,
                                activeLyricIndex = targetActiveIndex,
                                maxLines = MAX_PREVIEW_LINES
                            )
                        }
                        LyricsPreviewLines(
                            previewLines = windowLines,
                            isSynced = true,
                            activeLyricIndex = targetActiveIndex,
                            accentColor = dynamicColors.accent
                        )
                    }
                }

                else -> {
                    val plainLines = remember(lyrics) {
                        buildLyricsPreviewWindow(
                            lines = lyrics.lines,
                            isSynced = false,
                            activeLyricIndex = -1,
                            maxLines = MAX_PREVIEW_LINES
                        )
                    }
                    LyricsPreviewLines(
                        previewLines = plainLines,
                        isSynced = false,
                        activeLyricIndex = -1,
                        accentColor = dynamicColors.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricsPreviewLines(
    previewLines: List<Pair<Int, LyricsLine>>,
    isSynced: Boolean,
    activeLyricIndex: Int,
    accentColor: Color
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        previewLines.forEach { (index, line) ->
            val isActive = isSynced && index == activeLyricIndex
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
            ) {
                if (isSynced) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(20.dp)
                            .graphicsLayer {
                                alpha = if (isActive) 1f else 0f
                            }
                            .clip(AmpRadii.PillShape)
                            .background(accentColor)
                    )
                }
                Text(
                    text = line.text,
                    style = AmpTextStyles.Title3,
                    color = when {
                        isActive -> AmpColors.TextPrimary
                        !isSynced -> AmpColors.TextPrimary.copy(alpha = 0.85f)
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
