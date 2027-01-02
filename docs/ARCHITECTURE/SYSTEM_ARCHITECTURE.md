# JIM-VR v2.0.0 — Clean-Slate System Architecture

## 1. Architectural Overview

JIM-VR v2.0.0 is rebuilt from scratch as a clean two-module Android/JVM workspace with strict separation between deterministic pure-JVM XR algorithms (`:core`) and Android hardware/UI integration (`:app`).

```mermaid
flowchart TB
    subgraph CORE[":core (Pure JVM — com.jimvr.core)"]
        MATH["SpatialMath & RotationalTimewarp"]
        OPTICS["OpticalSolver (k1+k2+CA) & 46 Viewers"]
        TRACK["OneEuroFilter · HeadFusionCore · HandPipelineCore"]
        WM["SpatialWindowManager (6 Layouts + JSON)"]
        PLACES["PlacesCatalog (26 Worlds)"]
        ARCADE["ArcadeCore (16 Games + Chess/Bowling/Blocks/Archery)"]
        PHONE["AppCompatibilityClassifier & PhoneLinkProtocol"]
        MANUAL["UserManualCatalog (27 Bilingual Guides)"]
        DEVICE["DeviceTierClassifier & ThermalStateMachine"]
        VOICE["BilingualVoiceParser (EN/বাংলা/Banglish)"]
    end

    subgraph APP[":app (Android SDK 24–36 — com.jimvr.xr)"]
        DI["JimVrApp / JimVrContainer"]
        DATA["JimVrSettingsStore (DataStore) · JimVrLocalDb (SQLite) · RecordingRepository"]
        GL["XrSpatialActivity + XrSpatialRenderer (OpenGL ES 3.0 Stereo/Mono + ExoPlayer Cinema)"]
        SENSORS["AndroidHeadTracker · MediaPipeLiveHandTracker · AndroidThermalMonitor · ControllerHub"]
        AUDIO["SpatialAudioMixer (Stereo SFX · 26 Soundscapes · Cinema Reverb)"]
        REC["VrRecordingService (Android 14/15 MediaProjection + MediaStore)"]
        ECO["InstalledAppsScanner · ShizukuBridgeManager · PhoneLinkReceiver/Sender · OnubadOcrEngine"]
        UI["Jetpack Compose Shell (Optic Obsidian & Astral Glass · EN/বাংলা Runtime Locale)"]
    end

    CORE --> APP
```

## 2. Key Engineering Fixes Over Legacy JIM-VR

| Subsystem | Legacy Issue (v1.0) | Clean-Slate v2.0 Solution |
|---|---|---|
| **Architecture** | Single monolithic 1044-line ViewModel + 1159-line MainActivity + `com.example` packages | Pure-JVM `:core` (`com.jimvr.core`) + focused `JimVrContainer` DI (`com.jimvr.xr`) |
| **Visual Realism** | Procedural 2D Canvas placeholders & cartoon gradients | 26 bundled 2048×1024 photorealistic 360° WebP environments + GLES 3.0 animated sky/weather shaders + 3 CC0 photogrammetry glTF models |
| **Scrolling & Performance** | Multi-canvas animations on scrolling cards causing frame drops | Async IO-decoded static 512×256 JPEG previews (`AssetPreviewImage`) + `LazyColumn`/`LazyRow` keyed items |
| **Optics & Distortion** | `k2` ignored; hard pixel cutoff; no timewarp | Full Brown-Conrady `k1+k2` + chromatic aberration + DPI-calibrated physical IPD + `RotationalTimewarp` + `glInvalidateFramebuffer` + `glFenceSync` |
| **Head Tracking** | Landscape gyro axis mismatch; race condition in no-gyro flow; non-GL ARCore updates | Display-rotation-remapped `GAME_ROTATION_VECTOR` + thread-safe optical flow fallback + GL-context ARCore 6DoF feed |
| **Hand Tracking** | Stuck objects on tracking loss; stale thermal cadence; no GPU crash guard | `OneEuroFilter`, fist guard, 120 ms aim-freeze, 2-frame latch, guaranteed release on tracking loss, `NativeCrashGuard` GPU→CPU fallback, live thermal cadence |
| **Spatial Audio** | Broken mute check (`&&`); `Thread.sleep()` per SFX; duplicate instances | Single application-scoped `SpatialAudioMixer`, non-blocking `AudioTrack`, strict mute invariant, AudioFocus ducking, real `EnvironmentalReverb` |
| **VR Recording** | Expired MediaProjection reuse crash on Android 14/15; wrong pause timer | Fresh consent enforcement, `MediaProjection.Callback`, typed FGS (`mediaProjection\|microphone`), exact pause-excluded active timer, `Movies/JIM VR` MediaStore export |
| **Phone Apps** | Pretended single-method embedding | Honest 5-tier model: Native Spatial Apps, Spatial Web Windows (Zero-Shizuku default), Optional Shizuku Wizard, Local LAN/USB Phone Link, and DRM-aware External Launch |
| **Localization & Guidance** | Hardcoded mixed strings; no manual | 100% EN↔বাংলা `strings.xml` parity tested in CI + dedicated offline searchable 27-guide **USER MANUAL** + contextual *"How to use this"* links on every screen |

## 3. Packaging & Compatibility Guarantees

- **`applicationId`**: `com.aistudio.airxr.vrmkqz` (retained solely for update continuity on existing installs).
- **`namespace`**: `com.jimvr.xr` (`:app`), `com.jimvr.core` (`:core`).
- **SDK Range**: `minSdk = 24` (Android 7.0) to `targetSdk = 36` / `compileSdk = 36` (Android 16).
- **Zero Forbidden Licenses**: Clean-room original implementation; `reference-projects/` excluded from Gradle and `.gitignore`.
