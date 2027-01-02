# 02 — Reference Application Analysis (HyperXR/HyperMagic, Batash VR, Loomis VR & PhoneXR)

**Analysis Date:** 2027-01-02  
**Workspace Isolation:** All reference material is organized read-only under `reference-projects/` (excluded from Git via `.gitignore` and excluded from `settings.gradle.kts`). **Zero source code, shaders, fonts, or proprietary assets are copied into JIM-VR.**

---

## 1. Reference Project 01 — HyperXR / HyperMagic (`reference-projects/HyperXR/`)

- **Upstream:** `https://github.com/mt-VR/HyperXR` (rebranded **HyperMagic** v0.3.0–v0.4.0 in partnership with Samrat Beketov).
- **Verified License:** **GNU GPL-3.0** (`LICENSE`). Also integrates GPL-3.0 NewPipeExtractor, LGPL-3.0 Pojlib/QuestCraft, GPL-2.0 libretro cores, and MPL-2.0 GeckoView — strictly clean-room concept inspiration only for JIM-VR.
- **Architecture Strengths Discovered in Real Source:**
  1. **Pure-JVM `:core` Split (`106` Kotlin files, `76` JVM unit test suites):** Isolating 3D math, sensor fusion, filters, gesture state machines, physics, and protocols into a zero-Android JVM module enables sub-second TDD verification without physical devices.
  2. **OpenGL ES 3.0 Stereo Compositor (`StereoCompositor.kt`, `XrEngine.kt`):** Offscreen per-eye FBOs with `glInvalidateFramebuffer(GL_DEPTH_ATTACHMENT)` (huge bandwidth win on Adreno/Mali tile GPUs), Brown-Conrady `k1 + k2` + chromatic aberration shader, rotational timewarp (`Timewarp.kt`), `glFenceSync` ≤1 frame in flight, `Choreographer` vsync `PhotonClock`, and ADPF `PerformanceHintManager`.
  3. **Decomposed Hand-Tracking Pipeline (`HandTracker.kt`, `HandVerifier.kt`, `BallPointer.kt`, `PalmGestures.kt`):** Separates noisy ray depth (`0.45–1.2 Hz` One-Euro), lateral palm (`1.0 Hz`), and palm-relative fingers (`2.5 Hz`) with whole-hand velocity braking, cutting still-hand fingertip jitter from 9.61 mm to 0.49 mm; freezes pointer aim ~120–150 ms before pinch onset so finger convergence never jerks clicks; 2-frame open latch + fist guard; palm-up radial menu; `NativeCrashGuard` sentinel guarding broken NPU/GPU drivers.
  4. **Head Tracking & No-Gyro Fallback (`GyroHistory.kt`, `HeadStabilizer.kt`, `VisualGyro.kt`, `LeanTracker.kt`):** 2nd-order gyro prediction + neck-pivot translation predictor + optical-flow `VisualGyro` (<0.3° error, 0.8 ms/frame) for no-gyro phones.
  5. **Real-Time Procedural Environments (`OceanRenderer.kt`, `OceanSynth.kt`):** 12-wave Gerstner GLSL ocean + procedural weather (rain, lightning, stars) + real-time synthesized soundscape, alongside CC0 Poly Haven 360° panoramas with `textureGrad` seam removal.
  6. **RealityLenses (46 Headset Presets) & Shizuku VirtualDisplay (`ShellService.kt`)** + **HyperConnect** (second phone as Bluetooth controller).
- **Limitations / Cautions:** Massive scope sprawl across 8 modules + 3 companion APKs; several v0.3–0.4 features untested on real phones (`docs/STATUS.md`); heavy native build footprint; GPL-3.0 copyleft prevents code reuse.

---

## 2. Reference Project 02 — Batash VR (`reference-projects/Batash-VR/`)

