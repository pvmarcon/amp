//! Real-time 32-bit float audio DSP crate for `amp`.

pub mod biquad;
pub mod engine;
pub mod jni_bridge;
pub mod limiter;

#[cfg(test)]
mod tests {
    use std::f32::consts::PI;

    use crate::engine::{DspEngine, DspMode};
    use crate::limiter::SoftLimiter;

    fn generate_stereo_sine(sample_rate: u32, freq_hz: f32, amplitude: f32, frames: usize) -> Vec<f32> {
        let mut buf = Vec::with_capacity(frames * 2);
        for i in 0..frames {
            let phase = 2.0 * PI * freq_hz * (i as f32) / (sample_rate as f32);
            let s = phase.sin() * amplitude;
            buf.push(s);
            buf.push(s);
        }
        buf
    }

    fn rms(samples: &[f32]) -> f32 {
        let sum_sq: f64 = samples.iter().map(|&s| (s as f64) * (s as f64)).sum();
        (sum_sq / samples.len().max(1) as f64).sqrt() as f32
    }

    #[test]
    fn natural_mode_zero_db_is_bit_for_bit_passthrough() {
        let mut engine = DspEngine::new(48_000, 2);
        engine.update_config(DspMode::Natural, 0.0);

        let original = generate_stereo_sine(48_000, 1_000.0, 0.5, 1_024);
        let mut processed = original.clone();

        engine.process_interleaved_f32(&mut processed);

        for (a, b) in original.iter().zip(processed.iter()) {
            assert_eq!(a.to_bits(), b.to_bits(), "Expected exact bit-for-bit passthrough");
        }
    }

    #[test]
    fn dynamic_mode_increases_rms_loudness_without_clipping() {
        let mut engine = DspEngine::new(48_000, 2);
        engine.update_config(DspMode::Dynamic, 0.0);

        // -12 dBFS sine wave (~0.2512 amplitude)
        let amp = 10.0_f32.powf(-12.0 / 20.0);
        let input = generate_stereo_sine(48_000, 1_000.0, amp, 4_800);
        let mut output = input.clone();

        engine.process_interleaved_f32(&mut output);

        let in_rms = rms(&input);
        let out_rms = rms(&output);
        let peak = output.iter().fold(0.0_f32, |acc, &s| acc.max(s.abs()));

        assert!(
            out_rms > in_rms * 1.2,
            "Expected Dynamic mode to boost RMS loudness: in={in_rms}, out={out_rms}"
        );
        assert!(peak <= 0.95, "Expected no clipping, got peak={peak}");
    }

    #[test]
    fn soft_limiter_clamps_plus_12db_peaks_within_safe_bounds() {
        let mut limiter = SoftLimiter::new(48_000);
        // +12 dBFS input (amplitude 4.0)
        let mut samples = generate_stereo_sine(48_000, 440.0, 4.0, 4_800);

        for frame in samples.chunks_exact_mut(2) {
            limiter.process_frame(frame);
        }

        let max_abs = samples.iter().fold(0.0_f32, |acc, &s| acc.max(s.abs()));
        assert!(
            max_abs <= 0.96 && max_abs <= 0.95,
            "Expected limiter to clamp +12 dB sine strictly within [-0.95, 0.95], got {max_abs}"
        );
        assert!(samples.iter().all(|s| s.is_finite()), "Expected all samples to be finite");
    }

    #[test]
    fn vocal_clarity_boosts_2500hz_relative_to_250hz() {
        let sample_rate = 48_000;
        let frames = 8_000;
        let settle_offset = 2_000 * 2; // Skip initial filter transient

        let mut engine_low = DspEngine::new(sample_rate, 2);
        engine_low.update_config(DspMode::VocalClarity, 0.0);
        let mut sig_250 = generate_stereo_sine(sample_rate, 250.0, 0.2, frames);
        engine_low.process_interleaved_f32(&mut sig_250);
        let rms_250 = rms(&sig_250[settle_offset..]);

        let mut engine_vocal = DspEngine::new(sample_rate, 2);
        engine_vocal.update_config(DspMode::VocalClarity, 0.0);
        let mut sig_2500 = generate_stereo_sine(sample_rate, 2_500.0, 0.2, frames);
        engine_vocal.process_interleaved_f32(&mut sig_2500);
        let rms_2500 = rms(&sig_2500[settle_offset..]);

        let ratio_db = 20.0 * (rms_2500 / rms_250).log10();
        assert!(
            ratio_db > 2.0,
            "Expected VocalClarity to boost 2.5 kHz relative to 250 Hz by > 2 dB, got {ratio_db:.2} dB"
        );
    }

    #[test]
    fn supports_44100_48000_and_96000_hz_without_nan_or_inf() {
        for &sr in &[44_100_u32, 48_000, 96_000] {
            for mode in [DspMode::Natural, DspMode::Dynamic, DspMode::VocalClarity] {
                let mut engine = DspEngine::new(sr, 2);
                engine.update_config(mode, 6.0);

                let mut buf = generate_stereo_sine(sr, 1_500.0, 0.8, 2_048);
                engine.process_interleaved_f32(&mut buf);

                assert!(
                    buf.iter().all(|s| s.is_finite()),
                    "Non-finite output detected at sr={sr}, mode={mode:?}"
                );
                let peak = buf.iter().fold(0.0_f32, |acc, &s| acc.max(s.abs()));
                assert!(
                    peak <= 0.96,
                    "Output exceeded safety ceiling at sr={sr}, mode={mode:?}: peak={peak}"
                );
            }
        }
    }

    #[test]
    fn reset_clears_filter_and_envelope_state() {
        let mut engine = DspEngine::new(48_000, 2);
        engine.update_config(DspMode::Dynamic, 6.0);

        // Excite filters and limiter envelope with a loud signal.
        let mut loud = generate_stereo_sine(48_000, 1_000.0, 2.0, 2_048);
        engine.process_interleaved_f32(&mut loud);

        // Reset state and feed pure silence: output must be identically zero.
        engine.reset();
        let mut silence = vec![0.0_f32; 512];
        engine.process_interleaved_f32(&mut silence);

        assert!(
            silence.iter().all(|&s| s == 0.0),
            "Expected pure silence after reset(), found residual tail"
        );
    }

    #[test]
    fn mode_from_ordinal_maps_known_and_unknown_values() {
        assert_eq!(DspMode::from_ordinal(0), DspMode::Natural);
        assert_eq!(DspMode::from_ordinal(1), DspMode::Dynamic);
        assert_eq!(DspMode::from_ordinal(2), DspMode::VocalClarity);
        assert_eq!(DspMode::from_ordinal(-1), DspMode::Natural);
        assert_eq!(DspMode::from_ordinal(99), DspMode::Natural);
    }
}
