# 10 — Clean-Slate Implementation Roadmap & Architecture Plan

**Plan Date:** 2027-01-02  
**Execution Policy:** Clean-slate rebuild inside `d:\jim vr` (`main` branch), with complete legacy code safely preserved on branch `legacy-jim-vr-backup` (`6964b04`). Zero legacy screens, zero broken Compose double-rendering, zero cloned/stub games, zero unused Firebase/Retrofit bloat.

---

## 1. Clean-Slate Multi-Module Architecture

```
d:\jim vr\
├── build.gradle.kts                  # Gradle 8.14.3 / AGP 8.13.2 / Kotlin 2.2.21
├── settings.gradle.kts               # Includes ONLY :core and :app (never reference-projects!)
├── gradle/libs.versions.toml         # Clean dependency catalog (zero unused libs)
├── branding/                         # Editable original JIM-VR SVG logo/icon/wordmark sources
├── docs/
│   ├── UPGRADE_RESEARCH/             # 13 research docs + THIRD_PARTY_LICENSES.md
│   ├── ARCHITECTURE/                 # System architecture & rendering pipeline specs
│   └── TESTING/                      # Automated test evidence, benchmarks & device QA checklist
├── core/                             # PURE JVM KOTLIN MODULE (com.jimvr.core) — Fast TDD!
│   └── src/main/kotlin/com/jimvr/core/
│       ├── math/                     # Vec3, Quat, Mat4, Pose, RotationalTimewarp
│       ├── optics/                   # LensDistortion (Brown-Conrady k1+k2+CA), ViewerCatalog (46 headsets)
│       ├── tracking/                 # OneEuroFilter, HeadFusionCore (unwrapped yaw, 2nd-order pred, visual flow),
│       │                             # HandPipelineCore (decomposed filters, pinch/poke/palm/drag/resize/scroll, forced release)
│       ├── spatial/                  # SpatialWindowManager (Single/Dual/Triple/Stacked/Cinema/Custom, pin/follow/persist)
│       ├── places/                   # PlacesCatalog (26 environments across Natural/Luxury/Atmospheric, quality LODs)
│       ├── arcade/                   # GameCatalog & pure deterministic engines (16+ genuine distinct games!)
│       ├── phone/                    # AppCompatibilityClassifier, PhoneLinkProtocol (PIN + H.264/frame packet codec)
│       ├── voice/                    # BilingualVoiceCommandParser (EN / বাংলা / Banglish)
│       ├── manual/                   # UserManualIndex (all 27 offline guide IDs, categories, contextual deep-links)
│       └── device/                   # DeviceTierClassifier (LOW/MEDIUM/HIGH/ULTRA), ThermalStateMachine (1.5°C hysteresis)
└── app/                              # ANDROID PRODUCTION MODULE (namespace com.jimvr.xr, appId com.aistudio.airxr.vrmkqz)
    └── src/main/
        ├── assets/
        │   ├── hand_landmarker.task  # MediaPipe Apache-2.0 model (noCompress)
        │   ├── environments/         # 26 optimized photorealistic 2048x1024 360° panoramas (WebP/JPG)
        │   ├── previews/             # 26 crisp 512x256 static preview thumbnails (zero grid animation jank!)
        │   ├── models/               # CC0 Poly Haven 3D glTF photogrammetry props
        │   └── asset_manifest.json   # Complete provenance, source URL, creator, CC0/Original license, sizes
        ├── res/
        │   ├── values/strings.xml    # Complete English localization (100% UI + 27-guide User Manual)
        │   ├── values-bn/strings.xml # Complete বাংলা localization (100% key parity verified by unit test!)
        │   ├── font/                 # Space Grotesk, Hind Siliguri (Regular/Bold), JetBrains Mono
        │   ├── drawable/ & mipmap-*/ # Brand-new JIM-VR adaptive icons, vector brand marks, splash
        └── java/com/jimvr/xr/
            ├── JimVrApp.kt           # Clean AppContainer dependency graph (no God-ViewModel, no leaks)
            ├── data/                 # DataStore v2 (SettingsStore), Room v2 (Notes, Layouts, Folders, Scores, Achievements, History)
            ├── xr/                   # GLES 3.0 Stereo Spatial Compositor (XrSpatialActivity, XrSpatialRenderer,
            │                         # Shaders300, SkySphere, AnimatedEnvLayers, SpatialPanelRenderer, DistortionPass,
            │                         # ArCoreGlBridge, ExoCinemaGlPlayer)
            ├── tracking/             # AndroidHeadTracker, MediaPipeLiveHandTracker (GPU->CPU + NativeCrashGuard),
            │                         # GazeDwellClock (60Hz!), ControllerHub
            ├── audio/                # SpatialAudioMixer (pooled non-blocking SFX + Cinema Reverb + 26 procedural soundscapes)
            ├── recording/            # Android 14/15 VrRecordingService + EglCropTranscoder (SBS/Single/16:9/9:16) + MediaStore repo
            ├── apps/                 # InstalledAppsRepository (<queries>), Optional ShizukuVirtualDisplayBridge (AIDL),
            │                         # PhoneLinkReceiver & PhoneLinkSender (LAN Wi-Fi/USB H.264 MediaCodec + MediaProjection)
            ├── ui/
            │   ├── theme/            # Optic Obsidian & Astral Glass Design System + Reduced Motion
            │   ├── brand/            # Original JIM-VR Logo, Animated Splash, Bilingual Language Switcher
            │   ├── onboarding/       # Beginner-friendly guided first-launch setup & hardware scan
            │   ├── home/             # Spatial Home, Universal Navigator, Top Telemetry Pill, Bottom Spatial Dock,
            │   │                     # Quick Settings, Notifications, Search, Window Manager
            │   ├── places/           # 26 Photorealistic Places Library + Env Settings & Quality Controls
            │   ├── cinema/           # Premium VR Cinema UI + GLES 3.0 Theater Integration
            │   ├── arcade/           # New JIM-VR Arcade Hub + 16+ Distinct Playable Games (zero stubs!)
            │   ├── apps/             # App Library (Folders/Favorites/Recent), Native Spatial Apps Suite,
            │   │                     # Phone Link Hub, Optional Shizuku Wizard, Compatibility Sheet
            │   ├── recording/        # Recording Dashboard, History, Export & Share
            │   ├── calibration/      # RealityLenses Calibration Center (46 headsets + IPD/FOV/k1/k2/CA + Head/Hand Calib)
            │   ├── manual/           # Dedicated Searchable Bilingual USER MANUAL (27 step-by-step guides + contextual help)
            │   └── settings/         # Settings, Device Compatibility Scan, Controller Center, About & Licenses
```

