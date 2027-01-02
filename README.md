# JIM-VR v5.0.0 — 4K Spatial XR / VR OS for Android

**JIM-VR v5.0.0** is a native **OpenGL ES 3.0 4K Spatial VR OS** for Android (Android 8.0 – Android 16, API 26–36) featuring razor-sharp **4K (`4096×2048`) 360° worlds** with **adaptive CAS sharpening**, **anisotropic filtering**, **ACES Filmic Tone Mapping**, **6-tab Settings (Display, VR, Hands, Video, Browser, Perf)**, **360°/180° Mono + SBS + TB stereo VR video**, **Hybrid WebXR browser with Chrome native handoff**, an **8-world Roller Coaster VR mode**, **4K Luxury IMAX Cinema Hall**, **VR Horror Zone**, **Cosmic Bowling 3D**, **Kopa Katana 3D**, and a **10-stage GPU-optimized 12-technique PBR 3D graphics engine**.

## Highlights

- **Razor-Sharp 4K HD (Zero Blur):** Dynamic `4096×2048` texture pipeline across **31 photorealistic 360° worlds** (18 native 4K WebP panoramas + live camera passthrough), enhanced with 4-tap AMD CAS-style Contrast-Adaptive Sharpening and ACES filmic grading.
- **Live 360° Phone Motion Tracking (Both Modes):** Moving or turning your phone rotates smoothly 360° around every Place, Cinema Hall, Horror Room, and Roller Coaster in **both Single Screen and Headset Stereo VR** (plus automatic Accelerometer+Magnetometer no-gyro fallback).
- **4K Luxury IMAX Cinema Hall with Real Seated Audience:** Play **Device Videos**, **YouTube**, or **Web Browser** videos inside a photorealistic theater with real seated moviegoers, volumetric projector haze, screen-bounce lighting, and **1-tap 360°/180° VR Video Immersion** to step right inside VR videos.
- **VisionOS / Meta Quest Floating Spatial OS:** Curved frosted-glass bottom dock (`FPS · ms/f · MB`), 3×6 `JIM-VR Hub`, free 3D window move & **live smooth corner resize handles**, WebXR Hub, Phone Apps (Zero-Shizuku web apps + optional Shizuku native Android windows), PC Screen Mirror, Floating Keyboard, Calculator, Notes, Clock & English ↔ বাংলা UI.
- **9 Full Stereo 3D VR Games, Rides & Horror Experiences:**
  - **Kopa Katana 3D** (Neon Dojo Beat-Cubes rushing straight toward your hand-tracked forged 3D Katana + wet caustic runway + 36 glowing 3D fanush sky lanterns)
  - **Cosmic Bowling 3D** (Reflective maple wood lane + 10 lathed 3D pins + metallic swirling bowling ball + domino pin physics)
  - **Alpine Roller Coaster 3D** (Continuous 3D spline track, towering lift climbs, steep drops, instanced steel towers & 72 3-LOD pine trees)
  - **VR Horror Zone** (*Haunted Asylum*, *Haunted Mansion*, *Cursed Forest* — live head/hand volumetric flashlight, fluorescent flicker, lightning & lurking 3D shadow apparition)
  - **Space Blaster 3D**, **Sky Ring Flight 3D**, and **Neon Archery 3D**
- **10-Stage GPU Optimization & 12-Technique PBR/Post-FX Engine (`MeshPipeline.kt` + `Shaders.kt` + Live `GPU Lab` HUD):**
  - 1. GPU Instancing (`glDrawElementsInstanced` with spatial sectors) · 2. Cached Directional Shadow Map + cheap moving contact shadows · 3. 3-Tier LOD (`LOD0/LOD1/LOD2`) · 4. Half-Resolution Depth-Aware Bilateral Volumetric Fog & Emissive Bloom · 5. 6-Plane Bounding-Sphere Frustum Culling · 6. Hard-Edge Vertex Indexing (`5064 → 1900` corners) · 7. Shared-Shape Material Variants · 8. 16-bit `GL_SHORT` / 8-bit `GL_BYTE` Quantization & Chunking · 9. Compact Delta+ZigZag Mesh Codec (`217 KB → 36 KB`, `1.77 ms` decode) + WebP textures · 10. SplitMix64 Seeded Deterministic Generation.
  - Shaders: Procedural 3D Noise/FBM, Normal Mapping, Roughness Mapping, AO, Soft PCF Shadows, Subsurface Scattering (SSS), Planar Reflections, Water Caustics, Fresnel Rim Light, Volumetric Fog, Emissive Bloom & ACES Filmic Tone Mapping.

## Build & Verify

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

See [TEST_REPORT.md](docs/TESTING/TEST_REPORT.md) for verified automated tests and live **Realme RMX3710 (Android 15)** hardware results.

## License & Attribution

Distributed under **GNU General Public License v3.0 (GPL-3.0)** ([LICENSE](LICENSE)), built on the open-source **Loomis VR** spatial foundation (GPL-3.0), CC0 Poly Haven 4K HDRIs, SIL OFL 1.1 fonts (`Inter`, `Hind Siliguri`, `Space Grotesk`), and MediaPipe Tasks Vision (`Apache-2.0`).
