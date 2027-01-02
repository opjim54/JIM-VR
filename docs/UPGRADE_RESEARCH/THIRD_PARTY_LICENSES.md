# Third-Party Licenses & Attribution Register — JIM-VR

This register records every open-source library, font, and CC0/public-domain media asset integrated into the rebuilt **JIM-VR** application, together with its verified license and upstream source.

> **Clean-Room Statement:** Reference projects studied during research (HyperXR/HyperMagic [GPL-3.0], Loomis VR [GPL-3.0], PhoneXR [GPL-3.0], Batash VR [Proprietary/Unpublished]) are strictly excluded from JIM-VR source code, assets, and binaries.

---

## 1. Software Libraries (Runtime & Build)

| Library | Artifact / Upstream | License |
|---|---|---|
| AndroidX Core, Activity, Lifecycle, Compose, Material 3, CameraX, Room, DataStore, Media3 ExoPlayer | `androidx.*` — https://source.android.com | Apache License 2.0 |
| Kotlin Standard Library, Coroutines, Serialization | `org.jetbrains.kotlin*` — https://kotlinlang.org | Apache License 2.0 |
| Google MediaPipe Tasks Vision & Hand Landmarker Model (`hand_landmarker.task`) | `com.google.mediapipe:tasks-vision` — https://github.com/google-ai-edge/mediapipe | Apache License 2.0 |
| Google ARCore SDK for Android | `com.google.ar:core` — https://github.com/google-ar/arcore-android-sdk | Apache License 2.0 |
| Google ML Kit Text Recognition | `com.google.mlkit:text-recognition` — https://developers.google.com/ml-kit/terms | Google ML Kit Terms of Service |
| Shizuku API (Optional Advanced Mode) | `dev.rikka.shizuku:api`, `provider` — https://github.com/RikkaApps/Shizuku-API | Apache License 2.0 |
| Coil Image Loading | `io.coil-kt:coil-compose` — https://github.com/coil-kt/coil | Apache License 2.0 |
| OkHttp | `com.squareup.okhttp3:okhttp` — https://github.com/square/okhttp | Apache License 2.0 |

## 2. Typography (Bundled Fonts)

| Font Family | Source | License |
|---|---|---|
| **Space Grotesk** | Florian Karsten / Google Fonts | SIL Open Font License 1.1 |
| **Hind Siliguri** (Bangla + Latin) | Indian Type Foundry / Google Fonts | SIL Open Font License 1.1 |
| **JetBrains Mono** | JetBrains s.r.o. | SIL Open Font License 1.1 |

## 3. Photorealistic 360° Environments & 3D Assets (CC0 / Public Domain)

All external photorealistic panoramas and 3D assets bundled in `app/src/main/assets/` are sourced directly from **Poly Haven** (`https://polyhaven.com`) under **CC0 1.0 Universal (Public Domain)** or authored originally for JIM-VR using Blender 5.3.0 procedural/PBR shaders. Full per-asset provenance, creator credits, source URLs, original/optimized resolutions, and file sizes are recorded in:
- `app/src/main/assets/asset_manifest.json` (generated and verified during Stage 3A asset production).

## 4. Reference Attribution Notes (Research Inspiration Only — No Code Copied)

- **Batash VR** by P-Tanjim: `https://github.com/P-Tanjim/batash-vr` (public UX/documentation analysis only; no source code inspected or copied).
- **HyperXR / HyperMagic**: `https://github.com/mt-VR/HyperXR` (GPL-3.0; clean-room architecture study only).
- **Loomis VR**: `com.loomis.stream` (GPL-3.0; clean-room UX/architecture study only).
- **PhoneXR**: `https://github.com/samrat1games/phonexr` (merged into HyperXR; GPL-3.0; clean-room concept study only).
