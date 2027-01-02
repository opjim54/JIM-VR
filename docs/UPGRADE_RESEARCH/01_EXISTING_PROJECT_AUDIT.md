# 01 — Existing JIM-VR Project Audit (Clean-Slate Baseline Inventory)

**Audit Date:** 2027-01-02  
**Audited Commit (Checkpoint Branch `legacy-jim-vr-backup`):** `6964b04` (`main`)  
**Repository:** `https://github.com/opjim54/JIM-VR.git`  
**Audit Method:** Direct forensic inspection of all 68 main Kotlin files (21,193 LOC), 5 test files (261 LOC), XML manifests/resources, binary assets, and Gradle build configuration. Zero reliance on legacy `README.md` claims.

---

## 1. Repository & Build Configuration Inventory

| Field | Legacy Value | Clean-Slate Decision |
|---|---|---|
| `applicationId` | `com.aistudio.airxr.vrmkqz` | **Retain ONLY for install/update continuity** with existing signed GitHub Release APKs (`build-apk.yml` + upload keystore). Documented as an installation-continuity constraint, not a code preservation constraint. |
| `namespace` / Kotlin root package | `com.example` (AI Studio template) | **Replace** with clean `com.jimvr.xr` package hierarchy + dedicated pure-JVM `:core` module (`com.jimvr.core`). |
| `minSdk` / `compileSdk` / `targetSdk` | `24` / `37` / `37` | Set `minSdk = 24` (Android 7.0+ broadest practical compatibility), `compileSdk = 36`, `targetSdk = 36` (stable Android 16 SDK matching local SDK `android-36` and GitHub Actions CI). |
| Gradle / AGP / Kotlin | `9.3.1` / `9.1.1` / `2.4.21` | Align to locally verified & CI-reliable **Gradle 8.14.3 / AGP 8.13.2 / Kotlin 2.2.21 / Compose BOM 2025.12.00** (all verified in `D:\gradle-cache` + JDK 17/21 compatible). |
| Release Minification | `isMinifyEnabled = false`, empty `proguard-rules.pro` | Enable proper ProGuard/R8 rules and release verification. |
| Architecture | Single-Activity (`MainActivity`, 906L), Single God-ViewModel (`AirXrViewModel`, 832L), 1 Foreground Service (`VrRecordingService`, 388L), zero DI, flat 75-key DataStore | **Complete clean-slate replacement**: modular `:core` (pure JVM testable math/tracking/gestures/physics/catalog) + `:app` cleanly separated into 2D Companion/Management UI & native OpenGL ES 3.0 Immersive XR Spatial Engine. |
| Unused Dependencies | Firebase BOM/AI/AppCheck, Google Services plugin, Retrofit, Moshi + KSP, Secrets plugin (zero imports across `app/src`) | **Remove entirely** to cut APK bloat and build latency. |

### Baseline Build & Test Observation
- At audit start, `app/`, `gradle/`, and `public/` were restored cleanly from checkpoint `6964b04` (backed up to local branch `legacy-jim-vr-backup`).
- Local toolchain verified: Temurin JDK `17.0.21.1+2` (`D:\android-toolchain\jdk`), Android SDK `android-36`, Build Tools `35.0.0 / 36.0.0 / 37.0.0`, NDK `27.2.12479018`, CMake `3.22.1`, Blender `5.3.0`, FFmpeg, Python `3.14.6`.
- Legacy `gradle-9.3.1` wrapper could not complete locally because the cached `gradle-9.3.1-bin.zip` was truncated (`zip END header not found`) and `services.gradle.org` timed out during download, and the legacy `compileSdk = 37` platform is not installed in the local SDK (`android-36` is installed). Legacy tests comprise only 17 lightweight tests across 5 files (261 LOC) with zero UI, tracking-loop, Cinema, Audio, or Recording integration coverage.

---

## 2. Forensic Feature Inventory & Classification

