# JIM VR — Spatial XR Workspace for Android

[![Build & Release APK](https://github.com/opjim54/JimXR/actions/workflows/build-apk.yml/badge.svg)](https://github.com/opjim54/JimXR/actions/workflows/build-apk.yml)
![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%E2%80%9337)-3DDC84?logo=android&logoColor=white)
![Framerate](https://img.shields.io/badge/Target-60%20FPS%20Native-00E5FF)
![Languages](https://img.shields.io/badge/Language-English%20%7C%20%E0%A6%AC%E0%A6%BE%E0%A6%82%E0%A6%B2%E0%A6%BE-7C4DFF)

**JIM VR** is a 100% native, zero-Shizuku Android spatial VR workspace built with **Kotlin & Jetpack Compose**. Designed for smooth **60 FPS** phone-headset and hand-controlled XR use, it delivers true side-by-side (SBS) barrel-distortion optics, head-tracked floating multi-window workspaces, gaze & hand-pinch interaction, spatial 3D audio reverb, virtual cinema streaming, live camera OCR translation, built-in VR screen recording, and instant **English / বাংলা** switching across the entire app.

---

## Key Features

- **Zero-Shizuku Native XR Workspace** — Works out of the box without ADB, root, or Shizuku permissions.
- **VR Arcade (50 Built-In Playable Games)** — Flagship **Kopa Katana** plus all **49 built-in games** (Rhythm Saber, Fruit Ninja VR, Slow Time, Drone Hunter, Mini Golf, Sky Plank, Cliff Climb, Falling Blocks, Bomb Defusal, Spy Vault, Archery, Bowling, Kayak, Wingsuit, and more) with search, categories, favorites, best scores, synthesized SFX, and XP rewards.
- **RealityLenses (46 VR Headset Presets)** — One-tap optical calibration profiles for Google Cardboard, Daydream, Gear VR, VR Box, Shinecon, BOBOVR, Zeiss, Xiaomi, Destek, and more.
- **60 FPS SBS Stereo Optics & Barrel Distortion** — Auto-landscape lock in SBS VR mode with hardware-accelerated AGSL lens barrel distortion (`StereoVrWrapper`), IPD & FOV calibration.
- **Air Draw 3D Studio** — Paint glowing neon, tube, and ribbon strokes floating in parallax 3D space with color palette, brush width slider, undo, and clear.
- **Missions, Streaks & Achievements** — Track XP, levels, daily missions, day streaks, and unlockable achievements right inside VR.
- **Offline Bilingual Voice Commands** — One-tap Android speech recognition supporting English, বাংলা, and Banglish navigation commands (no cloud AI or extra mic permissions required).
- **Bare-Hand Control & Gaze-Pinch Everywhere** — Lightweight 60 FPS CameraX motion/hand tracking combined with head-gyroscope cursor + dwell/pinch selection across all interactive controls.
- **Floating Multi-Window Spatial Room** — Open and arrange built-in spatial apps (Notes, Web Browser, Media/Files, Camera OCR, Cinema, Kopa Game) in a 3D head-tracked floating room.
- **Virtual Cinema Theater Mode** — Immersive theater environment with adjustable curved virtual screen size, ambient spatial lighting, and safe WebView/media playback.
- **Spatial 3D Audio Reverb Engine** — Toggleable 3D room/hall reverb simulation (`SpatialAudioEngine`) enhancing virtual cinema, media, and ambient soundscapes.
- **Onubad Live Camera OCR Translator** — Real-time on-device ML Kit text recognition paired with instant English ↔ বাংলা translation (`OnubadOcrPanel`).
- **Built-in VR Screen Recorder** — Record your VR sessions cleanly via foreground `MediaProjection` (`VrRecordingService`) directly from inside the workspace.
- **Instant Bilingual UI (English / বাংলা) & Auto Environments** — Starts in English with one-tap switching to বাংলা, plus 7 VR environments including **Night Street**, **Future Plaza**, and **Sunset Penthouse** with optional auto time-of-day switching.

---

## Download APK (GitHub Releases)

Pre-built signed release APKs are published automatically by GitHub Actions:

1. Open the **[Releases](https://github.com/opjim54/JimXR/releases)** tab of this repository.
2. Download the latest `JIM-VR-v*.apk` asset.
3. Install on any Android device running **Android 7.0 (API 24) or higher**.

---

## Automated CI/CD APK Releases

Every push to any branch, version tag (`v*`), or manual **Actions → Auto Build & Release JIM VR APK → Run workflow** trigger builds and publishes a signed release APK via `.github/workflows/build-apk.yml`.

### Optional Repository Signing Secrets
By default, CI generates a signing key automatically so releases work immediately. To sign releases with your own consistent upload keystore, add these **Repository Secrets** under **Settings → Secrets and variables → Actions**:

| Secret Name | Description |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` keystore (`base64 -w 0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for alias `upload` |

---

## Build Locally

### Prerequisites
- **JDK 21**
- **Android SDK** (Platform 36/37, Build Tools 36.0.0)
- **Gradle 9.3.1** (included via `./gradlew`)

### Debug APK
```bash
./gradlew :app:assembleDebug
```

### Release APK
Set keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) or place `my-upload-key.jks` at the project root, then run:
```bash
./gradlew :app:assembleRelease
```

---

## Tech Stack

- **UI & Graphics:** Jetpack Compose (Material 3), AGSL RuntimeShader, Coil, custom bundled fonts (`Space Grotesk`, `Hind Siliguri`, `JetBrains Mono`)
- **Architecture:** MVVM with `StateFlow` & Jetpack DataStore Preferences
- **Sensors & Camera:** `SensorManager` head tracking, CameraX lightweight hand/motion analyzer
- **Audio & Recording:** Android `AudioTrack` procedural synth, `PresetReverb` spatial audio, `MediaProjection` foreground recording service
- **Vision / OCR:** Google ML Kit Text Recognition (`com.google.mlkit:text-recognition`)

---

## License

Built and maintained by **opjim54**. All rights reserved unless stated otherwise.
