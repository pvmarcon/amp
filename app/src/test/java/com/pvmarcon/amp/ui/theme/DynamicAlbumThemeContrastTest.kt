package com.pvmarcon.amp.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicAlbumThemeContrastTest {

    @Test
    fun relativeLuminanceAndContrastRatio_matchWcagReferenceValues() {
        assertEquals(0.0, relativeLuminance(Color.Black), 1e-4)
        assertEquals(1.0, relativeLuminance(Color.White), 1e-4)
        assertEquals(21.0, contrastRatio(Color.White, Color.Black), 1e-3)
        assertEquals(1.0, contrastRatio(AmpColors.Surface1, AmpColors.Surface1), 1e-3)
    }

    @Test
    fun clampForDarkSurface_guaranteesWcagContrastAcrossExtremeColors() {
        val extremeColors = listOf(
            "Pure White" to Color(0xFFFFFFFF),
            "Pure Black" to Color(0xFF000000),
            "Neon Yellow" to Color(0xFFFFFF00),
            "Dark Navy" to Color(0xFF0A0E2A),
            "Vivid Red" to Color(0xFFFF0000),
            "Mid Gray" to Color(0xFF777777),
            "Pure Cyan" to Color(0xFF00FFFF),
            "Deep Purple" to Color(0xFF2A004F),
            "Bright Lime" to Color(0xFF00FF00)
        )

        for ((name, rawColor) in extremeColors) {
            val palette = clampForDarkSurface(rawColor)

            val accentOnSurface1 = contrastRatio(palette.accent, AmpColors.Surface1)
            assertTrue(
                "Expected accent contrast >= 4.5 on Surface1 for $name, got $accentOnSurface1",
                accentOnSurface1 >= 4.5
            )

            val accentOnCanvas = contrastRatio(palette.accent, AmpColors.Canvas)
            assertTrue(
                "Expected accent contrast >= 4.5 on Canvas for $name, got $accentOnCanvas",
                accentOnCanvas >= 4.5
            )

            val onAccentContrast = contrastRatio(palette.onAccent, palette.accent)
            assertTrue(
                "Expected onAccent contrast >= 4.5 on accent for $name, got $onAccentContrast",
                onAccentContrast >= 4.5
            )

            val whiteOnAmbientTop = contrastRatio(AmpColors.TextPrimary, palette.ambientTop)
            assertTrue(
                "Expected white text contrast >= 7.0 on ambientTop for $name, got $whiteOnAmbientTop",
                whiteOnAmbientTop >= 7.0
            )

            val whiteOnAmbientBottom = contrastRatio(AmpColors.TextPrimary, palette.ambientBottom)
            assertTrue(
                "Expected white text contrast >= 10.0 on ambientBottom for $name, got $whiteOnAmbientBottom",
                whiteOnAmbientBottom >= 10.0
            )
        }
    }

    @Test
    fun defaultPalette_satisfiesWcagContrastRequirements() {
        val palette = DynamicAlbumPalette.Default
        assertTrue(contrastRatio(palette.accent, AmpColors.Surface1) >= 4.5)
        assertTrue(contrastRatio(palette.onAccent, palette.accent) >= 4.5)
        assertTrue(contrastRatio(AmpColors.TextPrimary, palette.ambientTop) >= 7.0)
    }
}
