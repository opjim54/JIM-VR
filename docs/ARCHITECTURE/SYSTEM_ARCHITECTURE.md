# JIM-VR v3.0.0 — System Architecture

## Overview

**JIM-VR v3.0.0** is a single-module native **OpenGL ES 3.0** Android Spatial XR/VR OS (`app/`, `namespace = "com.jimvr.xr"`, `applicationId = "com.aistudio.airxr.vrmkqz"`, `minSdk = 26`, `targetSdk = 35`, `compileSdk = 36`), derived from **Loomis VR** (GPL-3.0) and engineered for zero-crash startup across diverse Android hardware.

## High-Level Architecture

```
StartActivity (Dark Launch & One-Tap Permissions)
   ├── [Start VR (Headset Stereo)]      → VrActivity (stereo = true)
   └── [Single Screen (Phone Check)]    → VrActivity (stereo = false)
                                              │
        ┌─────────────────────────────────────┼───────────────────────────────────┐
        ▼                                     ▼                                   ▼
Tracking & Safety Layer           OpenGL ES 3.0 Spatial Renderer         Floating 3D Content
- HeadTracker (3DoF Gyro +        - SafeEglConfigChooser (3-tier)        - WebWindow3D (Zero-Shizuku
  Accel+Mag No-Gyro fallback)     - Gl.Program & Gl.Target (16-bit Z)      offscreen WebView → OES tex)
- CameraFeed (CameraX +           - Environment (26 animated 360°        - CinemaWindow3D (MediaPlayer →
  MediaPipe NativeCrashGuard        WebP skies + GPU shader fx +           SurfaceTexture + picker)
  GPU→CPU + PinchDetector)          live camera passthrough)             - VrGames3D (4 real 3D stereo
- Room / ARCore 6DoF (opt-in)     - Scene (VisionOS frosted-glass          games: Kopa Katana 3D,
- ThermalGuard (1.5°C hyst.)        curved Dock, More, Places,             Space Blaster, Sky Flight,
- DemoRecorder (API 26-36 MP4)      CinemaBar, GameHud, Keyboard,          Neon Archery + GameAudio)
                                    Wrist Menu, Calc/Notes/Clock)        - AppWindow (optional Shizuku)
                                                                         - PcWindow (H.264 TCP/USB)
```

## Crash-Prevention Hardening (API 26–36)

1. **Zero Compose / DataStore / MLKit Startup Overhead:** Native Android Views in `StartActivity` + direct `GLSurfaceView` in `VrActivity` eliminate Compose/MLKit initialization crashes.
2. **`SafeEglConfigChooser` (3-Tier Fallback):** Probes RGBA8888 + 16-bit Depth + `EGL_RECORDABLE_ANDROID` first, gracefully falls back to non-recordable RGBA8888 + 16-bit Depth, and finally to RGBA8888 + 0-bit Depth on legacy Mali/PowerVR GPUs.
3. **No-Gyroscope Sensor Fallback:** `HeadTracker` automatically fuses `TYPE_ACCELEROMETER` + `TYPE_MAGNETIC_FIELD` when `TYPE_GAME_ROTATION_VECTOR` / `TYPE_ROTATION_VECTOR` are absent.
4. **MediaPipe `NativeCrashGuard`:** Persists a crash flag around `Delegate.GPU` creation so if a device's OpenCL/OpenGL delegate triggers a native SIGSEGV, subsequent launches lock cleanly to `Delegate.CPU` (XNNPACK).
5. **Opt-In ARCore Room Scanning:** Defaults to `prefs.room = false` so non-ARCore phones open directly into VR without blocking on Google Play Services for AR checks.
6. **API-Level Guards (`Compat`):** Every API 28/29/30/31 call (`mainExecutor`, `displayRotation`, `WindowInsetsController`, `OnThermalStatusChangedListener`, `MediaStore.IS_PENDING`, `getAttributionSource`) is version-gated.
