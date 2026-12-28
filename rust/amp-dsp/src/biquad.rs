//! Audio EQ Cookbook Biquad IIR filter with `f64` internal state per channel.
//!
//! Uses Direct Form II Transposed for minimal quantization noise and zero heap
//! allocations in the real-time audio callback.

use std::f64::consts::PI;

/// Maximum number of interleaved channels supported inline without allocation.
pub const MAX_CHANNELS: usize = 8;

#[derive(Debug, Clone, Copy, Default)]
struct ChannelState {
    z1: f64,
    z2: f64,
}

/// Second-order IIR biquad filter with normalized `f64` coefficients and per-channel state.
#[derive(Debug, Clone)]
pub struct BiquadFilter {
    b0: f64,
    b1: f64,
    b2: f64,
    a1: f64,
    a2: f64,
    states: [ChannelState; MAX_CHANNELS],
}

impl BiquadFilter {
    /// Identity (passthrough) filter with unity gain and zero phase shift.
    pub fn identity() -> Self {
        Self {
            b0: 1.0,
            b1: 0.0,
            b2: 0.0,
            a1: 0.0,
            a2: 0.0,
            states: [ChannelState::default(); MAX_CHANNELS],
        }
    }

    /// Creates a peaking EQ biquad filter (RBJ Audio EQ Cookbook).
    pub fn new_peaking(sample_rate: f64, freq_hz: f64, q: f64, gain_db: f64) -> Self {
        let Some((w0, a, q_safe)) = validate_params(sample_rate, freq_hz, q, gain_db) else {
            return Self::identity();
        };

        let cos_w0 = w0.cos();
        let sin_w0 = w0.sin();
        let alpha = sin_w0 / (2.0 * q_safe);

        let b0 = 1.0 + alpha * a;
        let b1 = -2.0 * cos_w0;
        let b2 = 1.0 - alpha * a;
        let a0 = 1.0 + alpha / a;
        let a1 = -2.0 * cos_w0;
        let a2 = 1.0 - alpha / a;

        Self::from_raw(b0, b1, b2, a0, a1, a2)
    }

    /// Creates a low-shelf EQ biquad filter (RBJ Audio EQ Cookbook, Q formulation).
    pub fn new_low_shelf(sample_rate: f64, freq_hz: f64, q: f64, gain_db: f64) -> Self {
        let Some((w0, a, q_safe)) = validate_params(sample_rate, freq_hz, q, gain_db) else {
            return Self::identity();
        };

        let cos_w0 = w0.cos();
        let sin_w0 = w0.sin();
        let alpha = sin_w0 / (2.0 * q_safe);
        let two_sqrt_a_alpha = 2.0 * a.sqrt() * alpha;

        let b0 = a * ((a + 1.0) - (a - 1.0) * cos_w0 + two_sqrt_a_alpha);
        let b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cos_w0);
        let b2 = a * ((a + 1.0) - (a - 1.0) * cos_w0 - two_sqrt_a_alpha);
        let a0 = (a + 1.0) + (a - 1.0) * cos_w0 + two_sqrt_a_alpha;
        let a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cos_w0);
        let a2 = (a + 1.0) + (a - 1.0) * cos_w0 - two_sqrt_a_alpha;

        Self::from_raw(b0, b1, b2, a0, a1, a2)
    }

    /// Creates a high-shelf EQ biquad filter (RBJ Audio EQ Cookbook, Q formulation).
    pub fn new_high_shelf(sample_rate: f64, freq_hz: f64, q: f64, gain_db: f64) -> Self {
        let Some((w0, a, q_safe)) = validate_params(sample_rate, freq_hz, q, gain_db) else {
            return Self::identity();
        };

        let cos_w0 = w0.cos();
        let sin_w0 = w0.sin();
        let alpha = sin_w0 / (2.0 * q_safe);
        let two_sqrt_a_alpha = 2.0 * a.sqrt() * alpha;

        let b0 = a * ((a + 1.0) + (a - 1.0) * cos_w0 + two_sqrt_a_alpha);
        let b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cos_w0);
        let b2 = a * ((a + 1.0) + (a - 1.0) * cos_w0 - two_sqrt_a_alpha);
        let a0 = (a + 1.0) - (a - 1.0) * cos_w0 + two_sqrt_a_alpha;
        let a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cos_w0);
        let a2 = (a + 1.0) - (a - 1.0) * cos_w0 - two_sqrt_a_alpha;

        Self::from_raw(b0, b1, b2, a0, a1, a2)
    }

    /// Processes a single `f32` sample for the given channel index using Direct Form II Transposed.
    #[inline]
    pub fn process_sample(&mut self, channel: usize, input: f32) -> f32 {
        let Some(state) = self.states.get_mut(channel) else {
            return input;
        };

        let x = if input.is_finite() { input as f64 } else { 0.0 };
        let y = self.b0 * x + state.z1;
        state.z1 = self.b1 * x - self.a1 * y + state.z2;
        state.z2 = self.b2 * x - self.a2 * y;

        // Prevent denormals from degrading CPU performance on silent passages.
        if state.z1.abs() < 1e-30 {
            state.z1 = 0.0;
        }
        if state.z2.abs() < 1e-30 {
            state.z2 = 0.0;
        }

        y as f32
    }

    /// Clears all internal delay-line states across every channel.
    pub fn reset(&mut self) {
        self.states = [ChannelState::default(); MAX_CHANNELS];
    }

    fn from_raw(b0: f64, b1: f64, b2: f64, a0: f64, a1: f64, a2: f64) -> Self {
        if !a0.is_finite() || a0.abs() < 1e-12 {
            return Self::identity();
        }
        let inv_a0 = 1.0 / a0;
        Self {
            b0: b0 * inv_a0,
            b1: b1 * inv_a0,
            b2: b2 * inv_a0,
            a1: a1 * inv_a0,
            a2: a2 * inv_a0,
            states: [ChannelState::default(); MAX_CHANNELS],
        }
    }
}

fn validate_params(sample_rate: f64, freq_hz: f64, q: f64, gain_db: f64) -> Option<(f64, f64, f64)> {
    if !sample_rate.is_finite() || sample_rate <= 0.0 {
        return None;
    }
    if !freq_hz.is_finite() || !q.is_finite() || !gain_db.is_finite() {
        return None;
    }

    let nyquist_margin = sample_rate * 0.49;
    let clamped_freq = freq_hz.clamp(10.0, nyquist_margin.max(10.0));
    let q_safe = q.max(0.05);
    let w0 = 2.0 * PI * clamped_freq / sample_rate;
    let a = 10.0_f64.powf(gain_db / 40.0);

    Some((w0, a, q_safe))
}
