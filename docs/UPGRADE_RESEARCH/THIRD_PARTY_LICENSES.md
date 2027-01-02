# Third-Party Licenses & Attribution Register — JIM-VR v3.0.0

This register records every upstream open-source foundation, runtime library, font, and CC0/public-domain media asset integrated into **JIM-VR v3.0.0**, together with its license and upstream source.

> **Project License:** **JIM-VR v3.0.0** is licensed under the **GNU General Public License v3.0 (GPL-3.0)** (see root [LICENSE](../../LICENSE)) because its native OpenGL ES 3.0 spatial engine derives directly from **Loomis VR** (GPL-3.0).

---

## 1. Upstream Spatial Engine Foundation

| Project | Role in JIM-VR v3.0.0 | License |
|---|---|---|
| **Loomis VR** (`com.loomis.stream`) | Base OpenGL ES 3.0 stereo renderer, curved glass `Panel`/`Window3D` framework, `LensGeometry`, `PinchDetector`, `FingerTap`, `Keyboard`, `Room`/`RoomMap`/`SpatialStore`, `PcStream`/`PcWindow`, and optional Shizuku `AppWindow`/`ShellService`. Extended in JIM-VR with crash-proof API 26–36 compatibility, 3-tier `SafeEglConfigChooser`, no-gyro sensor fallback, MediaPipe `NativeCrashGuard`, Zero-Shizuku `WebWindow3D` & `CinemaWindow3D`, 26 animated 360° shaders, bilingual EN/বাংলা VisionOS UI, and 4 real stereo 3D OpenGL ES 3.0 hand-tracked VR games. | GNU General Public License v3.0 (GPL-3.0) |

## 2. Software Libraries (Runtime & Build)

| Library | Artifact / Upstream | License |
|---|---|---|
| AndroidX Core KTX, Activity KTX, CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`) | `androidx.*` — https://source.android.com | Apache License 2.0 |
| Kotlin Standard Library | `org.jetbrains.kotlin*` — https://kotlinlang.org | Apache License 2.0 |
| Google MediaPipe Tasks Vision & Hand Landmarker Model (`hand_landmarker.task`) | `com.google.mediapipe:tasks-vision:1.0.0` — https://github.com/google-ai-edge/mediapipe | Apache License 2.0 |
| Google ARCore SDK for Android (opt-in Room mode) | `com.google.ar:core:1.50.0` — https://github.com/google-ar/arcore-android-sdk | Apache License 2.0 |
| Shizuku API (Optional Advanced Phone App Bridge) | `dev.rikka.shizuku:api`, `provider` (`13.1.5`) — https://github.com/RikkaApps/Shizuku-API | Apache License 2.0 |
| JUnit 4 (Unit Testing) | `junit:junit:4.13.2` — https://junit.org | Eclipse Public License 1.0 |

## 3. Typography (Bundled Open-Source Fonts — Zero Proprietary Fonts)

All proprietary Apple `sf_pro_*.otf` font assets from upstream were removed and replaced with SIL OFL 1.1 open-source typefaces:

| Font Family | Bundled File | License |
|---|---|---|
| **Inter** | `app/src/main/res/font/inter.ttf` | SIL Open Font License 1.1 |
| **Hind Siliguri** (Bangla + Latin) | `app/src/main/res/font/hind_siliguri.ttf` | SIL Open Font License 1.1 |
| **Space Grotesk** | `app/src/main/res/font/space_grotesk.ttf` | SIL Open Font License 1.1 |

## 4. Photorealistic 360° Environments (CC0 / Public Domain)

All 26 photorealistic 2048×1024 360° panoramas (`app/src/main/assets/environments/*.webp`) and 26 preview thumbnails (`app/src/main/assets/previews/*.jpg`) are sourced from **Poly Haven** (`https://polyhaven.com`) under **CC0 1.0 Universal (Public Domain)** or original renders created for JIM-VR. Full per-asset provenance is recorded in `app/src/main/assets/asset_manifest.json`.
