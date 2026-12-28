package com.pvmarcon.amp.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class CrossfadeCalculatorTest {

    @Test
    fun `returns unity factor when crossfade is disabled or duration is invalid`() {
        assertEquals(1.0f, CrossfadeCalculator.computeFadeFactor(0L, 180_000L, crossfadeSeconds = 0), 0.0001f)
        assertEquals(1.0f, CrossfadeCalculator.computeFadeFactor(179_000L, 180_000L, crossfadeSeconds = 0), 0.0001f)
        assertEquals(1.0f, CrossfadeCalculator.computeFadeFactor(5_000L, 180_000L, crossfadeSeconds = -3), 0.0001f)
        assertEquals(1.0f, CrossfadeCalculator.computeFadeFactor(1_000L, 0L, crossfadeSeconds = 5), 0.0001f)
        assertEquals(1.0f, CrossfadeCalculator.computeFadeFactor(1_000L, -100L, crossfadeSeconds = 5), 0.0001f)
    }

    @Test
    fun `computes equal-power fade-in at start mid and end of window`() {
        val durationMs = 180_000L
        val crossfadeSec = 10 // window = 10_000ms

        val atStart = CrossfadeCalculator.computeFadeFactor(0L, durationMs, crossfadeSec)
        val atMid = CrossfadeCalculator.computeFadeFactor(5_000L, durationMs, crossfadeSec)
        val atEnd = CrossfadeCalculator.computeFadeFactor(10_000L, durationMs, crossfadeSec)
        val inMiddleOfTrack = CrossfadeCalculator.computeFadeFactor(90_000L, durationMs, crossfadeSec)

        assertEquals(0.0f, atStart, 0.0001f)
        assertEquals(sin(PI / 4.0).toFloat(), atMid, 0.001f)
        assertEquals(1.0f, atEnd, 0.0001f)
        assertEquals(1.0f, inMiddleOfTrack, 0.0001f)
    }

    @Test
    fun `computes equal-power fade-out at start mid and end of window`() {
        val durationMs = 180_000L
        val crossfadeSec = 8 // window = 8_000ms

        val beforeFadeOut = CrossfadeCalculator.computeFadeFactor(172_000L, durationMs, crossfadeSec)
        val atMidFadeOut = CrossfadeCalculator.computeFadeFactor(176_000L, durationMs, crossfadeSec)
        val atTrackEnd = CrossfadeCalculator.computeFadeFactor(180_000L, durationMs, crossfadeSec)

        assertEquals(1.0f, beforeFadeOut, 0.0001f)
        assertEquals(sin(PI / 4.0).toFloat(), atMidFadeOut, 0.001f)
        assertEquals(0.0f, atTrackEnd, 0.0001f)
    }

    @Test
    fun `clamps crossfade window to one third of short track duration`() {
        // 12s track with 10s crossfade => effective window = 4_000ms
        val durationMs = 12_000L
        val crossfadeSec = 10

        val fadeInMid = CrossfadeCalculator.computeFadeFactor(2_000L, durationMs, crossfadeSec)
        val steadyCenter = CrossfadeCalculator.computeFadeFactor(6_000L, durationMs, crossfadeSec)
        val fadeOutMid = CrossfadeCalculator.computeFadeFactor(10_000L, durationMs, crossfadeSec)

        assertEquals(sin(PI / 4.0).toFloat(), fadeInMid, 0.001f)
        assertEquals(1.0f, steadyCenter, 0.0001f)
        assertEquals(sin(PI / 4.0).toFloat(), fadeOutMid, 0.001f)
    }

    @Test
    fun `respects disabled fade-in and fade-out flags`() {
        val durationMs = 180_000L
        val crossfadeSec = 5

        // Fade-in disabled: start of track stays at 1.0f while end still fades out
        assertEquals(
            1.0f,
            CrossfadeCalculator.computeFadeFactor(0L, durationMs, crossfadeSec, enableFadeIn = false, enableFadeOut = true),
            0.0001f
        )
        assertTrue(
            CrossfadeCalculator.computeFadeFactor(178_000L, durationMs, crossfadeSec, enableFadeIn = false, enableFadeOut = true) < 1.0f
        )

        // Fade-out disabled: end of track stays at 1.0f while start still fades in
        assertTrue(
            CrossfadeCalculator.computeFadeFactor(1_000L, durationMs, crossfadeSec, enableFadeIn = true, enableFadeOut = false) < 1.0f
        )
        assertEquals(
            1.0f,
            CrossfadeCalculator.computeFadeFactor(179_000L, durationMs, crossfadeSec, enableFadeIn = true, enableFadeOut = false),
            0.0001f
        )
    }

    @Test
    fun `combineWithReplayGain multiplies and clamps within 0 to 1`() {
        assertEquals(0.4f, CrossfadeCalculator.combineWithReplayGain(0.8f, 0.5f), 0.0001f)
        assertEquals(0.0f, CrossfadeCalculator.combineWithReplayGain(0.8f, 0.0f), 0.0001f)
        assertEquals(1.0f, CrossfadeCalculator.combineWithReplayGain(1.5f, 1.2f), 0.0001f)
        assertEquals(0.0f, CrossfadeCalculator.combineWithReplayGain(-0.5f, 0.5f), 0.0001f)
    }
}
