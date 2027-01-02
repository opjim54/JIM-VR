# 08 — License, Security & Third-Party Attribution Audit

**Audit Date:** 2027-01-02  
**Primary Product:** JIM-VR (`https://github.com/opjim54/JIM-VR`) — Owner's Project (All Rights Reserved unless otherwise licensed by owner).

---

## 1. Reference Project License Classification & Clean-Room Boundary

Every reference project inspected during Stage 1/2 was audited at the source `LICENSE` level. Because JIM-VR's repository declares **All Rights Reserved**, **strong copyleft (GPL-3.0 / GPL-2.0 / AGPL-3.0) and proprietary unpublished code are strictly incompatible with direct source reuse.**

| Reference Project | Location / URL | Verified License | Permitted Use in JIM-VR | Strictly Prohibited |
|---|---|---|---|---|
| **HyperXR / HyperMagic** | `reference-projects/HyperXR/` (`https://github.com/mt-VR/HyperXR`) | **GNU GPL-3.0** (`LICENSE`, 674 lines) | Clean-room study of architecture, algorithms, math concepts, and upstream permissive library discovery | Copying any `.kt`, `.cpp`, `.glsl`, `.lua`, `hand_skin.bin`, branding, or GPL assets |
| **Batash VR** | `reference-projects/Batash-VR/` (`https://github.com/P-Tanjim/batash-vr`) | **Proprietary Freeware** (`LICENSE.md`, source unpublished; credit required if sharing/citing) | Visual & functional UX study of publicly observable screenshots, docs, and changelogs | Decompiling APK, redistributing APK/assets, copying branding or proprietary work |
| **Loomis VR** | `reference-projects/Loomis-VR/` (`com.loomis.stream`) | **GNU GPL-3.0** (`LICENSE`, 674 lines) | Clean-room study of visionOS-inspired ergonomics, single-pass mipmap blur concept, and Shizuku/streaming architectures | Copying any `.kt`, `.cs`, `.glsl`, SVG/branding, or bundled media files |
| **PhoneXR** | `reference-projects/PhoneXR/` (`https://github.com/samrat1games/phonexr`, merged into HyperXR) | **GNU GPL-3.0** (`LICENSE`) | Clean-room study of accelerometer lean tracking & mobile XR concepts | Copying any source code or binaries |
| **Meta Quest / Horizon OS** | Official Meta docs (`developers.meta.com`) | Proprietary / Trademarked | UX ergonomics, window sizing, hand gesture design principles | Copying Meta logos, Horizon branding, proprietary assets, or SDK binaries |
| **Apple Vision Pro / visionOS** | Official Apple HIG (`developer.apple.com`) | Proprietary / Trademarked | Spatial depth, legibility, glass vibrancy, ornament & comfort principles | Copying Apple logos, SF Pro font, copyrighted art, or visionOS branding |

**Workspace Isolation Enforced:**
- `reference-projects/` is isolated outside Gradle (`settings.gradle.kts` never includes it) and listed in `.gitignore` so third-party GPL/proprietary reference files cannot accidentally enter JIM-VR commits or release bundles.
- Production source code in `:core` and `:app` is **100% original clean-room implementation**.

---

## 2. Approved Third-Party Dependencies for Rebuilt JIM-VR

Every library included in the rebuilt JIM-VR uses a permissive open-source or standard Android SDK license compatible with proprietary/All-Rights-Reserved distribution:

