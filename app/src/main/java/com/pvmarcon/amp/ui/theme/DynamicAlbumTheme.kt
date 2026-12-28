package com.pvmarcon.amp.ui.theme

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Dynamic artwork-derived color palette clamped for WCAG >= 4.5:1 readability on dark surfaces.
 */
data class DynamicAlbumPalette(
    val accent: Color,
    val onAccent: Color,
    val ambientTop: Color,
    val ambientBottom: Color,
    val miniPlayerTint: Color,
    val scrubberActive: Color
) {
    companion object {
        val Default: DynamicAlbumPalette = clampForDarkSurface(AmpColors.DefaultAccentLight)
    }
}

val LocalDynamicAlbumColors = compositionLocalOf { DynamicAlbumPalette.Default }

/**
 * Provides an animated [DynamicAlbumPalette] to descendant composables.
 */
@Composable
fun ProvideDynamicAlbumTheme(
    palette: DynamicAlbumPalette,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val durationMs = if (reducedMotion) {
        AmpMotion.ReducedMotionDurationMs
    } else {
        AmpMotion.ThemeTransitionDurationMs
    }
    val spec = tween<Color>(durationMillis = durationMs, easing = AmpMotion.AmpEasing)

    val accent by animateColorAsState(palette.accent, animationSpec = spec, label = "amp_accent")
    val onAccent by animateColorAsState(palette.onAccent, animationSpec = spec, label = "amp_on_accent")
    val ambientTop by animateColorAsState(palette.ambientTop, animationSpec = spec, label = "amp_ambient_top")
    val ambientBottom by animateColorAsState(palette.ambientBottom, animationSpec = spec, label = "amp_ambient_bottom")
    val miniPlayerTint by animateColorAsState(palette.miniPlayerTint, animationSpec = spec, label = "amp_mini_tint")
    val scrubberActive by animateColorAsState(palette.scrubberActive, animationSpec = spec, label = "amp_scrubber")

    CompositionLocalProvider(
        LocalDynamicAlbumColors provides DynamicAlbumPalette(
            accent = accent,
            onAccent = onAccent,
            ambientTop = ambientTop,
            ambientBottom = ambientBottom,
            miniPlayerTint = miniPlayerTint,
            scrubberActive = scrubberActive
        ),
        content = content
    )
}

/**
 * Pure Kotlin WCAG 2.1 relative luminance calculation (0.0 for black, 1.0 for white).
 */
fun relativeLuminance(color: Color): Double {
    fun linearize(channel: Float): Double {
        val c = channel.coerceIn(0f, 1f).toDouble()
        return if (c <= 0.04045) {
            c / 12.92
        } else {
            ((c + 0.055) / 1.055).pow(2.4)
        }
    }
    val r = linearize(color.red)
    val g = linearize(color.green)
    val b = linearize(color.blue)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

/**
 * Pure Kotlin WCAG 2.1 contrast ratio between two opaque colors (range 1.0..21.0).
 */
fun contrastRatio(foreground: Color, background: Color): Double {
    val l1 = relativeLuminance(foreground)
    val l2 = relativeLuminance(background)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

/**
 * Clamps any arbitrary artwork color into a dark-first [DynamicAlbumPalette] that strictly
 * guarantees:
 * - `contrastRatio(accent, AmpColors.Surface1) >= 4.5`
 * - `contrastRatio(onAccent, accent) >= 4.5`
 * - Dark, atmospheric `ambientTop` / `ambientBottom` that never wash out white foreground text.
 */
fun clampForDarkSurface(rawColor: Color): DynamicAlbumPalette {
    val hsl = rgbToHsl(rawColor)
    val rawHue = hsl[0]
    val rawSat = hsl[1]
    val rawLight = hsl[2]

    // Low-saturation artwork (pure white, pure black, grayscale): fall back to signature amp red
    // with safe dark neutral ambient gradient so white text remains crisp.
    val isAchromatic = rawSat < 0.12f
    val effectiveHue: Float
    val effectiveSat: Float
    val ambientTop: Color
    val ambientBottom: Color

    if (isAchromatic) {
        val defaultHsl = rgbToHsl(AmpColors.DefaultAccentLight)
        effectiveHue = defaultHsl[0]
        effectiveSat = defaultHsl[1].coerceIn(0.45f, 0.85f)
        ambientTop = if (rawLight >= 0.75f) Color(0xFF242428) else Color(0xFF141416)
        ambientBottom = Color(0xFF0A0A0C)
    } else {
        effectiveHue = rawHue
        effectiveSat = rawSat.coerceIn(0.45f, 0.85f)
        ambientTop = hslToColor(
            hue = effectiveHue,
            saturation = rawSat.coerceIn(0.28f, 0.65f),
            lightness = (rawLight * 0.28f).coerceIn(0.12f, 0.22f)
        )
        ambientBottom = hslToColor(
            hue = effectiveHue,
            saturation = rawSat.coerceIn(0.18f, 0.45f),
            lightness = (rawLight * 0.12f).coerceIn(0.04f, 0.09f)
        )
    }

    // Find an accent lightness that passes >= 4.5:1 against Surface1 (#1C1C1E).
    var accentLightness = if (isAchromatic) 0.61f else rawLight.coerceIn(0.58f, 0.76f)
    var accent = hslToColor(effectiveHue, effectiveSat, accentLightness)
    while (contrastRatio(accent, AmpColors.Surface1) < 4.5 && accentLightness < 0.96f) {
        accentLightness = (accentLightness + 0.01f).coerceAtMost(0.96f)
        accent = hslToColor(effectiveHue, effectiveSat, accentLightness)
    }

    // Choose high-contrast foreground for pills/buttons using accent as background.
    val contrastWhite = contrastRatio(Color.White, accent)
    val contrastBlack = contrastRatio(Color.Black, accent)
    val onAccent = when {
        contrastWhite >= 4.5 -> Color.White
        contrastBlack >= 4.5 -> Color.Black
        contrastBlack >= contrastWhite -> Color.Black
        else -> Color.White
    }

    return DynamicAlbumPalette(
        accent = accent,
        onAccent = onAccent,
        ambientTop = ambientTop,
        ambientBottom = ambientBottom,
        miniPlayerTint = accent.copy(alpha = 0.10f),
        scrubberActive = accent
    )
}

internal fun rgbToHsl(color: Color): FloatArray {
    val r = color.red.coerceIn(0f, 1f)
    val g = color.green.coerceIn(0f, 1f)
    val b = color.blue.coerceIn(0f, 1f)

    val maxVal = max(r, max(g, b))
    val minVal = min(r, min(g, b))
    val delta = maxVal - minVal

    val lightness = (maxVal + minVal) / 2f
    val saturation = if (delta == 0f) {
        0f
    } else {
        delta / (1f - abs(2f * lightness - 1f))
    }

    val hue = when {
        delta == 0f -> 0f
        maxVal == r -> 60f * (((g - b) / delta) % 6f)
        maxVal == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }

    return floatArrayOf(hue, saturation.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f))
}

internal fun hslToColor(hue: Float, saturation: Float, lightness: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)

    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f

    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }

    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}

