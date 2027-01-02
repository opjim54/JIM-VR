# JIM-VR (v3.0.0) — Spatial XR / VR OS for Android

**JIM-VR** transforms everyday Android smartphones (Android 8.0 – Android 16, API 26–36) into a true 3D **OpenGL ES 3.0 Spatial VR OS** inspired by Apple Vision Pro and Meta Quest — featuring a curved frosted-glass floating dock, instant animated **360° photorealistic environments**, an **Animated Luxury Cinema Hall**, **Zero-Shizuku floating 3D YouTube & Web Browser windows**, **real stereo 3D hand-tracked Katana & VR Arcade games**, **PC Screen Streaming**, and **English ↔ বাংলা** bilingual controls.

## Key Features

- **Crash-Proof Launch Flow (Stereo VR + Single Screen Check Mode):**
  - Clean dark launch screen with one-tap permission setup (`Camera` + `Media/Video`) and two direct launch actions: **Start VR (Headset Stereo)** for VR headsets/Cardboard/VR Box and **Single Screen (Phone Check Mode)** to test every 3D scene, menu, cinema, and game directly on your phone screen.
  - Hardened for real-world Android phones: 3-tier `SafeEglConfigChooser` (16-bit depth + fallback), automatic **Accelerometer + Magnetometer** fallback on no-gyro phones, **MediaPipe `NativeCrashGuard`** (`Delegate.GPU` → `Delegate.CPU` auto-fallback), opt-in ARCore 6DoF Room scanning, and API 26–36 guarded thermal/recording APIs.
- **VisionOS / Meta Quest Floating Curved Glass UI inside VR:**
  - **Bottom Frosted-Glass Pill Dock:** live clock, FPS & hand-tracking latency telemetry, glossy squircle icons (`YouTube`, `Browser`, `Cinema`, `Kopa`, `Apps`, `More`), close/collapse button, and draggable white bottom grab bar.
  - **Floating `More` Panel:** quick access to `Places`, `3D Games`, `Cinema Hall`, `Notes`, `Calculator`, `Clock`, `Keyboard`, `Record`, `PC Screen`, `Lens`, `বাংলা/EN`, `About`, plus `Recenter`, `Tidy Up`, `Settings`, and `Leave`.
  - **Floating VisionOS Keyboard & Wrist Palm Menu:** direct ray/pinch typing into floating YouTube/Browser/Notes windows plus open-palm wrist quick actions.
- **Instant Animated 360° Places (26 Photorealistic Worlds + Live Passthrough):**
  - Tap any photo tile in **Places (`জায়গা`)** to switch the 360° environment around you instantly — from *My Room* live camera passthrough to *Sunrise Valley*, *Starry Night*, *Aurora Sky*, *Cinema Hall*, *Sunset Beach*, *Snow Forest*, *Rainy Room*, *Deep Space*, *Orbit Station*, *Underwater*, *Cyberpunk*, *Sakura Garden*, and 14 more high-res 2048×1024 panoramas with real-time GPU atmospheric shaders (aurora waves, twinkling stars, drifting snow, rain streaks, water shimmer, underwater caustics, lantern glow, and falling sakura petals).
- **Animated Luxury Cinema Hall & Zero-Shizuku Floating YouTube / Browser:**
  - Tapping **Cinema** instantly transforms your surroundings into the animated **Luxury Cinema Hall**, spawns a giant floating 3D `MediaPlayer → SurfaceTexture` screen with local phone video picking, and opens the floating Cinema Media Control Bar (`Vol-/+`, `-10s`, `Play/Pause`, `+10s`, `Pick Video`, `YouTube`, `Dim Hall`, `✕`).
  - **YouTube** and **Browser** render live interactive Android `WebView` instances onto floating 3D `Window3D` surfaces with **zero Shizuku setup required** (complete with Back/Reload/URL/Keyboard/Cinema/Rotate top toolbar, side `+`/`-`/grab buttons, and bottom drag handle).
  - Optional **Shizuku App Bridge** and **Local PC Screen Streaming** (H.264 over Wi-Fi or `usb` via `adb reverse`) remain built in for power users.
- **4 Stereo 3D OpenGL ES 3.0 Hand-Tracked VR Games:**
  - **Kopa Katana 3D:** wield a gleaming 3D metallic hand-tracked Katana over a lantern-lit sunset river, slicing flying 3D glowing cubes into spinning halves with 3D spark bursts, 28 floating 3D sky lanterns, `x8` combo badges, and synthesized stereo SFX (playable with bare-hand tracking OR touch-drag in Single Screen mode).
  - **Space Blaster 3D:** hand-aimed 3D plasma cannon blasting incoming 3D asteroids in Deep Space.
  - **Sky Ring Flight 3D:** fly through glowing golden 3D octagonal sky rings over Sunrise Valley.
  - **Neon Archery 3D:** draw and release parabolic 3D energy arrows at moving bullseyes under the stars.

## Project Structure

- [app/](file:///d:/jim%20vr/app/) — Single-module native OpenGL ES 3.0 Android XR app (`namespace = "com.jimvr.xr"`, `applicationId = "com.aistudio.airxr.vrmkqz"`, `minSdk = 26`, `targetSdk = 35`, `compileSdk = 36`, ABIs `arm64-v8a` + `armeabi-v7a`).
- [app/src/main/assets/](file:///d:/jim%20vr/app/src/main/assets/) — 26 photorealistic 2048×1024 360° `.webp` panoramas, 26 `.jpg` preview thumbnails, and MediaPipe `hand_landmarker.task`.
- [app/src/test/kotlin/com/jimvr/xr/JimVrSpatialTests.kt](file:///d:/jim%20vr/app/src/test/kotlin/com/jimvr/xr/JimVrSpatialTests.kt) — Pure-JVM spatial math, lens optics, pinch hysteresis, thermal guard, PC stream protocol, and bundled asset integrity tests.
- [docs/TESTING/TEST_REPORT.md](file:///d:/jim%20vr/docs/TESTING/TEST_REPORT.md) — Verified build, test, lint, and APK signing report.

## Build & Test

Requires JDK 17, Android SDK 36 (`compileSdk = 36`), and Gradle 8.14.3:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug :app:assembleRelease
```

## License & Attribution

**JIM-VR v3.0.0** is distributed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE).

- Core OpenGL ES 3.0 spatial windowing, lens distortion, pinch tracking, ARCore room alignment, PC stream protocol, and floating keyboard foundation derived from **Loomis VR** (GPL-3.0).
- Bundled UI typography uses open-source **SIL OFL 1.1** fonts (`Inter`, `Hind Siliguri`, `Space Grotesk`) with zero proprietary system fonts.
- 360° photographic panoramas sourced from CC0 Public Domain (Poly Haven) and bespoke renders; hand tracking powered by MediaPipe Tasks Vision (`Apache-2.0`).