- **Upstream:** `https://github.com/P-Tanjim/batash-vr` (v0.26, Dec 2026).
- **Source Availability & License (Verified Honestly):** **Compiled APK source code is NOT published** (`README.md` line 111). Governed by proprietary terms (`LICENSE.md`, Copyright © 2026 P-Tanjim; credit required if showcasing/referencing; no decompilation or copying). Analysis is strictly based on public documentation, changelogs, `CREDITS.md`, and screenshots (`media/banner.jpg`, `media/menu.jpg`, `media/places.jpg`).
- **Standout UX & Accessibility Concepts Observed:**
  1. **Built for Ordinary Budget Phones (No Gyroscope Required):** Tested on a budget Helio G81 Ultra (Honor X7e, no gyroscope) in a Shinecon G10 VR Box — proving mobile VR must work gracefully on affordable South Asian phones, not just flagships.
  2. **Approachable Bangla / Banglish Onboarding & Menu Clarity (`media/menu.jpg`):** Welcoming one-line guidance (*"Look, then pinch"*), categorized `"More"` drawer (`Work / View / Phone`), curved dark frosted glass floating panels over bright sunlit 3D backdrops, crisp bottom 7-icon spatial dock, and clear circular close/back/drag bar ornaments (`media/places.jpg`).
  3. **Places (`Jayga`) + Cinema + Kopa:** Uses real CC0 Poly Haven 360° panoramas (`rogland_clear_night`, `lakeside_sunrise`, `venice_sunset`, `snowy_forest_path_01`, `pretville_cinema`) paired with standing-height spatial grounding, 2D/3D/360° Cinema, and **Kopa** (katana slice game over moonlit Bangladeshi river with floating sky lanterns, procedural slice audio, and looping nature ambience).
  4. **Practical Features for Real Users:** Upright **9:16 social-ready VR recording**, **Onubad** offline camera OCR translation (ML Kit), single-screen non-headset mode, converging-marks guided lens calibration, and thermal auto-shedding (doing less work while head is still; pausing hidden windows).
- **Publicly Documented Limitations (`README.md`):** Shizuku third-party app windows untested/reported broken; unpublished Windows PC companion; thermal reach of 40 °C at 30 fps on budget SoC; walking/tracking drift in camera-only mode.

---

## 3. Reference Project 03 — Loomis VR (`reference-projects/Loomis-VR/`)

