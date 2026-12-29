package com.pvmarcon.amp.ui.share

import kotlin.math.roundToInt

/**
 * Supported export formats for native song share cards.
 */
enum class ShareCardFormat(
    val widthPx: Int,
    val heightPx: Int,
    val label: String,
    val aspectRatio: Float
) {
    STORIES_9_16(
        widthPx = 1080,
        heightPx = 1920,
        label = "Stories (9:16)",
        aspectRatio = 9f / 16f
    ),
    SQUARE_1_1(
        widthPx = 1080,
        heightPx = 1080,
        label = "Quadrado (1:1)",
        aspectRatio = 1f
    )
}

/**
 * Immutable payload describing the track rendered onto a share card.
 */
data class ShareCardData(
    val songId: String,
    val title: String,
    val artist: String,
    val album: String,
    val qualityBadge: String,
    val coverArtId: String?,
    val coverArtUrl: String?
)

/**
 * Builds the localized PT-BR caption attached to generic shares, optionally appending a playable link.
 */
fun buildShareCaption(data: ShareCardData, shareUrl: String? = null): String {
    val cleanTitle = data.title.trim().ifEmpty { "Música" }
    val cleanArtist = data.artist.trim()
    val baseCaption = if (cleanArtist.isNotEmpty()) {
        "Ouvindo \"$cleanTitle\" — $cleanArtist no amp"
    } else {
        "Ouvindo \"$cleanTitle\" no amp"
    }
    val cleanUrl = shareUrl?.trim().orEmpty()
    return if (cleanUrl.isNotEmpty()) {
        "$baseCaption\n$cleanUrl"
    } else {
        baseCaption
    }
}

/**
 * Produces a filesystem-safe base file name (without extension) for cached share card PNGs.
 */
fun sanitizeFileName(songId: String, format: ShareCardFormat): String {
    val sanitizedId = songId
        .trim()
        .replace(Regex("[^A-Za-z0-9_-]+"), "_")
        .replace(Regex("_+"), "_")
        .trim('_')
        .take(48)
        .ifEmpty { "track" }

    val formatSuffix = when (format) {
        ShareCardFormat.STORIES_9_16 -> "stories"
        ShareCardFormat.SQUARE_1_1 -> "square"
    }

    return "amp_share_${sanitizedId}_$formatSuffix"
}

/**
 * Converts normalized RGB color channels `[0f..1f]` into an uppercase `#RRGGBB` hex string
 * for Instagram Stories background gradient extras.
 */
fun colorChannelsToHex(red: Float, green: Float, blue: Float): String {
    val r = (red.coerceIn(0f, 1f) * 255f).roundToInt()
    val g = (green.coerceIn(0f, 1f) * 255f).roundToInt()
    val b = (blue.coerceIn(0f, 1f) * 255f).roundToInt()
    return "#%02X%02X%02X".format(r, g, b)
}
