package com.pvmarcon.amp.ui.share

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.DynamicAlbumPalette
import com.pvmarcon.amp.ui.theme.contrastRatio

const val MAX_LYRICS_SHARE_LINES = 4

enum class LyricsCardTheme {
    OLED_BLACK,
    ALBUM_DYNAMIC,
    DARK_SLATE
}

enum class LyricsShareFormat(
    val widthPx: Int,
    val heightPx: Int,
    val aspectRatio: Float
) {
    CARD(
        widthPx = 1080,
        heightPx = 1280,
        aspectRatio = 1080f / 1280f
    ),
    STORY(
        widthPx = 1080,
        heightPx = 1920,
        aspectRatio = 9f / 16f
    )
}

/**
 * Immutable payload rendered onto a minimalist Spotify-style lyrics share card.
 */
data class LyricsShareCardData(
    val songId: String,
    val title: String,
    val artist: String,
    val album: String,
    val coverArtId: String?,
    val coverArtUrl: String?,
    val selectedLines: List<String>
)

/**
 * Extracts all non-blank trimmed lyric lines from [SyncedLyrics] (both synced LRC and plain text).
 */
fun extractSelectableLines(lyrics: SyncedLyrics?): List<String> {
    if (lyrics == null || lyrics.lines.isEmpty()) return emptyList()
    return lyrics.lines.mapNotNull { line ->
        line.text.trim().takeIf { it.isNotEmpty() }
    }
}

/**
 * Toggles selection of a lyric line index while enforcing a hard cap of [maxLines] selected lines.
 */
fun toggleLineSelection(
    currentSelected: Set<Int>,
    index: Int,
    maxLines: Int = MAX_LYRICS_SHARE_LINES
): Set<Int> {
    if (index < 0 || maxLines <= 0) return currentSelected
    return when {
        index in currentSelected -> currentSelected - index
        currentSelected.size < maxLines -> currentSelected + index
        else -> currentSelected
    }
}

/**
 * Returns the selected lyric lines in their natural song order, capped at [maxLines].
 */
fun orderedSelectedLines(
    allLines: List<String>,
    selectedIndices: Set<Int>,
    maxLines: Int = MAX_LYRICS_SHARE_LINES
): List<String> {
    if (allLines.isEmpty() || selectedIndices.isEmpty() || maxLines <= 0) return emptyList()
    return selectedIndices
        .asSequence()
        .filter { it in allLines.indices }
        .sorted()
        .take(maxLines)
        .map { allLines[it] }
        .toList()
}

/**
 * Computes a responsive lyric font size in pixels within `[minSizePx, baseSizePx]` based on
 * total character count, line count, and longest line length so 1–4 lines fit cleanly without clipping.
 */
fun computeLyricFontSizePx(
    lines: List<String>,
    baseSizePx: Float = 56f,
    minSizePx: Float = 36f
): Float {
    val safeMin = minOf(minSizePx, baseSizePx)
    val safeMax = maxOf(minSizePx, baseSizePx)
    if (lines.isEmpty()) return safeMax

    val totalChars = lines.sumOf { it.trim().length }
    val maxLineChars = lines.maxOf { it.trim().length }
    val lineCountPenalty = (lines.size - 1).coerceAtLeast(0) * 18
    val longLinePenalty = (maxLineChars - 36).coerceAtLeast(0)
    val effectiveLoad = totalChars + lineCountPenalty + longLinePenalty

    val lowThreshold = 90f
    val highThreshold = 280f
    val t = ((effectiveLoad - lowThreshold) / (highThreshold - lowThreshold)).coerceIn(0f, 1f)
    return (safeMax - (safeMax - safeMin) * t).coerceIn(safeMin, safeMax)
}

/**
 * Derives a deep rich card background color for [LyricsCardTheme.ALBUM_DYNAMIC] from
 * [DynamicAlbumPalette] while strictly guaranteeing WCAG >= 4.5:1 contrast with white text.
 */
fun deriveLyricsDynamicCardColor(palette: DynamicAlbumPalette): Color {
    val blended = lerp(AmpColors.Surface1, palette.ambientTop, 0.85f)
    val tinted = palette.accent.copy(alpha = 0.14f).compositeOver(blended)
    if (contrastRatio(AmpColors.TextPrimary, tinted) >= 4.5) {
        return tinted
    }
    val darker = lerp(Color(0xFF0A0A0C), palette.ambientBottom, 0.75f)
    return if (contrastRatio(AmpColors.TextPrimary, darker) >= 4.5) {
        darker
    } else {
        Color(0xFF141418)
    }
}

/**
 * Produces a filesystem-safe base file name (without extension) for cached lyrics share PNGs.
 */
fun sanitizeLyricsFileName(
    songId: String,
    format: LyricsShareFormat,
    theme: LyricsCardTheme
): String {
    val sanitizedId = songId
        .trim()
        .replace(Regex("[^A-Za-z0-9_-]+"), "_")
        .replace(Regex("_+"), "_")
        .trim('_')
        .take(40)
        .ifEmpty { "track" }

    val formatSuffix = when (format) {
        LyricsShareFormat.CARD -> "card"
        LyricsShareFormat.STORY -> "story"
    }
    val themeSuffix = when (theme) {
        LyricsCardTheme.OLED_BLACK -> "black"
        LyricsCardTheme.ALBUM_DYNAMIC -> "album"
        LyricsCardTheme.DARK_SLATE -> "dark"
    }
    return "amp_lyrics_${sanitizedId}_${formatSuffix}_$themeSuffix"
}
