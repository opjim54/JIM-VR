# JIM-VR v2.0.0 — Physical Device QA & Field Verification Checklist

> **Honesty Notice:** The automated JVM (`:core:test`) and Android Robolectric (`:app:testDebugUnitTest`) suites verify deterministic math, tracking filters, localization parity, asset bundling, SQLite persistence, audio mute invariants, and APK signing in the build environment. Because no physical Android device was attached via `adb` during build execution, the physical-hardware items below must be executed on real Android handsets before public store distribution.

## 1. Test Device Matrix

| Tier | Representative Device Profile | Expected JIM-VR Behavior |
|---|---|---|
| **Budget / No-Gyro** | 3–4 GB RAM, Android 8–12, no hardware gyroscope | `LOW`/`MEDIUM` tier, `VISUAL_NO_GYRO` / `TOUCH_FALLBACK`, smooth 2D UI, mono & SBS stereo functional |
| **Mid-Range Daily** | 6–8 GB RAM, Android 12–14, Gyro + Rear Camera | `HIGH` tier, `GYRO_3DOF`, MediaPipe Hand Tracking (GPU or CPU XNNPACK), 1080p30 recording |
| **Flagship 90/120Hz** | 12+ GB RAM, Android 14–16, ARCore supported | `ULTRA` tier, optional `ARCORE_6DOF`, display-gated 90Hz mode, 1080p60 / 1440p recording |

## 2. Manual On-Device Verification Steps

1. **Install & Brand Identity**
   - Install signed `app-release.apk` via `adb install -r`.
   - Verify launcher displays the original **JIM-VR** Optic Horizon adaptive icon and visible label **JIM-VR**.
   - Confirm smooth launch splash → 4-step Onboarding Wizard (both English and বাংলা).
2. **Bilingual Parity & Typography**
   - Toggle `English ↔ বাংলা` from the top bar on Home, Places, Cinema, Arcade, Apps, Calibration, Recording, Settings, and User Manual.
   - Verify Bengali script renders cleanly in Hind Siliguri with zero clipped buttons or overflow.
3. **OpenGL ES 3.0 Stereo & Photorealistic Places**
   - Launch `Enter Spatial VR` (SBS Stereo) and `360° Mono` across Natural, Luxury, and Atmospheric places (e.g., `Tropical Beach`, `Aurora Borealis`, `Luxury Cinema`, `Rainy Night Room`, `Deep Space`).
   - Verify smooth equirectangular seam continuity (zero vertical seam artifact), animated weather/aurora/caustics, and responsive `Recenter`.
   - Test with a real VR Box (e.g., Shinecon G10 / VR Box 2.0) and verify Calibration Center IPD/k1/k2 adjustments.
4. **Hand Tracking, Gaze & Controllers**
   - Remove VR Box front camera cover in well-lit room; verify MediaPipe hand detection, pinch click, open-palm HUD toggle, and clean release when hand leaves camera FOV.
   - Pair a Bluetooth gamepad or VR Box remote; verify live input detection in Controller Center and `Volume Down` recenter shortcut.
5. **VR Cinema Theater**
   - Pick a local MP4 video via Android document picker; verify hardware-decoded playback on curved virtual screen with Cinema Room Acoustics Reverb.
   - Toggle `FLAT_2D`, `CURVED_2D`, `SBS_3D`, `OU_3D`, `VR_180`, `VR_360` and pause/resume controls.
6. **Phone App Ecosystem & Phone Link**
   - Verify all 11 built-in native spatial panes (WebView Browser, SQLite Notes, Calculator, Clock/Stopwatch/Timer, Calendar, Onubad OCR, Photo Picker Gallery, Files, Ambient Music, Floating Keyboard, System Monitor).
   - Verify Installed Apps scan shows honest badges (`Spatial Web Ready`, `DRM Protected`, `External App`).
   - Test **Phone Link** between two Android phones on the same Wi-Fi LAN (VR Receiver PIN → Companion Sender MediaProjection mirror).
   - Optionally verify Shizuku Setup Wizard detection when Shizuku is installed/running vs absent.
7. **VR Recording (Android 14 & 15 Compliance)**
   - Start recording in `9:16 Vertical`, `16:9 Landscape`, `Single Eye`, and `SBS Stereo`.
   - Pause for 5 seconds, resume for 5 seconds, stop → confirm saved clip in `Movies/JIM VR` plays, shares, and deletes only after confirmation dialog.
   - Start a second recording session → confirm fresh MediaProjection consent prompt appears without crashing.
8. **Thermal & Long-Session Stability (20 Minutes)**
   - Run 20 minutes continuous Spatial VR + Hand Tracking; confirm thermal badge updates honestly and frame delivery stays smooth without ANRs or memory leaks.
