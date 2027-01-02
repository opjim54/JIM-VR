# JIM-VR (v2.0.0) — Clean-Slate Android Spatial XR Platform

**JIM-VR** transforms everyday Android smartphones (Android 7.0 – Android 16+, API 24–36) into a smooth, photorealistic, beginner-friendly Spatial XR/VR platform — complete with **26 animated 360° photorealistic environments**, a **giant-screen VR Cinema Theater**, **16 distinct playable VR Arcade games**, a **Floating Spatial Window Manager**, **Phone App Ecosystem + Phone Link**, **Android 14/15-compliant VR Recording**, **full English ↔ বাংলা localization**, and a dedicated offline searchable **27-guide USER MANUAL**.

## Key Features

- **Photorealistic 360° Places (26 Worlds):** 20 real photographed CC0 HDRI panoramas (Poly Haven) + 6 bespoke photorealistic 360° environments across **Natural (10)**, **Luxury (7)**, and **Atmospheric (9)** categories, enhanced with real-time OpenGL ES 3.0 sky, wave, rain, snow, aurora, and underwater caustic shaders plus 26 procedural spatial soundscapes.
- **Calibrated Stereo Optics & 46 Headset Presets:** Full Brown-Conrady `k1 + k2` radial barrel distortion, chromatic aberration correction, DPI-calibrated physical IPD, rotational timewarp, and presets for Google Cardboard, VR Box, Shinecon, BOBOVR, Gear VR, Daydream, Zeiss, Destek, and more.
- **Broad Android Compatibility (Zero Fake Fallbacks):** Automatic hardware capability scan selects the best supported tier (`6DoF ARCore` → `3DoF Gyroscope` → `No-Gyro Visual` → `Touch/Manual`), adaptive graphics tiers (`LOW`/`MEDIUM`/`HIGH`/`ULTRA`), display-gated 90Hz support, and hysteresis thermal throttling.
- **Bare-Hand Tracking, Gaze Dwell & Controllers:** Crash-guarded MediaPipe Hand Landmarker (`GPU → CPU XNNPACK` fallback) with `OneEuroFilter` smoothing, fist guard, 120 ms aim-freeze, 2-frame pinch latch, open-palm menu, gaze dwell click, and Bluetooth/USB HID controller hub.
- **Giant-Screen VR Cinema:** Media3 ExoPlayer hardware decoding on curved/flat/3D/180°/360° surfaces with `.srt/.vtt` subtitle picker, screen size/distance/curvature/dimming controls, and real `EnvironmentalReverb` cinema acoustics.
- **JIM-VR Arcade (16 Distinct Playable Games across 9 Categories):** *Kopa Katana*, *Rhythm Prism*, *Alpine Archery*, *Spatial Bowling 10*, *Skyline Mini Golf*, *Cyber Table Tennis*, *Orbital Defender*, *Canyon Flight Sim*, *Grandmaster Chess (Minimax AI)*, *Prism Blocks*, *Prism Breaker*, *Star Memory Grid*, *Cardio Pulse Arena*, *Labyrinth Escape*, *Calm River Fishing*, and *Air Draw 3D Studio* (with PNG export) — backed by SQLite scores, XP, achievements, and match history.
- **Honest Phone Application Ecosystem:**
  - **Zero-Shizuku Default:** 11 built-in native spatial apps (Multi-Tab WebView Browser, SQLite Notes, Calculator, Clock/Stopwatch/Timer, Calendar, Onubad ML Kit OCR Translator, Scoped Photo Picker Gallery, File Manager, Ambient Music, Floating EN/বাংলা Keyboard, System Monitor) + one-tap Spatial Web Windows.
  - **Phone Link:** Stream a second Android phone's screen locally over Wi-Fi LAN or USB into a resizable floating window via authorized `MediaProjection` with 4-digit PIN pairing.
  - **Optional Advanced Shizuku Wizard:** Strictly opt-in third-party display bridge for advanced Android 11–16 users, with transparent DRM / `FLAG_SECURE` notices.
- **Dedicated Offline Bilingual USER MANUAL:** All 27 step-by-step guides in English and বাংলা with instant bilingual search and contextual *"How to use this"* links on every screen.

## Project Structure

- [core/](file:///d:/jim%20vr/core/) — Pure-JVM deterministic XR engine (`com.jimvr.core`): math, optics, tracking filters, window manager, places, arcade engines, phone link protocol, bilingual voice parser, thermal governor, and 27-guide User Manual.
- [app/](file:///d:/jim%20vr/app/) — Clean-slate Android XR application (`com.jimvr.xr`, retaining `applicationId = "com.aistudio.airxr.vrmkqz"` for in-place upgrade continuity).
- [docs/UPGRADE_RESEARCH/](file:///d:/jim%20vr/docs/UPGRADE_RESEARCH/) — All 13 research & audit documents + [THIRD_PARTY_LICENSES.md](file:///d:/jim%20vr/docs/UPGRADE_RESEARCH/THIRD_PARTY_LICENSES.md).
- [docs/ARCHITECTURE/SYSTEM_ARCHITECTURE.md](file:///d:/jim%20vr/docs/ARCHITECTURE/SYSTEM_ARCHITECTURE.md) — System architecture overview.
- [docs/TESTING/](file:///d:/jim%20vr/docs/TESTING/) — Automated test report and physical device QA checklist.

## Build & Test

Requires JDK 17, Android SDK 36 (`compileSdk = 36`, `minSdk = 24`), and Gradle 8.14.3:

```bash
./gradlew :core:test :app:testDebugUnitTest
./gradlew :app:assembleDebug :app:assembleRelease
```

## Licensing & Clean-Room Statement

JIM-VR v2.0.0 is an original clean-room implementation using only permissive open-source libraries (Apache-2.0 / MIT), CC0 Public Domain Poly Haven 360° HDRIs & 3D photogrammetry models, SIL OFL 1.1 fonts, and Google ML Kit On-Device Text Recognition. See [THIRD_PARTY_LICENSES.md](file:///d:/jim%20vr/docs/UPGRADE_RESEARCH/THIRD_PARTY_LICENSES.md).