/**
 * Extracts and caches [DynamicAlbumPalette] instances off the main thread via AndroidX Palette,
 * with curated palettes for Demo Mode (`demo-cover-*`) IDs.
 */
object DynamicAlbumThemeExtractor {

    private val cache = LruCache<String, DynamicAlbumPalette>(128)

    private val demoSeedColors: List<Color> = listOf(
        Color(0xFFE94057), // Crimson Rose
        Color(0xFF3B82F6), // Midnight Electric Blue
        Color(0xFFF59E0B), // Warm Amber Vinyl
        Color(0xFF10B981), // Emerald Synth
        Color(0xFFA855F7), // Ultraviolet Indigo
        Color(0xFFEC4899), // Neon Magenta
        Color(0xFF06B6D4), // Deep Cyan
        Color(0xFFF97316)  // Sunset Tangerine
    )

    fun cachedOrNull(coverArtId: String?): DynamicAlbumPalette? {
        if (coverArtId.isNullOrBlank()) return null
        return cache.get(coverArtId)
    }

    /**
     * Returns a deterministic curated palette for `demo-cover-*` IDs so Demo Mode immediately
     * shifts theme colors across albums without requiring network bitmap decoding.
     */
    fun paletteForDemoCover(coverArtId: String?): DynamicAlbumPalette {
        if (coverArtId.isNullOrBlank()) return DynamicAlbumPalette.Default
        cache.get(coverArtId)?.let { return it }

        val seedIndex = demoCoverIndex(coverArtId)
        val palette = clampForDarkSurface(demoSeedColors[seedIndex % demoSeedColors.size])
        cache.put(coverArtId, palette)
        return palette
    }

    /**
     * Extracts a clamped [DynamicAlbumPalette] from a [Bitmap] on [Dispatchers.Default]
     * following the swatch priority order defined in DESIGN.md.
     */
    suspend fun extractFromBitmap(
        coverArtId: String?,
        bitmap: Bitmap?
    ): DynamicAlbumPalette {
        if (coverArtId != null) {
            cache.get(coverArtId)?.let { return it }
            if (coverArtId.startsWith("demo-cover-")) {
                return paletteForDemoCover(coverArtId)
            }
        }
        if (bitmap == null) return DynamicAlbumPalette.Default

        val extracted = withContext(Dispatchers.Default) {
            val safeBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                bitmap
            }
            val palette = Palette.from(safeBitmap)
                .maximumColorCount(16)
                .generate()

            val swatch = selectBestSwatch(palette)
            if (swatch != null) {
                clampForDarkSurface(Color(swatch.rgb))
            } else {
                DynamicAlbumPalette.Default
            }
        }

        if (coverArtId != null) {
            cache.put(coverArtId, extracted)
        }
        return extracted
    }

    private fun selectBestSwatch(palette: Palette): Palette.Swatch? {
        val candidates = listOfNotNull(
            palette.vibrantSwatch,
            palette.lightVibrantSwatch,
            palette.mutedSwatch,
            palette.dominantSwatch
        )
        return candidates.firstOrNull { swatch ->
            val hsl = swatch.hsl
            hsl[1] >= 0.12f && swatch.population >= 16
        } ?: candidates.firstOrNull()
    }

    internal fun demoCoverIndex(coverArtId: String): Int {
        val digits = coverArtId.filter { it.isDigit() }.toIntOrNull()
        if (digits != null && digits > 0) {
            return (digits - 1).coerceAtLeast(0)
        }
        return abs(coverArtId.hashCode())
    }
}
