//! Core real-time 32-bit float DSP engine (`DspEngine`) and operating modes (`DspMode`).

use crate::biquad::{BiquadFilter, MAX_CHANNELS};
use crate::limiter::SoftLimiter;

const EXTRA_GAIN_MIN_DB: f32 = -18.0;
const EXTRA_GAIN_MAX_DB: f32 = 12.0;

const DYNAMIC_PREGAIN_DB: f32 = 2.5;
const VOCAL_PREGAIN_DB: f32 = 2.0;

/// Selectable DSP sound-shaping profiles.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(i32)]
pub enum DspMode {
    /// Transparent passthrough when `extra_gain_db` is ~0 dB.
    Natural = 0,
    /// Perceived clarity and loudness profile (+2.5 dB + 5-band clarity EQ + SoftLimiter).
    Dynamic = 1,
    /// Speech/vocal presence profile (+2.0 dB + 5-band vocal EQ + SoftLimiter).
    VocalClarity = 2,
}

impl DspMode {
    /// Converts a JNI integer ordinal into a `DspMode`, defaulting to `Natural`.
    #[inline]
    pub fn from_ordinal(ordinal: i32) -> Self {
        match ordinal {
            1 => Self::Dynamic,
            2 => Self::VocalClarity,
            _ => Self::Natural,
        }
    }
}

/// Real-time interleaved 32-bit float DSP processor.
///
/// All filter banks are pre-allocated at construction so `update_config` and
/// `process_interleaved_f32` perform zero heap allocations.
pub struct DspEngine {
    channels: usize,
    mode: DspMode,
    extra_gain_db: f32,
    input_gain_lin: f32,
    dynamic_eq: [BiquadFilter; 5],
    vocal_eq: [BiquadFilter; 5],
    limiter: SoftLimiter,
}

impl DspEngine {
    /// Creates a new `DspEngine` configured for `sample_rate` Hz and `channels` interleaved channels.
    pub fn new(sample_rate: u32, channels: usize) -> Self {
        let safe_sr = sample_rate.clamp(8_000, 384_000);
        let safe_channels = channels.clamp(1, MAX_CHANNELS);
        let sr_f64 = safe_sr as f64;

        let dynamic_eq = [
            BiquadFilter::new_low_shelf(sr_f64, 90.0, 0.707, 1.0),
            BiquadFilter::new_peaking(sr_f64, 320.0, 1.0, -0.4),
            BiquadFilter::new_peaking(sr_f64, 2_500.0, 1.0, 0.6),
            BiquadFilter::new_peaking(sr_f64, 6_000.0, 1.0, 1.5),
            BiquadFilter::new_high_shelf(sr_f64, 12_000.0, 0.707, 1.2),
        ];

        let vocal_eq = [
            BiquadFilter::new_low_shelf(sr_f64, 80.0, 0.707, 0.4),
            BiquadFilter::new_peaking(sr_f64, 250.0, 1.0, -0.8),
            BiquadFilter::new_peaking(sr_f64, 2_500.0, 1.1, 2.2),
            BiquadFilter::new_peaking(sr_f64, 5_000.0, 1.2, 1.5),
            BiquadFilter::new_high_shelf(sr_f64, 10_000.0, 0.707, 0.8),
        ];

        Self {
            channels: safe_channels,
            mode: DspMode::Natural,
            extra_gain_db: 0.0,
            input_gain_lin: 1.0,
            dynamic_eq,
            vocal_eq,
            limiter: SoftLimiter::new(safe_sr),
        }
    }

    /// Updates the active mode and extra gain (clamped to `-18.0..=12.0` dB).
    pub fn update_config(&mut self, mode: DspMode, extra_gain_db: f32) {
        let clamped_extra = if extra_gain_db.is_finite() {
            extra_gain_db.clamp(EXTRA_GAIN_MIN_DB, EXTRA_GAIN_MAX_DB)
        } else {
            0.0
        };

        let mode_pregain_db = match mode {
            DspMode::Natural => 0.0,
            DspMode::Dynamic => DYNAMIC_PREGAIN_DB,
            DspMode::VocalClarity => VOCAL_PREGAIN_DB,
        };

        self.mode = mode;
        self.extra_gain_db = clamped_extra;
        self.input_gain_lin = db_to_linear(mode_pregain_db + clamped_extra);
    }

    /// Processes interleaved `f32` audio samples in-place.
    pub fn process_interleaved_f32(&mut self, samples: &mut [f32]) {
        if samples.is_empty() {
            return;
        }

        // Zero-cost exact bit-for-bit passthrough in Natural mode with ~0 dB gain.
        if self.mode == DspMode::Natural && self.extra_gain_db.abs() < 0.01 {
            return;
        }

        let gain = self.input_gain_lin;

        match self.mode {
            DspMode::Natural => {
                for frame in samples.chunks_exact_mut(self.channels) {
                    for sample in frame.iter_mut() {
                        *sample *= gain;
                    }
                    self.limiter.process_frame(frame);
                }
            }
            DspMode::Dynamic => {
                for frame in samples.chunks_exact_mut(self.channels) {
                    for (ch, sample) in frame.iter_mut().enumerate() {
                        let mut s = *sample * gain;
                        for band in self.dynamic_eq.iter_mut() {
                            s = band.process_sample(ch, s);
                        }
                        *sample = s;
                    }
                    self.limiter.process_frame(frame);
                }
            }
            DspMode::VocalClarity => {
                for frame in samples.chunks_exact_mut(self.channels) {
                    for (ch, sample) in frame.iter_mut().enumerate() {
                        let mut s = *sample * gain;
                        for band in self.vocal_eq.iter_mut() {
                            s = band.process_sample(ch, s);
                        }
                        *sample = s;
                    }
                    self.limiter.process_frame(frame);
                }
            }
        }
    }

    /// Resets all biquad filter states and the limiter envelope.
    pub fn reset(&mut self) {
        for band in self.dynamic_eq.iter_mut() {
            band.reset();
        }
        for band in self.vocal_eq.iter_mut() {
            band.reset();
        }
        self.limiter.reset();
    }
}

#[inline]
fn db_to_linear(db: f32) -> f32 {
    10.0_f32.powf(db / 20.0)
}
