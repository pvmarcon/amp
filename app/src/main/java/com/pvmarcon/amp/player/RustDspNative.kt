package com.pvmarcon.amp.player

import java.nio.ByteBuffer

/**
 * JNI bridge to the native Rust audio DSP library (`libamp_dsp.so`).
 *
 * Gracefully degrades to [isAvailable] == false when running on JVM unit tests or
 * non-NDK local builds so callers fall back to passthrough / platform audio effects.
 */
object RustDspNative {

    val isAvailable: Boolean = try {
        System.loadLibrary("amp_dsp")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    @JvmStatic
    external fun nativeCreate(sampleRate: Int, channels: Int): Long

    @JvmStatic
    external fun nativeUpdateConfig(handle: Long, modeOrdinal: Int, extraGainDb: Float)

    @JvmStatic
    external fun nativeProcessFloatBuffer(handle: Long, buffer: ByteBuffer, numSamples: Int)

    @JvmStatic
    external fun nativeReset(handle: Long)

    @JvmStatic
    external fun nativeDestroy(handle: Long)
}
