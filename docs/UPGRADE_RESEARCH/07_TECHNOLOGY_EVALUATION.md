# 07 — Technology & Rendering Stack Evaluation

**Evaluation Date:** 2027-01-02  
**Objective:** Select the optimal, cleanest, highest-FPS, broadest-compatibility engineering stack for the clean-slate **JIM-VR** rebuild based on real mobile VR constraints, hardware testing matrix (API 24–36, low-end to flagship Android), and verified reference architecture evidence.

---

## 1. Rendering Stack Selection (Why Legacy Compose-Only SBS Failed)

| Option | Strengths | Fatal / Practical Weaknesses for JIM-VR | Verdict |
|---|---|---|---|
| **Legacy Compose Double-Render + AGSL (`StereoVrWrapper`)** | Fast to prototype 2D cards | Doubles Compose composition/state causing left/right eye desync; zero 3D disparity; no distortion on API 24–32; cannot warp `GLSurfaceView`/`WebView`/`Camera` | **REJECT** |
| **Android XR Jetpack SceneCore** | Official Google stack for dedicated XR headsets (Galaxy XR, XR glasses) | Requires Android XR OS runtime on dedicated XR hardware; does **not** run on ordinary Android smartphones in a VR Box | **NOT APPLICABLE** for smartphone VR Box (keep API architecture future-ready) |
| **Unity / Unreal Engine** | Heavyweight 3D toolsets | 80–200 MB base binary bloat; breaks native Android app multitasking, Compose accessibility, Bangla text rendering, MediaProjection, Shizuku, and rapid Kotlin iteration | **REJECT** |
| **Google Filament + Vulkan** | Desktop-grade PBR glTF renderer | Adds ~15–25 MB native binaries; Vulkan driver bugs on older API 24–28 Mali/PowerVR phones; requires extra integration glue for OES video/camera/VirtualDisplay textures | **DEFER / OPTIONAL** (not required for core 60 FPS stereo pipeline) |
| **Custom OpenGL ES 3.0 Stereo Spatial Compositor + Jetpack Compose 2D Companion & Offscreen Spatial Surfaces** | Works universally across **99%+ Android phones (API 24–36)**; single-pass 360° HDRI/equirectangular skybox with `textureGrad` seam-fix; real-time GLSL animated environments (Gerstner ocean, rain/snow particles, aurora curtains, rotating Earth, volumetric caustics); single-pass mipmap frosted-glass panels; true `k1+k2` Brown-Conrady distortion + chromatic aberration + rotational timewarp on ALL Android versions (7.0–16+); zero eye-state divergence; native `SurfaceTexture` OES binding for ExoPlayer Cinema, Camera Passthrough, Shizuku VirtualDisplays, and Phone Link H.264 streams; `glInvalidateFramebuffer` tile-GPU optimization | Requires clean engineering of GLES shaders, FBOs, input raycasting, and offscreen Compose/Canvas texture rendering | **SELECTED (PRIMARY XR ENGINE)** |

