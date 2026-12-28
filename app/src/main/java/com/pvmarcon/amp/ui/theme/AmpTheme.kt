package com.pvmarcon.amp.ui.theme

import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

val LocalReducedMotion = compositionLocalOf { false }

/**
 * Root theme for amp: Dark-first Material 3 scheme + Apple Dynamic Type + DynamicAlbumTheme.
 */
@Composable
fun AmpTheme(
    dynamicPalette: DynamicAlbumPalette = DynamicAlbumPalette.Default,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    ProvideDynamicAlbumTheme(
        palette = dynamicPalette,
        reducedMotion = reducedMotion
    ) {
        val activePalette = LocalDynamicAlbumColors.current
        val colorScheme = darkColorScheme(
            primary = activePalette.accent,
            onPrimary = activePalette.onAccent,
            primaryContainer = AmpColors.Surface2,
            onPrimaryContainer = AmpColors.TextPrimary,
            secondary = AmpColors.Surface2,
            onSecondary = AmpColors.TextPrimary,
            secondaryContainer = AmpColors.Surface3,
            onSecondaryContainer = AmpColors.TextPrimary,
            background = AmpColors.Canvas,
            onBackground = AmpColors.TextPrimary,
            surface = AmpColors.Surface1,
            onSurface = AmpColors.TextPrimary,
            surfaceVariant = AmpColors.Surface2,
            onSurfaceVariant = AmpColors.TextSecondary,
            outline = AmpColors.Hairline,
            outlineVariant = AmpColors.GlassBorder,
            error = AmpColors.Error,
            onError = AmpColors.TextPrimary
        )

        CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = AmpTypography,
                content = content
            )
        }
    }
}
