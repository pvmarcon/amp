package com.pvmarcon.amp.player

import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure Kotlin equal-power crossfade volume curve calculator.
 *
 * Uses a smooth quarter-wave sine curve (`sin(progress * PI / 2)`) for fade-in
 * and fade-out ramps, clamped so short tracks never overlap their own fades.
 */
object CrossfadeCalculator {
    const val MIN_SECONDS: Int = 0
    const val MAX_SECONDS: Int = 10

    val SUPPORTED_SECONDS: List<Int> = listOf(0, 3, 5, 8, 10)

    fun computeFadeFactor(
        positionMs: Long,
        durationMs: Long,
        crossfadeSeconds: Int,
        enableFadeIn: Boolean = true,
        enableFadeOut: Boolean = true
    ): Float {
        if (crossfadeSeconds <= 0 || durationMs <= 0L) {
            return 1.0f
        }

        val requestedWindowMs = crossfadeSeconds.coerceAtMost(MAX_SECONDS) * 1_000L
        val fadeWindowMs = min(requestedWindowMs, durationMs / 3L)
        if (fadeWindowMs <= 0L) {
            return 1.0f
        }

        val clampedPositionMs = positionMs.coerceIn(0L, durationMs)
        val remainingMs = (durationMs - clampedPositionMs).coerceAtLeast(0L)

        return when {
            enableFadeIn && clampedPositionMs < fadeWindowMs -> {
                val progress = clampedPositionMs.toDouble() / fadeWindowMs.toDouble()
                sin(progress * (PI / 2.0)).toFloat().coerceIn(0f, 1f)
            }
            enableFadeOut && remainingMs < fadeWindowMs -> {
                val progress = remainingMs.toDouble() / fadeWindowMs.toDouble()
                sin(progress * (PI / 2.0)).toFloat().coerceIn(0f, 1f)
            }
            else -> 1.0f
        }
    }

    fun combineWithReplayGain(
        replayGainLinear: Float,
        fadeFactor: Float
    ): Float {
        val safeGain = if (replayGainLinear.isFinite()) replayGainLinear else 1.0f
        val safeFade = if (fadeFactor.isFinite()) fadeFactor else 1.0f
        return (safeGain * safeFade).coerceIn(0f, 1f)
    }
}
