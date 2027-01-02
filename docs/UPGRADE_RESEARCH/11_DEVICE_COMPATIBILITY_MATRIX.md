# 11 — Broad Android Device Compatibility Matrix & Adaptive Profiles

**Design Principle:** JIM-VR must install cleanly and provide a genuinely usable, crash-free experience across the widest practical spectrum of Android phones (**Android 7.0 API 24 through Android 16 API 36+**, 2 GB RAM budget devices to 16 GB RAM flagships), adapting quality and features transparently via runtime hardware capability probing rather than assuming flagship hardware.

---

## 1. Justified SDK & ABI Policy

| Parameter | Choice | Engineering Justification |
|---|---|---|
| `minSdk` | **24 (Android 7.0)** | Covers >98% of active Android smartphones worldwide, includes OpenGL ES 3.0 baseline, `MediaProjection`, `AudioTrack`, `SensorManager`, and Compose compatibility. |
| `compileSdk` / `targetSdk` | **36 (Android 16)** | Full support for modern foreground service types, Android 14/15 `MediaProjection` callbacks, per-app locales, 90/120 Hz `Display.Mode`, thermal APIs (`PowerManager`), and Android 11+ `<queries>`. |
| **Runtime Feature Gating** | All hardware `<uses-feature>` declared `android:required="false"` | Prevents Play Store / installer filtering on phones lacking gyroscope, ARCore, autofocus camera, or microphone. |

---

## 2. Device Tier Classification & Adaptive Graphics Profiles

Determined automatically at first launch by `DeviceCapabilityScanner` (inspecting RAM, CPU core count, GPU GLES version/renderer string, display refresh rate, sensors, camera focal/FOV characteristics, H.264 encoder limits, and ARCore availability):

| Profile | Typical Hardware Class | Target FPS | Stereo FBO Scale | 360° Env Texture | Animated Effects | Hand Tracking | Head Tracking |
|---|---|---:|---:|---|---|---|---|
| **LOW** | Budget / Legacy (2–3 GB RAM, Helio G35–G85, Snapdragon 4xx/662, API 24–29) | 30–60 FPS (adaptive) | `0.65×` | `1024×512` WebP/JPG | Lightweight shader + 40 particles | Optional CPU 15 Hz (default Gaze/Touch if slow) | 3DoF Gyro or Visual No-Gyro Fallback |
| **MEDIUM** | Mainstream Mid-Range (4–6 GB RAM, Helio G81–G99, Snapdragon 680/695, Dimensity 700, API 30–34) | **60 FPS** | `0.80×` | `2048×1024` WebP/JPG | Animated waves/snow/rain + 90 particles | MediaPipe GPU/CPU 24–30 Hz | 3DoF Gyro (or 6DoF if ARCore certified) |
| **HIGH** | Upper Mid-Range / Gaming (6–8 GB RAM, Snapdragon 7+ Gen 2/870, Dimensity 8100+, API 33–36) | **60–90 FPS** | `0.95×` | `2048×1024` WebP/JPG | Full Gerstner waves, reflections, caustics, 150 particles, shadows | MediaPipe GPU 30–45 Hz (2 hands) | ARCore 6DoF (when enabled) / 3DoF Gyro |
| **ULTRA** | Flagship (12+ GB RAM, Snapdragon 8 Gen 2/3/Elite, Dimensity 9300+, 90–120 Hz AMOLED) | **90 FPS** (display gated) | `1.00×` | `2048×1024` / `4096×2048` | Max detail, full reflections, 200 particles, chromatic lens warp | MediaPipe GPU 45–60 Hz (2 hands) | ARCore 6DoF + Rotational Timewarp |

---

## 3. Feature Availability & Graceful Fallback Matrix

| Feature | Required Capability | Fallback When Missing / Restricted | User Communication |
|---|---|---|---|
| **2D Home, Manual, Settings, App Catalog** | Any Android 7.0+ phone | Always available (100% responsive across compact, tall, tablet, landscape/portrait) | Standard experience |
| **SBS Stereo VR & Lens Distortion** | OpenGL ES 3.0 (API 24+ standard) | Falls back to Mono-VR / 2D fullscreen mode if user has no VR Box | Clear "No Headset? Use Phone-in-Hand Mode" option |
| **6DoF Positional Tracking** | ARCore installed & device certified + uncovered rear camera | Automatically uses 3DoF Gyroscope (or No-Gyro Visual Mode) | Status pill displays exact active mode (`6DoF` / `3DoF` / `No-Gyro`); never falsifies 6DoF |
| **3DoF Rotational Tracking** | Hardware Gyroscope (`TYPE_GYROSCOPE` / `GAME_ROTATION_VECTOR`) | Camera optical-flow yaw + Accelerometer pitch/roll + drag-to-look touch fallback | Explicit badge: "No gyroscope detected — using Camera & Tilt fallback (reduced precision)" |
| **Camera Hand Tracking** | Rear camera + sufficient lighting + uncovered VR Box visor + ≥3 GB RAM | Gaze Dwell (60 Hz ticked) + Touch + Bluetooth Controller + Volume-Key click | Setup Wizard checks camera visibility & warns if VR Box front cover blocks rear lens |
| **Third-Party Android Apps in Spatial Windows** | Optional Shizuku (Android 11+, best Android 13+) + non-DRM app | Method A (Native Spatial Web Apps like YouTube/WhatsApp/Telegram Web) → Method D (Phone Link) → Method E (External Launch + Quick Return) | Transparent compatibility badge per app; zero fake windows |
| **VR Screen Recording** | `MediaProjection` + Hardware H.264 encoder (capped by `MediaCodecList`) | Auto-clamps resolution/FPS to device's verified encoder maximum; disables unsupported 60 FPS/1440p options | Explains Android 14+ per-session consent & DRM black-screen rules |
| **90 FPS Display Mode** | `Display.Mode.refreshRate >= 89.5f` | Locks cleanly to native 60 FPS | Hardware scan displays exact detected display Hz |
| **Thermal Protection** | `PowerManager` thermal status (API 29+) or `BatteryManager` temperature | Steps down hand inference rate (`30→18→10 Hz`), render scale (`-15%`), and particles when device reaches `WARM/HOT/CRITICAL` (1.5°C hysteresis) | Live compact temperature indicator in Spatial Status Pill |

---

## 4. Physical vs. Simulated Verification Disclosure

Because our build environment (`Windows 11`, `adb devices` reports zero attached physical Android handsets at audit time), verification is explicitly separated into:
1. **Verified Automated Tests (JVM + Robolectric):** Pure `:core` math/tracking/gesture/physics/layout/protocol/localization suites + Android Robolectric component/database/compatibility/manual tests executed locally with exact pass counts.
2. **Verified Fresh APK Compilation & Packaging:** `assembleDebug` and `assembleRelease` builds verified with `apksigner` and `aapt2` manifest/resource inspection.
3. **Physical-Device Verification Pending (Explicitly Flagged):** Live camera hand-tracking latency, real ARCore 6DoF drift, physical VR Box optical comfort, Shizuku OEM ROM variance, and thermal ramp over 30-minute sessions require on-device testing on target phones (documented honestly in `docs/TESTING/TEST_REPORT.md` and never claimed as physically run).