- **Identity (Verified from Local Workspace):** Located directly inside workspace (`Loomis-vr-main` → `reference-projects/Loomis-VR/`). Package `com.loomis.stream` (v1.1 Android + `LoomisStream` v2.0.0 Windows WPF C# companion). No public GitHub URL or individual author name is stated in its files (*"an independent personal project"*).
- **Verified License:** **GNU GPL-3.0** (`LICENSE`). Also bundles proprietary Apple SF Pro `.otf` fonts (explicitly avoided by JIM-VR). Strictly clean-room concept analysis only.
- **Standout Engineering & Visual Concepts Discovered in Source & Screenshots:**
  1. **visionOS-Grade Single-Pass Glass Shader (`Shaders.kt`):** Samples blurred backdrop directly from mipmap levels `5.5–6.0` of the active 360° environment/camera texture (`textureLod`) with adaptive luminance darkening so white text stays crisp over bright skies, plus top-edge specular rim glow — **zero extra blur pass, zero FBO overhead!**
  2. **Ultra-Crisp Spatial Chrome (`vr-apps-grid.jpg`, `pc-tab-sunset.jpg`, `pc-stream-beach.jpg`, `demo-lake.jpg`):** Left vertical dark glass pill sidebar with circular active highlight, top compact floating status pill (`Time · Battery % · Temp °C · Tracking Mode`), visionOS under-damped spring window open/close animation, floating window bottom ornament bar (`×`, apps, cinema, rotate, white drag handle, `-`/`+` scale/distance) + bottom-right curved corner resize arc, and palm-triggered 4-button wrist menu (`Home`, `Gather`, `Recenter`, `Environment %`).
  3. **Zero-Stall Async Camera & PBO Hand Readback (`Environment.kt`, `CameraFeed.kt`):** Double-buffered PBO + `glFenceSync` readback when sharing camera with ARCore, plus adaptive hand polling (30 ms active → 60 ms → 140 ms idle) and look-to-type pausing hand ML while gazing at the keyboard.
  4. **30 Hz Capped Virtual Displays (`ShellService.kt`):** On Android 14+, sets `VirtualDisplayConfig.Builder.setRequestedRefreshRate(30f)` to cut heat in half while the VR compositor remains 60 Hz, plus 4-tap `dFdx/dFdy` OES texture supersampling so distant app text stays razor-sharp.
  5. **Low-Latency Raw H.264 Annex B Streaming (`PcStreamProtocol.kt`, `PcStream.kt`):** Zero-queue `KEY_LOW_LATENCY` hardware `MediaCodec` decoding straight to `SurfaceTexture` over Wi-Fi TCP or `adb reverse` USB tunnel.
- **Limitations (Opportunities Where JIM-VR Surpasses Loomis):**
  - High `minSdk = 33` (excludes Android 7–12 completely) and requires ARCore + Shizuku for core flow.
  - Hardcoded Poco F5 camera FOV intrinsics (`CAM_TAN_X/Y`) instead of querying `CameraCharacteristics`.
  - PC stream is unencrypted, view-only (no input back), and audio-less; no Phone-to-VR mirroring.
  - Bundles proprietary SF Pro fonts and an enormous uncompressed 744 MB video reference.
  - Spawns `dumpsys input_method` every 150 ms for IME detection.

---

## 4. Technical Reference 04 — PhoneXR (`reference-projects/PhoneXR/`)

- **Upstream:** `https://github.com/samrat1games/phonexr` (Verified License: **GPL-3.0**).
- **Verified Upstream Status:** Upstream `main/README.md` (`README_UPSTREAM.md`) confirms **`PhoneXR now HyperMagic` (`https://github.com/mt-VR/HyperXR`)**. Its creator Samrat Beketov merged PhoneXR's key mobile tracking modules directly into HyperMagic (`LeanTracker.kt` accelerometer lean estimation, `StereoFromDepth.kt` 3D spatial photos, and camera hand-tracking concepts).

---

## 5. Synthesis: What JIM-VR Combines (Clean-Room Original Design)

| Capability | Legacy JIM-VR | Best Reference Insight | Clean-Slate JIM-VR Original Engineering |
|---|---|---|---|
| **Rendering & Glass** | Broken 2× Compose Row | HyperXR GLES 3.0 FBO + Loomis mipmap glass & OES 4-tap | Single-source-of-truth **GLES 3.0 Stereo Compositor**, true `k1+k2` + chromatic aberration, single-pass mipmap frosted glass, rotational timewarp, works API 24–36 |
| **Environments** | 2D Compose Canvas shapes | Poly Haven CC0 360° (Batash/HyperXR/Loomis) + HyperXR GLSL Ocean | **26 Photorealistic 360° Environments** (22 CC0 Poly Haven + 4 original Blender 5.3.0 physically-rendered 360° scenes) + **real-time GLSL animated overlays** (waves, snow, rain, aurora, lightning, rotating Earth, caustics) |
| **Tracking** | Broken ARCore + buggy gyro | HyperXR decomposed filters + Loomis `ViewLock` + Batash no-gyro | Honest 3-tier head tracking (**ARCore 6DoF** / **3DoF Gyro** / **No-Gyro Optical Flow**) + MediaPipe GPU→CPU hand tracking with decomposed One-Euro filter, aim-freeze, 2-frame latch & forced tracking-loss release |
| **Phone Apps** | Broken Manifest, external launch only | Loomis/HyperXR Shizuku VirtualDisplay + Batash built-in panes | **5-Tier Ecosystem**: Zero-Shizuku Native Spatial Apps + Web Spatial Apps + Optional Shizuku Mode + **JIM-VR Phone Link (Android-to-VR Mirroring)** + Honest Fallback |
| **Accessibility & UX** | Scattered untranslated strings, no manual | Batash Bangla warmth + Loomis visionOS chrome + Meta Navigator | Full **English ↔ বাংলা** Android resources, **27-guide searchable USER MANUAL**, beginner wizards, `minSdk = 24` broad compatibility |
