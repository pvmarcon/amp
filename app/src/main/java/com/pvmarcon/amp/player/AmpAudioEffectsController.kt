package com.pvmarcon.amp.player

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.RequiresApi
import com.pvmarcon.amp.domain.model.AudioEnhancementMode
import javax.inject.Inject
import javax.inject.Singleton

data class EqBandSpec(
    val cutoffFrequencyHz: Float,
    val gainDb: Float
)

data class LimiterSpec(
    val enabled: Boolean,
    val attackTimeMs: Float,
    val releaseTimeMs: Float,
    val ratio: Float,
    val thresholdDb: Float,
    val postGainDb: Float = 0.0f
)

data class AudioEnhancementPresetSpec(
    val mode: AudioEnhancementMode,
    val enabled: Boolean,
    val inputGainDb: Float,
    val fallbackLoudnessGainMb: Int,
    val eqBands: List<EqBandSpec>,
    val limiter: LimiterSpec
) {
    companion object {
        const val PRE_EQ_BAND_COUNT = 5

        fun forMode(mode: AudioEnhancementMode): AudioEnhancementPresetSpec = when (mode) {
            AudioEnhancementMode.NATURAL -> AudioEnhancementPresetSpec(
                mode = AudioEnhancementMode.NATURAL,
                enabled = false,
                inputGainDb = 0.0f,
                fallbackLoudnessGainMb = 0,
                eqBands = emptyList(),
                limiter = LimiterSpec(
                    enabled = false,
                    attackTimeMs = 2.0f,
                    releaseTimeMs = 60.0f,
                    ratio = 1.0f,
                    thresholdDb = -1.0f,
                    postGainDb = 0.0f
                )
            )

            AudioEnhancementMode.DYNAMIC -> AudioEnhancementPresetSpec(
                mode = AudioEnhancementMode.DYNAMIC,
                enabled = true,
                inputGainDb = 2.5f,
                fallbackLoudnessGainMb = 250,
                eqBands = listOf(
                    EqBandSpec(cutoffFrequencyHz = 90f, gainDb = 1.0f),
                    EqBandSpec(cutoffFrequencyHz = 250f, gainDb = 0.0f),
                    EqBandSpec(cutoffFrequencyHz = 1_000f, gainDb = 0.0f),
                    EqBandSpec(cutoffFrequencyHz = 6_000f, gainDb = 1.5f),
                    EqBandSpec(cutoffFrequencyHz = 12_000f, gainDb = 1.2f)
                ),
                limiter = LimiterSpec(
                    enabled = true,
                    attackTimeMs = 2.0f,
                    releaseTimeMs = 60.0f,
                    ratio = 4.0f,
                    thresholdDb = -1.0f,
                    postGainDb = 0.0f
                )
            )

            AudioEnhancementMode.VOCAL_CLARITY -> AudioEnhancementPresetSpec(
                mode = AudioEnhancementMode.VOCAL_CLARITY,
                enabled = true,
                inputGainDb = 2.0f,
                fallbackLoudnessGainMb = 200,
                eqBands = listOf(
                    EqBandSpec(cutoffFrequencyHz = 90f, gainDb = 0.0f),
                    EqBandSpec(cutoffFrequencyHz = 250f, gainDb = -0.8f),
                    EqBandSpec(cutoffFrequencyHz = 2_500f, gainDb = 2.2f),
                    EqBandSpec(cutoffFrequencyHz = 5_000f, gainDb = 1.5f),
                    EqBandSpec(cutoffFrequencyHz = 12_000f, gainDb = 0.4f)
                ),
                limiter = LimiterSpec(
                    enabled = true,
                    attackTimeMs = 2.0f,
                    releaseTimeMs = 60.0f,
                    ratio = 4.0f,
                    thresholdDb = -1.0f,
                    postGainDb = 0.0f
                )
            )
        }
    }
}

@Singleton
class AmpAudioEffectsController @Inject constructor() {

    private val lock = Any()
    private var attachedSessionId: Int = UNSET_SESSION_ID
    private var currentMode: AudioEnhancementMode = AudioEnhancementMode.DYNAMIC
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    fun attach(audioSessionId: Int, mode: AudioEnhancementMode) {
        synchronized(lock) {
            currentMode = mode
            if (audioSessionId <= UNSET_SESSION_ID) {
                return
            }
            if (attachedSessionId != audioSessionId) {
                releaseEffectsLocked()
                attachedSessionId = audioSessionId
            }
            applyCurrentModeLocked()
        }
    }

