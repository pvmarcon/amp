package com.pvmarcon.amp.player

import com.pvmarcon.amp.domain.model.AudioEnhancementMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioEnhancementPresetTest {

    @Test
    fun `NATURAL mode disables all processing with 0 dB gain`() {
        val spec = AudioEnhancementPresetSpec.forMode(AudioEnhancementMode.NATURAL)

        assertEquals(AudioEnhancementMode.NATURAL, spec.mode)
        assertFalse(spec.enabled)
        assertEquals(0.0f, spec.inputGainDb, 0.0001f)
        assertEquals(0, spec.fallbackLoudnessGainMb)
        assertTrue(spec.eqBands.isEmpty())
        assertFalse(spec.limiter.enabled)
    }

    @Test
    fun `DYNAMIC mode applies punchy gain clarity EQ and soft anti-clipping limiter`() {
        val spec = AudioEnhancementPresetSpec.forMode(AudioEnhancementMode.DYNAMIC)

        assertEquals(AudioEnhancementMode.DYNAMIC, spec.mode)
        assertTrue(spec.enabled)
        assertEquals(2.5f, spec.inputGainDb, 0.0001f)
        assertEquals(250, spec.fallbackLoudnessGainMb)
        assertEquals(AudioEnhancementPresetSpec.PRE_EQ_BAND_COUNT, spec.eqBands.size)

        assertTrue(spec.limiter.enabled)
        assertTrue("Limiter threshold must stay below 0 dB to prevent clipping", spec.limiter.thresholdDb < 0.0f)
        assertEquals(-1.0f, spec.limiter.thresholdDb, 0.0001f)
        assertEquals(4.0f, spec.limiter.ratio, 0.0001f)
        assertEquals(2.0f, spec.limiter.attackTimeMs, 0.0001f)
        assertEquals(60.0f, spec.limiter.releaseTimeMs, 0.0001f)

        assertStrictlyAscendingFrequencies(spec.eqBands)
        assertSafeGainBounds(spec)
    }

    @Test
    fun `VOCAL_CLARITY mode emphasizes vocal presence with mud cut and soft limiter`() {
        val spec = AudioEnhancementPresetSpec.forMode(AudioEnhancementMode.VOCAL_CLARITY)

        assertEquals(AudioEnhancementMode.VOCAL_CLARITY, spec.mode)
        assertTrue(spec.enabled)
        assertEquals(2.0f, spec.inputGainDb, 0.0001f)
        assertEquals(200, spec.fallbackLoudnessGainMb)
        assertEquals(AudioEnhancementPresetSpec.PRE_EQ_BAND_COUNT, spec.eqBands.size)

        val lowMidBand = spec.eqBands.first { it.cutoffFrequencyHz == 250f }
        val vocalPresenceBand = spec.eqBands.first { it.cutoffFrequencyHz == 2_500f }
        val upperPresenceBand = spec.eqBands.first { it.cutoffFrequencyHz == 5_000f }
        assertTrue(lowMidBand.gainDb < 0.0f)
        assertTrue(vocalPresenceBand.gainDb >= 2.0f)
        assertTrue(upperPresenceBand.gainDb > 0.0f)

        assertTrue(spec.limiter.enabled)
        assertTrue("Limiter threshold must stay below 0 dB to prevent clipping", spec.limiter.thresholdDb < 0.0f)
        assertStrictlyAscendingFrequencies(spec.eqBands)
        assertSafeGainBounds(spec)
    }

    private fun assertStrictlyAscendingFrequencies(bands: List<EqBandSpec>) {
        for (index in 1 until bands.size) {
            assertTrue(
                "EQ band cutoff frequencies must be strictly ascending",
                bands[index].cutoffFrequencyHz > bands[index - 1].cutoffFrequencyHz
            )
        }
    }

    private fun assertSafeGainBounds(spec: AudioEnhancementPresetSpec) {
        assertTrue(spec.inputGainDb in 0.0f..4.0f)
        spec.eqBands.forEach { band ->
            assertTrue("EQ band gain ${band.gainDb} dB out of safe bounds", band.gainDb in -6.0f..6.0f)
        }
        assertTrue(spec.fallbackLoudnessGainMb in 0..400)
    }
}