### Key Architectural Decision: Dual-Surface Clean Architecture
1. **Pure-JVM `:core` Module (`com.jimvr.core`)**: Zero Android dependencies — 3D math (`Vec3`, `Quat`, `Mat4`, `Pose`), rotational timewarp, sensor fusion & 2nd-order gyro prediction, no-gyro optical-flow math, decomposed One-Euro hand filters, gesture state machines (pinch, poke, palm menu, drag, two-hand resize, scroll), 46-headset optical distortion solver, 26-environment catalog, rigid-body & arcade game physics/logic, spatial window manager layout solver, Phone Link protocol codec, bilingual search index. Enables **sub-second JVM unit testing** across every critical algorithm!
2. **Android `:app` Module (`com.jimvr.xr`)**:
   - **2D Adaptive Companion / Management Experience (Jetpack Compose Material 3 + Custom JIM-VR Spatial Glass Design System)**: Smooth 60/90/120 Hz browsing of Home, Onboarding, App Library, Places Library, VR Arcade, Cinema setup, Phone Link, Recording Dashboard, Calibration Center, Device Compatibility Scan, Settings, and searchable **USER MANUAL** — 100% usable on phones without VR headsets or gyroscopes!
   - **Native OpenGL ES 3.0 Immersive Stereo XR Engine (`XrSpatialActivity` + `XrSpatialRenderer`)**: Single-source-of-truth state rendered into left/right eye FBOs (or mono viewport when testing in hand without headset!), compositing:
     - **360° Photorealistic Equirectangular Sky Sphere** (CC0 Poly Haven 2K/4K panoramas & Blender 5.3.0 physically-rendered 360° space/underwater/aurora panoramas, with `textureGrad` seam removal)
     - **Real-Time 3D Animated Environment Layers** (GLSL ES 3.00 animated ocean waves & specular path, drifting clouds, 3D GPU snow/rain/ember/star/bubble particle emitters, branching lightning, aurora curtains, rotating 3D Earth sphere)
     - **3D Spatial Windows & Ornaments** (flat & cylindrical curved glass windows with visionOS-inspired spring open/close, bottom grab-bar ornament, resize corner handles, frosted glass tint, hover glow, depth shadows, and OES `SurfaceTexture` binding for Cinema, Camera Passthrough, Shizuku VirtualDisplays, and Phone Link streams)
     - **Post-Process Optical Distortion Pass** (`k1` + `k2` Brown-Conrady lens warp, per-channel R/G/B chromatic aberration, physical IPD-in-mm offset via `xdpi`, rotational timewarp delta matrix, `glFenceSync` ≤1 frame in flight, `glInvalidateFramebuffer` on depth attachment).

---

## 2. Hand Tracking Stack Evaluation

| Component | Decision | Rationale |
|---|---|---|
| **Detector / Landmark Model** | **MediaPipe `HandLandmarker` (`tasks-vision:1.0.0`)** with bundled `hand_landmarker.task` (Apache-2.0, `noCompress`) | Already proven & cached locally; supports 2 hands (21 landmarks each), handedness, and `RunningMode.LIVE_STREAM` automatic frame dropping! |
| **Hardware Acceleration** | **Try `Delegate.GPU` → automatic crash-safe fallback to `Delegate.CPU` (XNNPACK)** guarded by `NativeCrashGuard` SharedPreferences sentinel | Delivers 20–35% lower latency (~12 ms vs ~17 ms) on supported Adreno/Mali GPUs while never crashing low-end phones with broken GL delegates |
| **Frame Pipeline** | CameraX `ImageAnalysis` capped at `640×480` (`STRATEGY_KEEP_ONLY_LATEST`) + single worker thread + dynamic thermal-aware frame pacing (15–30–45 Hz) + zero unbounded frame queues | Eliminates legacy full-res CPU conversion bottleneck and respects live thermal state updates |
| **Filtering & State Machine** | Pure-JVM `:core` **Decomposed One-Euro Filter** (ray-depth heavy smooth + lateral palm medium smooth + finger shape responsive smooth), **Aim Freeze (120 ms)** on pinch onset, **2-frame open latch** + **fist guard**, **500 ms occlusion coasting** then forced safe release (never stuck-grabbed!), **index poke** depth-crossing with 150 ms debounce, **palm-facing hold (420 ms)** radial/navigator menu, **two-hand pinch distance delta** window resize | Eliminates false clicks, cursor jerk on pinch, and permanent stuck grabs on tracking loss |
| **Fallback** | Automatic fallback to **Gaze Dwell (properly ticked by 60 Hz frame clock!) + Hardware Controller / Touch / Volume-Key Click** when rear camera is covered, dark, or phone lacks camera/performance | Honest capability degradation with clear camera-occlusion warning in Calibration & Setup Wizard |

---

## 3. Head Tracking Stack Evaluation

