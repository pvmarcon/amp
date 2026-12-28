package com.pvmarcon.amp.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.pvmarcon.amp.domain.model.AudioEnhancementMode
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Media3 [BaseAudioProcessor] backed by the native Rust 32-bit float DSP engine.
 *
 * When [RustDspNative.isAvailable] is false (or input PCM is not 32-bit float),
 * [onConfigure] returns [AudioFormat.NOT_SET] for zero-overhead passthrough.
 */
@Singleton
@OptIn(UnstableApi::class)
class RustDspAudioProcessor @Inject constructor() : BaseAudioProcessor() {

    private val lock = Any()
    private var nativeHandle: Long = 0L
    private var currentMode: AudioEnhancementMode = AudioEnhancementMode.DYNAMIC
    private var currentExtraGainDb: Float = 0f

    fun updateConfig(mode: AudioEnhancementMode, extraGainDb: Float = 0f) {
        synchronized(lock) {
            currentMode = mode
            currentExtraGainDb = extraGainDb
            val handle = nativeHandle
            if (handle != 0L && RustDspNative.isAvailable) {
                RustDspNative.nativeUpdateConfig(handle, mode.ordinal, extraGainDb)
            }
        }
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        synchronized(lock) {
            destroyHandleLocked()

            if (!RustDspNative.isAvailable) {
                return AudioFormat.NOT_SET
            }
            if (inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT ||
                inputAudioFormat.sampleRate <= 0 ||
                inputAudioFormat.channelCount <= 0
            ) {
                return AudioFormat.NOT_SET
            }

            val handle = RustDspNative.nativeCreate(
                sampleRate = inputAudioFormat.sampleRate,
                channels = inputAudioFormat.channelCount
            )
            if (handle == 0L) {
                return AudioFormat.NOT_SET
            }

            nativeHandle = handle
            RustDspNative.nativeUpdateConfig(handle, currentMode.ordinal, currentExtraGainDb)
            return inputAudioFormat
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val outBuffer = replaceOutputBuffer(remaining)
        outBuffer.put(inputBuffer)
        outBuffer.flip()

        val numSamples = remaining / Float.SIZE_BYTES
        if (numSamples <= 0) return

        synchronized(lock) {
            val handle = nativeHandle
            if (handle != 0L && RustDspNative.isAvailable) {
                RustDspNative.nativeProcessFloatBuffer(handle, outBuffer, numSamples)
            }
        }
    }

    override fun onFlush() {
        synchronized(lock) {
            val handle = nativeHandle
            if (handle != 0L && RustDspNative.isAvailable) {
                RustDspNative.nativeReset(handle)
            }
        }
    }

    override fun onReset() {
        synchronized(lock) {
            destroyHandleLocked()
        }
    }

    private fun destroyHandleLocked() {
        val handle = nativeHandle
        if (handle != 0L) {
            nativeHandle = 0L
            if (RustDspNative.isAvailable) {
                RustDspNative.nativeDestroy(handle)
            }
        }
    }
}
