//! JNI bridge for `com.pvmarcon.amp.player.RustDspNative`.
//!
//! All entry points validate handles, buffer bounds, alignment, and parameters
//! without panicking or heap-allocating on the real-time audio path.

use std::mem::{align_of, size_of};
use std::slice;

use jni::objects::{JByteBuffer, JClass};
use jni::sys::{jfloat, jint, jlong};
use jni::JNIEnv;

use crate::biquad::MAX_CHANNELS;
use crate::engine::{DspEngine, DspMode};

const MIN_SAMPLE_RATE: jint = 8_000;
const MAX_SAMPLE_RATE: jint = 384_000;

/// Allocates a new native `DspEngine` and returns its opaque handle, or `0` on invalid args.
#[no_mangle]
pub extern "system" fn Java_com_pvmarcon_amp_player_RustDspNative_nativeCreate(
    _env: JNIEnv,
    _class: JClass,
    sample_rate: jint,
    channels: jint,
) -> jlong {
    if !(MIN_SAMPLE_RATE..=MAX_SAMPLE_RATE).contains(&sample_rate) {
        return 0;
    }
    if channels < 1 || (channels as usize) > MAX_CHANNELS {
        return 0;
    }

    let engine = Box::new(DspEngine::new(sample_rate as u32, channels as usize));
    Box::into_raw(engine) as jlong
}

/// Updates DSP mode and extra gain for an existing `DspEngine` handle.
#[no_mangle]
pub extern "system" fn Java_com_pvmarcon_amp_player_RustDspNative_nativeUpdateConfig(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    mode_ordinal: jint,
    extra_gain_db: jfloat,
) {
    let Some(engine) = (unsafe { handle_to_engine_mut(handle) }) else {
        return;
    };

    engine.update_config(DspMode::from_ordinal(mode_ordinal), extra_gain_db);
}

/// Processes `num_samples` interleaved 32-bit float samples directly in a JVM direct `ByteBuffer`.
#[no_mangle]
pub extern "system" fn Java_com_pvmarcon_amp_player_RustDspNative_nativeProcessFloatBuffer(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    buffer: JByteBuffer,
    num_samples: jint,
) {
    if num_samples <= 0 {
        return;
    }
    let Some(engine) = (unsafe { handle_to_engine_mut(handle) }) else {
        return;
    };

    let Ok(ptr) = env.get_direct_buffer_address(&buffer) else {
        return;
    };
    if ptr.is_null() {
        return;
    }

    let Ok(capacity) = env.get_direct_buffer_capacity(&buffer) else {
        return;
    };

    let sample_count = num_samples as usize;
    let Some(required_bytes) = sample_count.checked_mul(size_of::<f32>()) else {
        return;
    };
    if required_bytes > capacity {
        return;
    }

    // Ensure the direct buffer base pointer is 4-byte aligned for `f32` access.
    if ptr.align_offset(align_of::<f32>()) != 0 {
        return;
    }

    // SAFETY: `ptr` is non-null, 4-byte aligned, points to a JVM direct ByteBuffer
    // of at least `sample_count * 4` bytes, and is exclusively mutated during this JNI call.
    let samples = unsafe { slice::from_raw_parts_mut(ptr as *mut f32, sample_count) };
    engine.process_interleaved_f32(samples);
}

/// Clears internal filter and limiter state for an existing `DspEngine` handle.
#[no_mangle]
pub extern "system" fn Java_com_pvmarcon_amp_player_RustDspNative_nativeReset(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    let Some(engine) = (unsafe { handle_to_engine_mut(handle) }) else {
        return;
    };

    engine.reset();
}

/// Destroys a native `DspEngine` handle previously allocated by `nativeCreate`.
#[no_mangle]
pub extern "system" fn Java_com_pvmarcon_amp_player_RustDspNative_nativeDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle == 0 {
        return;
    }

    // SAFETY: Caller guarantees `handle` was returned by `nativeCreate` and is destroyed once.
    unsafe {
        drop(Box::from_raw(handle as *mut DspEngine));
    }
}

/// Converts an opaque `jlong` handle into a mutable reference, returning `None` for `0`.
///
/// # Safety
/// The caller must ensure `handle` is either `0` or a valid pointer produced by `nativeCreate`
/// that is not concurrently accessed from another thread.
#[inline]
unsafe fn handle_to_engine_mut<'a>(handle: jlong) -> Option<&'a mut DspEngine> {
    if handle == 0 {
        return None;
    }
    (handle as *mut DspEngine).as_mut()
}
