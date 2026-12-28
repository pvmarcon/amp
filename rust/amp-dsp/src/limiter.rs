//! Transparent true-peak soft-knee limiter (`SoftLimiter`).
//!
//! Combines a stereo-linked envelope follower (2 ms attack, 60 ms release),
//! a smooth quadratic soft-knee gain computer targeting `-0.5 dBFS` ceiling,
//! and a final C1 `tanh` safety saturator so output never exceeds `0.95`
//! even on sudden `+12 dB` transients.

const ATTACK_SECONDS: f32 = 0.002;
const RELEASE_SECONDS: f32 = 0.060;

/// Threshold in dBFS (`-1.0 dBFS` ≈ `0.89125`).
const THRESHOLD_DB: f32 = -1.0;
/// Target ceiling in dBFS (`-0.5 dBFS` ≈ `0.94406`).
const CEILING_DB: f32 = -0.5;
/// Soft-knee start (`-2.0 dBFS`) and end (`+1.0 dBFS`); midpoint equals `CEILING_DB`.
const KNEE_START_DB: f32 = -2.0;
const KNEE_END_DB: f32 = 1.0;
const KNEE_WIDTH_DB: f32 = KNEE_END_DB - KNEE_START_DB;

/// Linear threshold (`10^(-1/20)`).
const THRESHOLD_LIN: f32 = 0.891_250_9;
/// Hard safety asymptote strictly below `0.95` to guarantee zero digital clipping.
const SAFETY_CEILING: f32 = 0.948;

/// Stereo-linked soft-knee peak limiter with zero allocations in the audio path.
#[derive(Debug, Clone)]
pub struct SoftLimiter {
    attack_coeff: f32,
    release_coeff: f32,
    envelope: f32,
}

impl SoftLimiter {
    /// Creates a new `SoftLimiter` tuned for `sample_rate` Hz.
    pub fn new(sample_rate: u32) -> Self {
        let sr = (sample_rate.max(8_000)) as f32;
        let attack_coeff = (-1.0 / (ATTACK_SECONDS * sr)).exp();
        let release_coeff = (-1.0 / (RELEASE_SECONDS * sr)).exp();

        Self {
            attack_coeff,
            release_coeff,
            envelope: 0.0,
        }
    }

    /// Processes a single multi-channel interleaved frame in-place.
    #[inline]
    pub fn process_frame(&mut self, samples: &mut [f32]) {
        if samples.is_empty() {
            return;
        }

        // Compute linked frame peak across all channels to preserve stereo imaging.
        let mut peak = 0.0_f32;
        for sample in samples.iter_mut() {
            if !sample.is_finite() {
                *sample = 0.0;
            }
            let abs = sample.abs();
            if abs > peak {
                peak = abs;
            }
        }

        // Envelope follower with 2 ms attack and 60 ms release.
        let coeff = if peak > self.envelope {
            self.attack_coeff
        } else {
            self.release_coeff
        };
        self.envelope = coeff * self.envelope + (1.0 - coeff) * peak;

        // Avoid subnormal float drift during silence.
        if self.envelope < 1e-12 {
            self.envelope = 0.0;
        }

        let gain = compute_soft_knee_gain(self.envelope);

        for sample in samples.iter_mut() {
            *sample = soft_saturate(*sample * gain);
        }
    }

    /// Resets the envelope follower state.
    pub fn reset(&mut self) {
        self.envelope = 0.0;
    }
}

/// Computes linear gain reduction using a smooth C1 quadratic soft knee.
#[inline]
fn compute_soft_knee_gain(envelope: f32) -> f32 {
    if envelope <= 1e-9 {
        return 1.0;
    }

    let env_db = 20.0 * envelope.log10();
    if env_db <= KNEE_START_DB {
        return 1.0;
    }

    let out_db = if env_db >= KNEE_END_DB {
        CEILING_DB
    } else {
        let overshoot = env_db - KNEE_START_DB;
        env_db - (overshoot * overshoot) / (2.0 * KNEE_WIDTH_DB)
    };

    // Never boost above unity; only attenuate.
    let gain_db = (out_db - env_db).min(0.0);
    // Keep THRESHOLD_DB referenced as the nominal knee center invariant.
    let _ = THRESHOLD_DB;
    10.0_f32.powf(gain_db / 20.0)
}

/// Final C1 soft-saturation safety clamp.
///
/// Linear passthrough below `-1.0 dBFS`, smooth `tanh` compression asymptotically
/// approaching `SAFETY_CEILING` (`0.948 < 0.95`) above `-1.0 dBFS`.
#[inline]
fn soft_saturate(x: f32) -> f32 {
    if !x.is_finite() {
        return 0.0;
    }
    let abs_x = x.abs();
    if abs_x <= THRESHOLD_LIN {
        return x;
    }
    let headroom = SAFETY_CEILING - THRESHOLD_LIN;
    let excess = abs_x - THRESHOLD_LIN;
    let saturated = THRESHOLD_LIN + headroom * (excess / headroom).tanh();
    saturated.copysign(x)
}
