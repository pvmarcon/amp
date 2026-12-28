package com.pvmarcon.amp.player

import com.pvmarcon.amp.domain.model.ReplayGainInfo
import com.pvmarcon.amp.domain.model.ReplayGainMode
import kotlin.math.min
import kotlin.math.pow

object ReplayGainCalculator {
    const val MIN_VOLUME = 0.05f
    const val MAX_VOLUME = 1.0f
    const val SPOTIFY_TARGET_PREAMP_DB = 4.0

    fun computeLinearVolume(
        info: ReplayGainInfo?,
        mode: ReplayGainMode,
        preAmpDb: Double = SPOTIFY_TARGET_PREAMP_DB
    ): Float {
        if (mode == ReplayGainMode.OFF || info == null) {
            return MAX_VOLUME
        }

        val gainDb = when (mode) {
            ReplayGainMode.OFF -> return MAX_VOLUME
            ReplayGainMode.TRACK -> info.trackGainDb ?: info.albumGainDb
            ReplayGainMode.ALBUM -> info.albumGainDb ?: info.trackGainDb
        } ?: return MAX_VOLUME

        if (!gainDb.isFinite() || !preAmpDb.isFinite()) {
            return MAX_VOLUME
        }

        val peak = when (mode) {
            ReplayGainMode.OFF -> null
            ReplayGainMode.TRACK -> info.trackPeak ?: info.albumPeak
            ReplayGainMode.ALBUM -> info.albumPeak ?: info.trackPeak
        }

        var linear = 10.0.pow((gainDb + preAmpDb) / 20.0)
        if (peak != null && peak.isFinite() && peak > 0.0) {
            linear = min(linear, 1.0 / peak)
        }

        return linear.toFloat().coerceIn(MIN_VOLUME, MAX_VOLUME)
    }
}