### A. Verified & Useful Concepts (Independently Rebuilt in New Architecture)
1. **Adaptive One-Euro Filter & Hysteresis Gate** (`OneEuroFilter.kt`) — sound mathematical foundation; expand into decomposed ray-depth + lateral-palm + finger-shape filtering in `:core`.
2. **Scale-Invariant Pinch & Palm Geometry** (`MediaPipeHandTracker.kt`) — `thumbTip..indexTip / palmLength` ratio & palm cross-product normal; rebuild with 2-frame release latch, fist guard, aim-freeze-on-pinch, index poke, pinch-drag, two-hand resize, and scroll.
3. **Device Capability Probe & Thermal Guard** (`DeviceCapabilityProbe.kt`, `ThermalGuard.kt`) — honest runtime hardware detection (sensors, refresh rate, encoders, RAM, ARCore, GLES version) + 1.5°C hysteresis thermal guard. Rebuild and actually wire thermal throttling into camera/hand/rendering budgets!
4. **Media3 ExoPlayer + OpenGL ES Cinema Surface** (`VrVideoSurfaceView.kt`) — genuine hardware-decoded `SurfaceTexture` onto curved/180°/360° mesh with SBS/OU UV slicing and ExoPlayer tracks; rebuild cleanly inside the unified GLES 3.0 Stereo Compositor so both eyes render properly with barrel distortion.
5. **Streaming Procedural Ambient Soundscapes** (`AmbientAudioEngine.kt`) — zero-asset stereo PCM synthesis with `AudioFocus` and ducking; expand into a unified, non-blocking Spatial Audio Engine with room/cinema acoustics and 26 environment soundscapes.
6. **Hardware HID Controller Classification** (`ControllerInputManager.kt`) — solid Xbox/PS/Nintendo/VR-remote classification; expand with real key-rebinding UI and reliable game/menu mapping.
7. **Core Game Algorithms** (`BowlingScoreEngine`, `ChessEngine`, `Kopa`, `Archery`, `MiniGolf`, `Rhythm`, `FallingBlocks`) — solid gameplay ideas to completely rebuild with real 3D/polished visual fidelity, audio pooling, pause/restart/difficulty/tutorials, and zero broken clones.
8. **WebView Renderer Crash Isolation** (`SafeWebView.kt`) — keep the crash-recovery concept (`onRenderProcessGone`) while rendering WebView cleanly into spatial textures for both eyes.

### B. Partially Implemented / Oversold in Legacy App (Must Engineer Properly)
1. **Claimed "50 / 56 Built-In VR Games" (`VrGameCatalog.kt`, `ui/games/*`, `ArcadeGameScreen.kt`)**:
   - **Verified Reality:** **0 true 3D VR games.** Only **15 unique 2D Compose mini-games** (+1 AirDraw tool). **37–40 of 56 catalog entries are direct clones, color swaps, or non-functional stubs**:
     - `SpaceShooterGame` reused identically for 7 titles (`space_shooter`, `drones`, `neonrail`, `zombieyard`, `paintball`, `slowtime`, `spells`).
     - `RhythmSwordGame` cloned identically across 5 titles.
     - `CorridorSimGame` color-swapped across 5 titles.
     - `PhysicsSlingshotGame` (`slingshot`, `physics_puzzle`) has **zero physics** — dragging anywhere deletes 2–4 random blocks.
     - `EscapeRoomGame` (`spydesk`, `escape_room`) prints answers directly on screen (`CYAN`, `739`, `45°`).
     - `PuzzleArenaLegacy` renders 6 identical blank 4×4 tile-clicker stubs (`cubes`, `tinytown`, `dungeon`, `jewelthief`, `expediente`, `modelos`).
     - `ArcadeGameScreen` renders 11 generic falling-circle catchers (`plank`, `climb`, `pipeclimb`, `macacada`, `babuino`, `zerog`, `diorama`, `dodgeball`, `domeracket`, `fruit`, `shapewall`).
   - **Clean-Slate Plan:** Retire every stub and clone. Build a curated, genuinely playable, deeply polished **JIM-VR Arcade** spanning all required categories (Action, Adventure, Simulation, Sports, Casual, Puzzle, Rhythm, Fitness, Creative) where **every single listed game** has real distinct mechanics, physics/collision, difficulty levels, tutorial, pause/restart, scoring, achievements, XP, and game history.
2. **46 RealityLenses Presets (`ViewerCatalog.kt`)**: Stored `k1`, `k2`, `screenToLensMm`, `fovDeg`, `lensSeparationMm`, but `k2` and `screenToLensMm` were completely ignored. Rebuild in the GLES 3.0 Stereo Compositor using true Brown-Conrady `k1 + k2` distortion, chromatic aberration, physical IPD-in-mm conversion via `xdpi`, and interactive calibration testing.
3. **20 Virtual Places (`AnimatedPlaceRenderer.kt`)**: 100% 2D Compose `Canvas` vector shapes + particles shifted horizontally by head yaw. **Clean-Slate Plan:** Replace completely with **26+ photorealistic 360° equirectangular HDRI/Blender environments + real-time GLES 3.0 animated shader/3D layers** (ocean waves, falling snow, rain droplets, fireplace glow, aurora ribbons, rotating Earth & starfield, underwater caustics, lightning, wind particles).
4. **Onubad Translator (`OnubadTranslator.kt`)**: Tiny 23-phrase / 138-word dictionary. Rebuild cleanly with expanded bilingual phrasebook + ML Kit OCR + clean lifecycle management and honest offline scope.
5. **Phone App Integration (`AppLibraryScreen.kt`)**: Missing `<queries>` in `AndroidManifest.xml` (hides installed apps on Android 11+), zero embedded spatial windows, zero Shizuku option, zero Phone Link. Rebuild complete 5-method Phone App Ecosystem (Methods A–E).
6. **Media Player (`BuiltInAppsPanes.kt`)**: Played audio only (no video surface). Rebuild with full video + audio spatial player.
7. **Missions / Streaks / Achievements**: `streakDays` hardcoded to `1`; `achievementsCsv` never written/read. Rebuild cleanly in Room/DataStore.