| Dependency / Asset | Upstream Source | License | Attribution / Obligation | Commercial & Redistribution Safe? |
|---|---|---|---|---|
| **AndroidX (Core, Activity, Lifecycle, Compose, CameraX, Room, DataStore, Media3 ExoPlayer)** | Google / AOSP (`maven.google.com`) | **Apache-2.0** | Include Apache-2.0 notice in `THIRD_PARTY_LICENSES.md` and About screen | Yes |
| **Kotlin Stdlib, Coroutines, Serialization** | JetBrains (`mavenCentral`) | **Apache-2.0** | Retain Apache-2.0 notice | Yes |
| **MediaPipe Tasks Vision (`1.0.0`) & `hand_landmarker.task`** | Google AI Edge (`developers.google.com/mediapipe`) | **Apache-2.0** | Retain Apache-2.0 notice | Yes |
| **Google ARCore SDK (`1.50.0`)** | Google (`developers.google.com/ar`) | **Apache-2.0** | Optional runtime integration; comply with ARCore user disclosure | Yes |
| **Google ML Kit Text Recognition (`16.0.1`)** | Google (`developers.google.com/ml-kit`) | **ML Kit Terms of Service** | Disclose on-device OCR + Google usage telemetry in Privacy/Manual | Yes (within ML Kit ToS) |
| **Shizuku API (`dev.rikka.shizuku:api` & `provider:13.1.5`)** | RikkaApps (`github.com/RikkaApps/Shizuku-API`) | **Apache-2.0** | Optional advanced mode only; user installs Shizuku separately | Yes |
| **Coil Compose (`2.7.0`)** | Coil Contributors | **Apache-2.0** | Retain Apache-2.0 notice | Yes |
| **OkHttp (`4.12.0`)** | Square | **Apache-2.0** | Retain Apache-2.0 notice | Yes |
| **JUnit 4 (`4.13.2`) / Robolectric** (test-only) | Eclipse Public License 1.0 / MIT | Test-only (not packaged in APK) | N/A for APK distribution | Yes |
| **Poly Haven 360° HDRIs & 3D Photogrammetry Models** | `https://polyhaven.com` (via official public API) | **CC0 1.0 Universal (Public Domain)** | No legal obligation; voluntary creator credit logged in `asset_manifest.json` & `THIRD_PARTY_LICENSES.md` | Yes |
| **NASA 3D / Planetary Textures** (if bundled) | `https://science.nasa.gov/3d-resources/` | **NASA Media Usage Guidelines (Public Domain / U.S. Gov Work)** | Credit NASA; no endorsement implied | Yes (non-endorsement rule respected) |
| **Google Fonts: Space Grotesk, Hind Siliguri, JetBrains Mono** | Google Fonts (`fonts.google.com`) | **SIL Open Font License 1.1 (OFL-1.1)** | Include OFL-1.1 notice; never sell fonts standalone | Yes |
| **Original JIM-VR Logo, Icons, Shaders, Procedural Audio, Blender 360° Renders** | Authored originally for JIM-VR | **JIM-VR Original (All Rights Reserved)** | Original brand assets | Yes |

### Explicitly Rejected Libraries (License or Bloat Reasons)
- **FFmpeg GPL builds**, **NewPipeExtractor (GPL-3.0)**, **Pojlib (LGPL-3.0)**, **QuickNES/Gambatte/DOSBox (GPL-2.0)**, **OpenMVS (AGPL-3.0)** — rejected to prevent copyleft contamination.
- **SF Pro / Apple System Fonts** — proprietary Apple license; rejected.
- **Unused Legacy Dependencies** (`firebase-bom`, `firebase-ai`, `firebase-appcheck`, `google-services`, `retrofit`, `moshi`, `secrets-gradle-plugin`) — removed to cut APK size, permissions, and attack surface.

---

## 3. Security & Privacy Review

1. **Zero Silent Privilege Escalation:** Shizuku is strictly opt-in, disabled by default, requires explicit user activation and permission grant, and gracefully degrades if disconnected or denied.
2. **DRM & Secure Surface Compliance:** JIM-VR never circumvents `FLAG_SECURE`, Widevine DRM, or `MediaProjection` consent. Protected windows render blank/blocked per Android security policy and display a transparent compatibility notice.
3. **Android 14/15 `MediaProjection` Compliance:** Every recording or Phone Link sender session requests a fresh single-use user consent intent, runs inside a properly typed foreground service (`mediaProjection`), registers `MediaProjection.Callback` (`onStop`, `onCapturedContentResize`, `onCapturedContentVisibilityChanged`), and tears down immediately upon lock or stop chip.
4. **Network Security:** `usesCleartextTraffic="false"` in Manifest; local LAN Phone Link binds explicitly to private RFC1918/loopback subnets with explicit pairing PIN/session code rather than open unauthenticated UDP sockets.
5. **Minimal Permissions:** Runtime permissions (Camera, Microphone, Notifications) are requested **just-in-time** with plain bilingual pre-permission explanations; core 2D UI, Manual, Settings, and non-camera features operate without granting Camera or Mic.
