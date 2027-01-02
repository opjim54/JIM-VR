# 12 — Testing, Performance Profiling & Quality Assurance Strategy

**Objective:** Verify every rebuilt JIM-VR subsystem rigorously with automated JVM tests, Robolectric Android tests, shader/asset validation, localization completeness checks, Manual-vs-Code parity audits, and fresh APK build verification — clearly separating automated/simulated verification from physical-device checks.

---

## 1. Layered Verification Architecture

### Layer 1 — Pure-JVM `:core` Unit Tests (`./gradlew :core:test`)
Zero Android dependency; runs in < 5 seconds on every integration milestone:
- **Math & Optics:** Quaternion normalization/slerp, Brown-Conrady `k1+k2` lens distortion symmetry & bounds, physical IPD-to-UV offset calculation, rotational timewarp matrix clamp (`maxRadians`), 46 RealityLenses preset schema integrity.
- **Head Tracking:** Continuous unwrapped yaw across ±180° boundary (verifying zero One-Euro derivative spike!), 2nd-order angular velocity prediction accuracy, landscape coordinate-axis remapping, no-gyro optical flow stability, recenter offset math.
- **Hand Tracking & Gestures:** Decomposed One-Euro jitter suppression (still-hand jitter target `< 1 mm` equivalent normalized variance), pinch hysteresis + 2-frame release latch + fist guard, aim-freeze-on-pinch preventing cursor jump, index-finger poke crossing & 150 ms debounce, palm-menu normal + hold duration, two-hand scale ratio, tracking-loss coasting + **mandatory forced release** (proving objects are never permanently stuck grabbed).
- **Spatial Window Manager:** Single/Dual/Triple/Stacked/Cinema/Custom layout solver, move/resize/min/max/pin/surface-attach/head-follow state transitions, serialization & round-trip persistence.
- **Places & Environments:** All 26 required environments present across Natural (10), Luxury (7), and Atmospheric (9) categories; valid asset paths, audio soundscape IDs, lighting presets, and quality LOD mapping.
- **VR Arcade Game Engines:** Deterministic tests for every rebuilt game's core engine (collision detection, scoring, combo/XP, win/lose conditions, difficulty scaling, pause, clean state reset on restart).
- **Phone Link & App Compatibility:** Pairing PIN validation, frame header encode/decode round-trip, app compatibility classifier (Native Spatial / Web Spatial / Shizuku Ready / DRM Protected / External Fallback).
- **Voice Command & Localization Logic:** English, বাংলা, and Banglish intent parsing across all rebuilt destinations and places.

### Layer 2 — Android `:app` Unit & Robolectric Tests (`./gradlew :app:testDebugUnitTest`)
- **Localization Completeness Audit Test:** Programmatically parses `res/values/strings.xml` and `res/values-bn/strings.xml` and asserts **100% key parity** (zero missing Bangla translations, zero empty values, matching format specifiers `%s`/`%d`).
- **User Manual Integrity Test:** Asserts all **27 required User Manual guide categories** exist in both English and Bangla, every guide contains non-empty overview, steps, gestures/buttons, example, common mistakes, requirements, and valid contextual route mapping, and search finds guides in both languages.
- **Asset & Shader Integrity Test:** Validates `assets/asset_manifest.json` against actual bundled files in `app/src/main/assets/` (panoramas, thumbnails, models, `hand_landmarker.task`), verifying non-zero sizes, CC0/Original license tags, and GLSL ES 3.00 shader syntax invariants.
- **Room Database & DataStore Tests:** Clean-slate schema creation, Notes/Folders/Window Layouts/Scores/Achievements/History persistence round-trips, and safe settings reset.
- **Recording & Compatibility Tests:** Android 14+ MediaProjection single-use token rejection guard, pause-adjusted duration math, crop UV aspect calculations (`SBS`, `Single Eye`, `16:9`, `9:16`), DeviceCapabilityProbe tier classification (`LOW`/`MEDIUM`/`HIGH`/`ULTRA`) under simulated low-end/mid-range/flagship profiles, ThermalGuard hysteresis transitions.

### Layer 3 — Photorealistic Visual & Asset QA
- Every downloaded Poly Haven panorama and Blender-rendered 360° environment is **visually inspected** via `read_file` before bundling (verifying realism, horizon alignment, lighting quality, zero watermarks/cartoon artifacts, crisp resolution after mobile optimization).
- New original **JIM-VR logo, adaptive icons, and splash assets** are rendered and visually inspected at both full resolution and small launcher sizes.

### Layer 4 — Build, Lint & Packaging Verification
- `./gradlew :core:test :app:testDebugUnitTest` (0 failures, 0 skipped critical tests)
- `./gradlew :app:assembleDebug` (clean debug APK built & verified)
- `./gradlew :app:assembleRelease` (clean signed release APK built using local/CI keystore & verified via `apksigner verify` when signing credentials exist)
- APK size & asset budget audit via zip inspection (checking uncompressed `.task`, compressed WebP/JPEG panoramas, zero unused legacy Firebase/drawable bloat).

### Layer 5 — Physical-Device Verification Plan (Explicitly Separated)
A structured physical-device test checklist is delivered in `docs/TESTING/DEVICE_QA_CHECKLIST.md` for running on low-end (2–3 GB RAM, no-gyro), mid-range (4–6 GB RAM, 60 Hz), and flagship (8–12 GB RAM, 90–120 Hz, ARCore) handsets, capturing `FrameMetricsAggregator` p50/p95/p99 frame times, `dumpsys gfxinfo` jank %, thermal curves, and real VR Box optical comfort.