    fun updateMode(mode: AudioEnhancementMode) {
        synchronized(lock) {
            currentMode = mode
            if (attachedSessionId <= UNSET_SESSION_ID) {
                return
            }
            applyCurrentModeLocked()
        }
    }

    fun release() {
        synchronized(lock) {
            releaseEffectsLocked()
            attachedSessionId = UNSET_SESSION_ID
        }
    }

    private fun applyCurrentModeLocked() {
        val sessionId = attachedSessionId
        if (sessionId <= UNSET_SESSION_ID) return

        val spec = AudioEnhancementPresetSpec.forMode(currentMode)
        if (!spec.enabled) {
            disableEffectsLocked()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val applied = applyDynamicsProcessingLocked(sessionId, spec)
            if (applied) {
                releaseLoudnessEnhancerLocked()
                return
            }
        }

        applyLoudnessEnhancerFallbackLocked(sessionId, spec)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyDynamicsProcessingLocked(
        sessionId: Int,
        spec: AudioEnhancementPresetSpec
    ): Boolean {
        return runCatching {
            val dp = dynamicsProcessing ?: createDynamicsProcessing(sessionId).also {
                dynamicsProcessing = it
            }

            dp.setInputGainAllChannelsTo(spec.inputGainDb)

            val bandCount = AudioEnhancementPresetSpec.PRE_EQ_BAND_COUNT
            val preEq = DynamicsProcessing.Eq(true, spec.eqBands.isNotEmpty(), bandCount)
            for (index in 0 until bandCount) {
                val band = preEq.getBand(index)
                val bandSpec = spec.eqBands.getOrNull(index)
                if (bandSpec != null) {
                    band.isEnabled = true
                    band.cutoffFrequency = bandSpec.cutoffFrequencyHz
                    band.gain = bandSpec.gainDb
                } else {
                    band.isEnabled = false
                    band.gain = 0.0f
                }
            }
            dp.setPreEqAllChannelsTo(preEq)

            val limiter = DynamicsProcessing.Limiter(
                true,
                spec.limiter.enabled,
                0,
                spec.limiter.attackTimeMs,
                spec.limiter.releaseTimeMs,
                spec.limiter.ratio,
                spec.limiter.thresholdDb,
                spec.limiter.postGainDb
            )
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = true
            true
        }.getOrElse {
            releaseDynamicsProcessingLocked()
            false
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createDynamicsProcessing(sessionId: Int): DynamicsProcessing {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            CHANNEL_COUNT,
            true,
            AudioEnhancementPresetSpec.PRE_EQ_BAND_COUNT,
            false,
            0,
            false,
            0,
            true
        ).build()
        return DynamicsProcessing(0, sessionId, config)
    }

    private fun applyLoudnessEnhancerFallbackLocked(
        sessionId: Int,
        spec: AudioEnhancementPresetSpec
    ) {
        runCatching {
            val enhancer = loudnessEnhancer ?: LoudnessEnhancer(sessionId).also {
                loudnessEnhancer = it
            }
            enhancer.setTargetGain(spec.fallbackLoudnessGainMb)
            enhancer.enabled = spec.enabled
        }.onFailure {
            releaseLoudnessEnhancerLocked()
        }
    }

    private fun disableEffectsLocked() {
        runCatching { dynamicsProcessing?.enabled = false }
        runCatching { loudnessEnhancer?.enabled = false }
    }

    private fun releaseEffectsLocked() {
        releaseDynamicsProcessingLocked()
        releaseLoudnessEnhancerLocked()
    }

    private fun releaseDynamicsProcessingLocked() {
        runCatching { dynamicsProcessing?.enabled = false }
        runCatching { dynamicsProcessing?.release() }
        dynamicsProcessing = null
    }

    private fun releaseLoudnessEnhancerLocked() {
        runCatching { loudnessEnhancer?.enabled = false }
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
    }

    companion object {
        private const val UNSET_SESSION_ID = 0
        private const val CHANNEL_COUNT = 2
    }
}