| Hardware Tier | Tracking Mode | Implementation | Honesty Guarantee |
|---|---|---|---|
| **Tier 1: ARCore Certified + Camera Uncovered + Enabled** | **True 6DoF** | ARCore `Session` initialized **inside the GLES 3.0 render thread** with shared GL camera texture (`setCameraTextureName`) + gyro delta prediction + neck pivot model | Only reports `"6DoF (ARCore)"` when `TrackingState.TRACKING` is active |
| **Tier 2: Hardware Gyroscope + Accelerometer** | **Low-Latency 3DoF (+ Optional Lean)** | `TYPE_GAME_ROTATION_VECTOR` (or fused `GYROSCOPE` + `ACCELEROMETER` complementary filter) + proper `Display.rotation` coordinate remapping (`remapCoordinateSystem`) + unwrapped continuous yaw (zero ±180° One-Euro spike!) + 2nd-order angular velocity prediction along landscape-correct axes + recenter | Honestly labeled `"3DoF (Gyroscope)"`; never claims 6DoF |
| **Tier 3: No Hardware Gyroscope** | **No-Gyro Hybrid (Visual Optical Flow + Accel/Mag)** | Compact rotated grayscale block-matching optical flow yaw (strictly honoring `imageProxy.imageInfo.rotationDegrees`, `@Volatile` thread-safe) fused with accelerometer gravity pitch/roll and guarded magnetometer yaw | Honestly labeled `"Visual / No-Gyro Mode (Limited)"` with setup tips |

---

## 4. Media, Audio, Recording & Networking Stack

- **Cinema Playback:** **AndroidX Media3 ExoPlayer (`1.10.1`)** (local files, HLS, DASH, subtitles `.srt`/`.vtt`, multi-audio tracks, playback speed `0.25x–2.0x`) rendering directly to a `SurfaceTexture` inside the GLES 3.0 Spatial Cinema Renderer (Flat, Curved Giant Screen, SBS 3D, OU 3D, VR 180°, VR 360° with real ambient theater light reaction!).
- **Spatial Audio:** Single shared application-scoped `SpatialAudioMixer` using pooled non-blocking `SoundPool` + streaming low-CPU stereo `AudioTrack` (`MODE_STREAM`) with ILD/ITD directional panning, cinema/room `EnvironmentalReverb` / `PresetReverb` on ExoPlayer's `audioSessionId`, proper `AudioFocus` ducking, and 26 distinct procedural environmental soundscapes. Zero `Thread.sleep` per sound, zero scope leaks, bug-free mute!
- **VR Screen Recording:** Android 14/15-compliant `VrRecordingService` (`foregroundServiceType="mediaProjection|microphone"`), single-use consent enforcement, `MediaProjection.Callback` (`onStop`, `onCapturedContentResize`, `onCapturedContentVisibilityChanged`), hardware EGL crop/aspect transcoder (`SBS`, `Single Eye`, `16:9 Landscape`, `9:16 Vertical`), pause/resume with accurate elapsed-duration tracking, resolution/FPS/bitrate selection gated by `MediaCodecList`, clean `MediaStore` export (`Movies/JIM VR`) + API 24–28 fallback, and background-thread teardown (zero main-thread ANR).
- **Phone Link Streaming:** Local Wi-Fi TCP H.264/Annex-B (hardware `MediaCodec` encode on Sender → hardware `MediaCodec` decode directly to GL `Surface` on Receiver) + UDP LAN beacon + 4-digit pairing PIN + USB `adb forward` localhost transport option, zero internet dependency.
- **Localization Architecture:** Real Android string resources (`res/values/strings.xml` + `res/values-bn/strings.xml`) with `AppCompatDelegate.setApplicationLocales()` / runtime Locale context wrapper so **every screen, button, dialog, error, notification, and all 27 USER MANUAL guides** switch instantaneously between English and বাংলা without resetting app state, paired with **Hind Siliguri** (complete Bengali + Latin glyph coverage in Regular/Medium/Bold) + **Space Grotesk** + **JetBrains Mono**.