---

## 2. Prioritized Implementation Sequence & Acceptance Criteria

| Step | Deliverable | Dependencies | Verification / Acceptance Gate |
|---|---|---|---|
| **3A** | **Photorealistic Asset Production & Optimization** | Poly Haven 22 panoramas + 6 HQ space/underwater/aurora/rainy/neon panoramas + 3 CC0 glTF models | Visually inspect every final asset; optimize to 2048×1024 WebP/JPG + 512×256 thumbs; write complete `asset_manifest.json` |
| **3B** | **Gradle Clean-Slate Refactor + `:core` Pure-JVM Engine** | `settings.gradle.kts`, `libs.versions.toml`, `:core` module | `./gradlew :core:test` passes 100% (math, optics, filters, head/hand tracking, window layouts, 26 places, game engines, Phone Link codec, voice parser, thermal/device tier) |
| **3C** | **New JIM-VR Brand Identity, Logo, Adaptive Icons & Bilingual i18n** | `branding/*.svg`, `mipmap-*`, `values/strings.xml`, `values-bn/strings.xml`, `Hind Siliguri` | Visual inspection of rendered icons/logo; automated 100% EN↔BN string key parity test passes |
| **3D** | **Data Layer (DataStore v2 + Room v2) & AppContainer** | Clean schema (Notes, Folders, Layouts, Scores, Achievements, History, Translations) | Unit/Robolectric persistence & safe-reset tests pass |
| **3E** | **Native GLES 3.0 Stereo Spatial Compositor (`XrSpatialActivity`)** | `:core` optics/timewarp/places + 26 bundled panoramas + ExoPlayer GL cinema + Camera passthrough + ARCore GL bridge | Compiles cleanly; GLSL ES 3.00 shaders validated; supports Stereo SBS (with `k1+k2`+CA+timewarp) & Mono phone-in-hand mode |
| **3F** | **Tracking, Audio, Recording & Phone App Ecosystem (`apps/`, `recording/`, `audio/`)** | MediaPipe GPU→CPU `LIVE_STREAM`, 3-tier head tracker, pooled `SpatialAudioMixer`, Android 14/15 `VrRecordingService`, `<queries>` app scanner, optional Shizuku AIDL bridge, Phone Link Sender/Receiver | Automated tests verify mute fix, forced release on hand loss, Android 14+ single-use MediaProjection guard, crop UVs, Phone Link protocol & compatibility classifier |
| **3G** | **Premium Compose Spatial UI Suite** | Home, Navigator, Window Manager, App Library (Folders/Favs/Recent), Places Library, Cinema, 16+ Real Playable Arcade Games, Native Spatial Apps (Multi-tab Browser, Media, Gallery, Files, Notes, Calc, Calendar, Clock, Camera/OCR, Air Draw, Music, Downloads, Device Monitor, Floating Keyboard), Phone Link, Recording Dashboard, Calibration Center, Controller Center, Device Compatibility Scan, Onboarding, Settings | Smooth LazyLists with stable keys, reduced-motion support, contextual `"How to use this"` buttons, 100% bilingual EN/BN |
| **3H** | **Dedicated Offline Searchable `USER MANUAL` (27 Guides EN & বাংলা)** | Reflects ONLY verified implemented features & exact buttons/gestures | Automated test confirms all 27 guides exist in EN & BN with steps, examples, mistakes, requirements & contextual routing |
| **3I** | **Final Integration, Full Test Run, Profiling Evidence & APK Generation** | All modules integrated; legacy `com.example` retired | `./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` all exit 0; APKs verified with `apksigner` / `aapt2`; `docs/TESTING/TEST_REPORT.md` published |

---

## 3. Technical Risks & Mitigations
- **APK Size Budget (26 Panoramas + `hand_landmarker.task`):** Optimizing 2048×1024 panoramas to high-quality WebP (`q=82`, ~220–400 KB each) keeps all 26 photorealistic 360° environments under ~9–11 MB total (plus ~1.5 MB thumbnails and 7.8 MB MediaPipe model = crisp ~25–30 MB total APK, far leaner than Batash's 63 MB or Loomis's 744 MB video!).
- **GPU Thermal Throttling on Budget Phones:** Tile-GPU `glInvalidateFramebuffer`, mipmap single-pass glass blur, adaptive `LOW/MEDIUM/HIGH/ULTRA` render scale (`0.65×–1.0×`), thermal-reactive hand inference rate (`30→18→10 Hz`), and zero background animated canvas loops in the Places grid.
- **Zero-Shizuku Default vs. Advanced Apps:** Default mode works 100% out of the box without Shizuku via native spatial apps + web apps + Phone Link; Shizuku stays cleanly opt-in with transparent OEM/DRM disclosures.
