package com.pvmarcon.amp.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Dark-first color tokens for amp, aligned with DESIGN.md.
 */
object AmpColors {
    val Canvas = Color(0xFF000000)
    val Surface1 = Color(0xFF1C1C1E)
    val Surface2 = Color(0xFF2C2C2E)
    val Surface3 = Color(0xFF3A3A3C)
    val SurfaceHighContrast = Color(0xFF242426)

    val GlassRegular = Color(0xCC1C1C1E) // rgba(28, 28, 30, 0.80)
    val GlassOverGradient = Color(0x8C1C1C1E) // rgba(28, 28, 30, 0.55)

    val Hairline = Color.White.copy(alpha = 0.10f)
    val GlassBorder = Color.White.copy(alpha = 0.12f)
    val GlassTopHighlight = Color.White.copy(alpha = 0.14f)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFEBEBF5).copy(alpha = 0.60f)
    val TextTertiary = Color(0xFFEBEBF5).copy(alpha = 0.38f)

    val DefaultAccent = Color(0xFFFA2D48)
    val DefaultAccentLight = Color(0xFFFC3C44)
    val DefaultAccentFill = Color(0xFFD9233C)

    val Success = Color(0xFF30D158)
    val Warning = Color(0xFFFF9F0A)
    val Error = Color(0xFFFF453A)
    val ErrorFill = Color(0xFFD83B31)
}

/**
 * Strict 4dp-grid spacing scale.
 */
object AmpSpacing {
    val Xxs: Dp = 4.dp
    val Xs: Dp = 8.dp
    val Sm: Dp = 12.dp
    val Md: Dp = 16.dp
    val Lg: Dp = 20.dp
    val Xl: Dp = 24.dp
    val Xxl: Dp = 32.dp

    val TouchTargetMin: Dp = 48.dp
    val TrackRowMinHeight: Dp = 56.dp
    val MiniPlayerHeight: Dp = 60.dp
}

/**
 * Concentric corner radius scale and helper.
 */
object AmpRadii {
    val Small: Dp = 10.dp
    val Medium: Dp = 14.dp
    val Large: Dp = 22.dp

    val SmallShape = RoundedCornerShape(Small)
    val MediumShape = RoundedCornerShape(Medium)
    val LargeShape = RoundedCornerShape(Large)
    val PillShape = CircleShape

    fun concentricInner(outerRadius: Dp, padding: Dp): Dp =
        (outerRadius - padding).coerceAtLeast(0.dp)
}

/**
 * Motion constants from DESIGN.md.
 */
object AmpMotion {
    val AmpEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    const val FeedbackDurationMs = 180
    const val TransitionDurationMs = 320
    const val ThemeTransitionDurationMs = 380
    const val ReducedMotionDurationMs = 120

    fun <T> standardSpring() = spring<T>(
        dampingRatio = 0.82f,
        stiffness = 380f
    )

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

/**
 * Apple Dynamic Type scale mapped 1:1 to Compose sp using native system sans-serif.
 */
object AmpTextStyles {
    private val Family = FontFamily.SansSerif

    val LargeTitle = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 41.sp,
        letterSpacing = (-0.02).em
    )

    val Title1 = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.02).em
    )

    val Title2 = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.015).em
    )

    val Title3 = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.01).em
    )

    val Headline = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.em
    )

    val Body = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.em
    )

    val Callout = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.em
    )

    val Subhead = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.em
    )

    val Footnote = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.em
    )

    val Caption1 = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.01.em
    )

    val Caption2 = TextStyle(
        fontFamily = Family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.02.em
    )
}

/**
 * Applies tabular numerals (`tnum`) to prevent horizontal jitter on timers, track numbers, and bitrates.
 */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

val AmpTypography = Typography(
    displayLarge = AmpTextStyles.LargeTitle,
    displayMedium = AmpTextStyles.Title1,
    displaySmall = AmpTextStyles.Title2,
    headlineLarge = AmpTextStyles.Title1,
    headlineMedium = AmpTextStyles.Title2,
    headlineSmall = AmpTextStyles.Title3,
    titleLarge = AmpTextStyles.Title2,
    titleMedium = AmpTextStyles.Headline,
    titleSmall = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = AmpTextStyles.Body,
    bodyMedium = AmpTextStyles.Subhead,
    bodySmall = AmpTextStyles.Footnote,
    labelLarge = AmpTextStyles.Headline,
    labelMedium = AmpTextStyles.Caption1,
    labelSmall = AmpTextStyles.Caption2
)
