package com.pvmarcon.amp.player

import com.pvmarcon.amp.domain.model.ReplayGainInfo
import com.pvmarcon.amp.domain.model.ReplayGainMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ReplayGainCalculatorTest {

    @Test
    fun `returns unity volume when mode is OFF or info is null`() {
        val info = ReplayGainInfo(trackGainDb = -6.0, albumGainDb = -8.0, trackPeak = 0.9, albumPeak = 0.95)
        assertEquals(1.0f, ReplayGainCalculator.computeLinearVolume(info, ReplayGainMode.OFF), 0.0001f)
        assertEquals(1.0f, ReplayGainCalculator.computeLinearVolume(null, ReplayGainMode.TRACK), 0.0001f)
        assertEquals(1.0f, ReplayGainCalculator.computeLinearVolume(null, ReplayGainMode.ALBUM), 0.0001f)
    }

    @Test
    fun `attenuates negative dB gain accurately with explicit 0 dB preamp`() {
        val info = ReplayGainInfo(trackGainDb = -6.0206, trackPeak = 0.9)
        val volume = ReplayGainCalculator.computeLinearVolume(info, ReplayGainMode.TRACK, preAmpDb = 0.0)
        assertEquals(0.5f, volume, 0.002f)
    }

    @Test
    fun `uses modern +4 dB Spotify target preamp by default`() {
        assertEquals(4.0, ReplayGainCalculator.SPOTIFY_TARGET_PREAMP_DB, 0.0001)

        // -4.0 dB + 4.0 dB default preamp => 0.0 dB => unity 1.0f
        val modernMaster = ReplayGainInfo(trackGainDb = -4.0, trackPeak = 0.95)
        assertEquals(1.0f, ReplayGainCalculator.computeLinearVolume(modernMaster, ReplayGainMode.TRACK), 0.001f)

        // -10.0206 dB + 4.0 dB default preamp => -6.0206 dB => ~0.5f
        val loudMaster = ReplayGainInfo(trackGainDb = -10.0206, trackPeak = 0.95)
        assertEquals(0.5f, ReplayGainCalculator.computeLinearVolume(loudMaster, ReplayGainMode.TRACK), 0.002f)
    }

    @Test
    fun `applies peak anti-clipping protection on positive dB gain`() {
        // +3 dB with explicit 0 dB preamp => linear ~1.4125, peak = 1.25 => max safe linear = 1.0 / 1.25 = 0.8
        val info = ReplayGainInfo(trackGainDb = 3.0, trackPeak = 1.25)
        val volume = ReplayGainCalculator.computeLinearVolume(info, ReplayGainMode.TRACK, preAmpDb = 0.0)
        assertEquals(0.8f, volume, 0.001f)

        // With default +4 dB preamp: -1.0 dB + 4.0 dB = +3.0 dB => still capped by 1.0 / 1.25 = 0.8
        val defaultPreAmpInfo = ReplayGainInfo(trackGainDb = -1.0, trackPeak = 1.25)
        assertEquals(0.8f, ReplayGainCalculator.computeLinearVolume(defaultPreAmpInfo, ReplayGainMode.TRACK), 0.001f)
    }

    @Test
    fun `clamps positive gain without clipping peak to upper bound 1_0`() {
        val info = ReplayGainInfo(trackGainDb = 6.0, trackPeak = 0.5)
        val volume = ReplayGainCalculator.computeLinearVolume(info, ReplayGainMode.TRACK, preAmpDb = 0.0)
        assertEquals(1.0f, volume, 0.0001f)
    }

    @Test
    fun `clamps extreme negative attenuation to lower bound 0_05`() {
        val info = ReplayGainInfo(trackGainDb = -40.0)
        val volume = ReplayGainCalculator.computeLinearVolume(info, ReplayGainMode.TRACK, preAmpDb = 0.0)
        assertEquals(0.05f, volume, 0.0001f)
    }

    @Test
    fun `prefers track gain in TRACK mode and falls back to album gain`() {
        val both = ReplayGainInfo(trackGainDb = -6.0, albumGainDb = -12.0)
        assertEquals(
            0.5012f,
            ReplayGainCalculator.computeLinearVolume(both, ReplayGainMode.TRACK, preAmpDb = 0.0),
            0.002f
        )

        val albumOnly = ReplayGainInfo(trackGainDb = null, albumGainDb = -12.0)
        assertEquals(
            0.2512f,
            ReplayGainCalculator.computeLinearVolume(albumOnly, ReplayGainMode.TRACK, preAmpDb = 0.0),
            0.002f
        )
    }

    @Test
    fun `prefers album gain in ALBUM mode and falls back to track gain`() {
        val both = ReplayGainInfo(trackGainDb = -6.0, albumGainDb = -12.0)
        assertEquals(
            0.2512f,
            ReplayGainCalculator.computeLinearVolume(both, ReplayGainMode.ALBUM, preAmpDb = 0.0),
            0.002f
        )

        val trackOnly = ReplayGainInfo(trackGainDb = -6.0, albumGainDb = null)
        assertEquals(
            0.5012f,
            ReplayGainCalculator.computeLinearVolume(trackOnly, ReplayGainMode.ALBUM, preAmpDb = 0.0),
            0.002f
        )
    }

    @Test
    fun `applies preAmpDb offset before linear conversion`() {
        val info = ReplayGainInfo(trackGainDb = -6.0)
        val volume = ReplayGainCalculator.computeLinearVolume(info, ReplayGainMode.TRACK, preAmpDb = -6.0)
        assertEquals(0.2512f, volume, 0.002f)
    }
}
