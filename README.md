# amp — Native Android Music Client for Navidrome & OpenSubsonic

[![Latest Release](https://img.shields.io/github/v/release/pvmarcon/amp?style=flat-square&color=FA2D48)](https://github.com/pvmarcon/amp/releases/latest)
[![CI](https://img.shields.io/github/actions/workflow/status/pvmarcon/amp/ci.yml?branch=main&style=flat-square&label=CI)](https://github.com/pvmarcon/amp/actions/workflows/ci.yml)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/pvmarcon/amp/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Rust DSP](https://img.shields.io/badge/Rust-Audio%20DSP%20JNI-DEA584?style=flat-square&logo=rust&logoColor=black)](rust/amp-dsp)

**amp** is a free, open-source, native **Android music player for Navidrome and OpenSubsonic / Subsonic** self-hosted servers, built with **Kotlin, Jetpack Compose, AndroidX Media3 (ExoPlayer), and a Rust 32-bit float audio DSP core**.

Designed with a **Dark-First, Apple Music & Feishin-inspired interface**, `amp` is a modern open-source alternative to **Symfonium**, **Tempo**, and **DSub** — combining dynamic album-art theming (`DynamicAlbumTheme`), true gapless playback, offline downloads, network-aware transcoding, Android Auto, synced LRC lyrics via LRCLIB, a local Taste Graph recommendation engine, and built-in **Soulseek (`slskd`)** discovery.

---

## Key Features at a Glance

| Category | Capabilities |
| :--- | :--- |
| **Audio Engine & Playback** | True gapless playback (lookahead + 4 MB next-track preloader), **Rust 32-bit float DSP** (Dynamic / Studio Clarity / Loudness modes), ReplayGain (`-14 LUFS`), Crossfade (`0–10s`), Sleep Timer, persistent playback session across restarts |
| **Offline & Transcoding** | Background offline downloads via WorkManager + Room, separate Wi-Fi / Cellular / Download transcoding profiles (`RAW`/`FLAC`, `OPUS`, `MP3`), Offline-Only mode |
| **Server & Connectivity** | **Navidrome** (including `0.6x` multi-library resilience & automatic fallback), **OpenSubsonic** & Subsonic API, **Local + External URL auto-switch** (LAN Wi-Fi vs. remote domain) |
| **UI, Gestures & Theming** | Dark-First OLED canvas (`#000000`), WCAG `>= 4.5:1` **Dynamic Album Theme**, swipe/double-tap/long-press gestures across Now Playing, Mini-Player, Lists, Queue, and Bottom Bar re-tap scroll-to-top |
| **Lyrics & Sharing** | Time-synced **LRC lyrics** (server + cached **LRCLIB** fallback) in a Spotify-style inline expandable card with smooth transitions; clean **Share Cards** (Instagram Stories, WhatsApp, system share) with optional Navidrome `createShare` link |
| **Discovery & Soulseek** | Editorial Home screen, **local Taste Graph** mixes, external artist/album recommendations (Deezer / Last.fm), and native **Soulseek (`slskd`)** search with FLAC quality filtering and one-tap downloads |
| **Car & Ecosystem** | **Android Auto** (`MediaLibraryService` browse tree for Home, Albums, Playlists), built-in **Demo Mode** (no server required), and **in-app GitHub Releases updater** with SHA-256 verification |

---

## Why amp? (Comparison with Other Navidrome Android Clients)

If you are looking for a **Navidrome client for Android**, here is how `amp` positions itself:

- **Inspired by Feishin & Apple Music:** Clean typography, full-bleed high-resolution album artwork (`1000px` hero tier with resolution-scoped Coil 3 caching), ambient dynamic gradients, and tactile gesture navigation.
- **Open-source alternative to Symfonium:** Delivers flagship features — offline caching, transcoding profiles, ReplayGain, Android Auto, gapless audio, local/external server auto-switch, and synced lyrics — in a transparent, open-source Kotlin codebase.
- **Built-in Soulseek (`slskd`) & Taste Graph:** Go beyond passive library playback by discovering related albums and sending lossless (`FLAC`) downloads directly to your self-hosted `slskd` instance from inside the app.
- **Resilient with Navidrome `0.6x`:** Automatically detects and recovers from Navidrome `0.6x` multi-library API quirks (`getMusicFolders` empty / `code 70` on `getArtists`) with `getAlbumList2` / `search3` fallbacks and actionable diagnostics.
- **Try immediately with Demo Mode:** Explore the entire UI, playback, dynamic themes, lyrics, and discovery flows without configuring a server first.

---

## Supported Servers & Standards

- **Navidrome** (recommended, including `0.6x` multi-library instances and `createShare.view`)
- **OpenSubsonic** compliant servers (e.g., **Gonic**, **LMS**, **Airsonic-Advanced**)
- **Subsonic API** (`1.16.1` token + salt authentication)
- **slskd** (optional — for in-app Soulseek album search and FLAC download queuing)
- **LRCLIB** (optional/automatic — free, open-source synced lyrics fallback with local caching)

---

## Installation & Updates

1. Download the latest signed APK from [**GitHub Releases**](https://github.com/pvmarcon/amp/releases/latest).
2. Install the APK on any device running **Android 8.0 (API 26) or higher**.
3. Open **amp** and either:
   - Enter your **Navidrome / OpenSubsonic** server URL, username, and password (optionally add a **Local LAN URL** for automatic Wi-Fi switching), or
   - Tap **Demo Mode** to explore the app immediately without a server.
4. Future releases are delivered automatically via the **built-in in-app updater** (with SHA-256 verification and seamless upgrade-in-place signing).

---

## Architecture & Tech Stack

`amp` follows clean **Unidirectional Data Flow (UDF)** with strict layer separation between `ui`, `domain`, `data`, and `player`:

- **Language & UI:** Kotlin `2.1`, Jetpack Compose (Material 3, Strong Skipping Mode), Navigation Compose
- **Audio & Media:** AndroidX Media3 `1.5.1` (`ExoPlayer`, `MediaLibraryService` for Android Auto, OkHttp DataSource)
- **Native DSP Core:** Rust crate ([`rust/amp-dsp`](rust/amp-dsp)) compiled via `cargo-ndk` to JNI (`arm64-v8a`, `armeabi-v7a`, `x86_64`) for real-time 32-bit float audio processing
- **Networking & Storage:** Retrofit `2.11`, OkHttp `4.12`, `kotlinx.serialization`, Room `2.6`, Preferences DataStore, WorkManager `2.10`
- **Images & Theming:** Coil `3.0` (150 MB disk cache, resolution-tiered keys), AndroidX Palette (`Dispatchers.Default`, WCAG `>= 4.5:1` contrast clamping)
- **Dependency Injection:** Dagger Hilt `2.54` + KSP

For full visual system specifications, accessibility standards, and copywriting guidelines, see [`DESIGN.md`](DESIGN.md). For engineering architecture rules and AI-assisted development workflows, see [`AGENTS.md`](AGENTS.md).

---

## Building from Source

### Prerequisites
- **JDK 17+** (JDK 21 recommended)
- **Android SDK** (`compileSdk 35`, `minSdk 26`)
- *(Optional, only when modifying the Rust DSP crate)* **Rust toolchain** + `cargo-ndk` + Android NDK

### Build & Test Commands

```bash
# Run all JVM unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

```bash
# Optional: rebuild native Rust DSP libraries (.so)
cd rust/amp-dsp
cargo ndk -t armeabi-v7a -t arm64-v8a -t x86_64 -o ../../app/src/main/jniLibs build --release
```

---

## Frequently Asked Questions (FAQ)

### What is `amp`?
`amp` is an open-source native Android music client for **Navidrome** and **OpenSubsonic** servers, featuring a Feishin/Apple Music-inspired dark UI, Rust audio DSP, offline downloads, Android Auto, synced LRC lyrics, and Soulseek (`slskd`) integration.

### Does `amp` support offline playback and transcoding?
Yes. You can download albums, playlists, or individual tracks for offline playback using WorkManager and Room, and configure independent transcoding profiles (`RAW`/`FLAC`, `OPUS`, `MP3`, max bitrate) for Wi-Fi, Cellular, and Downloads.

### Does `amp` work with Android Auto?
Yes. `amp` implements AndroidX Media3 `MediaLibraryService`, exposing your Home, Albums, and Playlists directly on Android Auto head units.

### Can `amp` switch between my local home IP and my external domain automatically?
Yes. You can configure both an external URL (e.g., `https://music.yourdomain.com`) and a local LAN URL (e.g., `http://192.168.1.50:4533`), and `amp` switches transparently when you connect to your home Wi-Fi.

### How does the Soulseek (`slskd`) integration work?
In Settings, connect your self-hosted `slskd` instance URL and API key. From the **Discover** tab, you can search albums grouped cleanly by release, filter by lossless quality (`FLAC`), and trigger downloads directly to your server — including one-tap searches from personalized recommendations.

### Does `amp` remember what I was listening to if I close the app?
Yes. `amp` persists your active queue, current track, playback position, shuffle, and repeat state locally so the last played song is restored in the floating Mini-Player on reopen.

---

## Resumo em Português (PT-BR)

O **amp** é um cliente Android nativo e open-source em **Kotlin + Jetpack Compose** para servidores **Navidrome** e **OpenSubsonic**. Inspirado no **Feishin** e no **Apple Music**, traz estética *Dark-First* com tema dinâmico pela capa do álbum, áudio *gapless* com núcleo **DSP em Rust**, downloads offline, transcodificação separada para Wi-Fi e dados móveis, troca automática entre URL local e externa, **Android Auto**, letras sincronizadas (**LRCLIB**), recomendações com **Taste Graph** local, integração nativa com **Soulseek (`slskd`)** e atualizações automáticas direto pelo app via GitHub Releases.

Baixe o APK mais recente na aba [**Releases**](https://github.com/pvmarcon/amp/releases/latest) ou teste imediatamente usando o **Modo Demo** embutido.