### C. Broken or Unreliable in Legacy App (Must Discard & Replace)
1. **Catastrophic Compose Double-Rendering SBS (`StereoVrWrapper.kt`)**: Calling `content()` twice in a `Row` duplicated every composable's `remember` state, timers, RNG, and input state per eye, causing eye divergence, frozen right eye on input, zero stereo disparity, and zero barrel distortion on API 24–32.
2. **Cinema Double-SBS & Blank Right Eye (`CinemaModeScreen.kt:404`)**: Rendering `VrVideoSurfaceView(sbsOutput = true)` inside the already-split left half produced nested micro-viewports while the right eye displayed `"Pick a local video"`.
3. **Passthrough Mismatched Eyes (`SpatialBackdrop.kt:71`)**: Left eye showed camera passthrough while right eye showed `AnimatedPlaceRenderer`.
4. **Gaze Dwell Click Frozen When Stationary (`MainActivity.kt:364`)**: `LaunchedEffect(normX, normY)` never ticked when gaze remained still on a button.
5. **Dead Hand Tracking in Kopa (`MainActivity.kt:444`)**: `SpatialBackdrop` (which hosted CameraX) was bypassed in `KopaGameScreen`.
6. **Non-Functional ARCore 6DoF (`ArCoreSixDofTracker.kt`)**: Called `Session.update()` on Main Thread with no GL context (`MissingGlContextException` swallowed every frame), fought CameraX for rear camera, and `posX/Y/Z` were never read.
7. **HeadTrackerEngine Math & Threading Defects**: Dead magnetometer drift correction (pulled yaw to `0°`), wrong gyro prediction axis in landscape, ±180° One-Euro seam jump, unrotated camera optical flow with unsynchronized field writes.
8. **MediaPipe Stale Captures & CameraX Clashes**: Sensitivity, palm-menu, and thermal throttle changes never propagated to the active analyzer; `OnubadOcrPanel` leaked CameraX analyzer after closing ML Kit recognizer.
9. **Audio Mute Bug & Thread Exhaustion (`SpatialAudioEngine.kt:222`)**: `if (!enabled && masterVolume <= 0.01f)` prevented muting SFX; 13+ leaked `CoroutineScope`s; blocking `Thread.sleep` per sound.
10. **Recording Pipeline Defects (`VrRecordingService.kt`, `ProjectionSurfaceTranscoder.kt`)**: Invalid `numConfigs[0] == null` check, mismatched fallback VirtualDisplay size, missing Android 14+ `onCapturedContentResize`/`VisibilityChanged` handling, blocking `latch.await()` on Service main thread, broken pause timer, missing API 24–28 legacy storage handling.
11. **Places Library Performance Bomb (`PlacesLibraryScreen.kt:264`)**: Spawned 6–14 concurrent 60 FPS animated canvases simultaneously on screen.
12. **Localization & Typography Gaps**: Only 4 strings in `res/values/strings.xml`, no `values-bn`, scattered untranslated English strings, `SpaceGrotesk` missing Bengali glyphs, single font weight only.

---

## 3. Clean-Slate Migration & Data Policy

- **Old Code Retirement:** All `com.example.*` sources, legacy AI Studio placeholder drawables (`img_vr_hero_horizon_*`, `img_hand_tracking_guide_*`, `ic_airxr_foreground_*`), unused Firebase/Retrofit/Moshi configs, and legacy Compose double-rendering wrappers are retired completely after `legacy-jim-vr-backup` checkpointing.
- **Data Model:** The new JIM-VR starts with a clean, versioned DataStore (`jimvr_v2_prefs`) + clean Room database (`jimvr_spatial_v2.db` covering Notes, Window Layouts, App Folders, Game Scores/History/Achievements, Translations, and Recording metadata). Legacy `jimvr_prefs` and `airxr_local.db` are never silently corrupted or partially mutated; legacy user recordings stored in `Movies/JIM VR` remain completely untouched and immediately discoverable in the new Recording Manager & Media Gallery.
