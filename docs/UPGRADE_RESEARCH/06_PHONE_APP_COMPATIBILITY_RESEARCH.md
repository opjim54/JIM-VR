# 06 — Android Phone Application Compatibility Research

**Research Date:** 2027-01-02  
**Goal:** Enable JIM-VR users to access ordinary Android phone applications (YouTube, Chrome, Facebook, Messenger, WhatsApp, Instagram, Telegram, Gallery, File Manager, Music, Productivity, etc.) inside JIM-VR's spatial workspace honestly, reliably, and legally — without fake windows or unauthorized security bypasses.

---

## 1. Android OS Technical Reality & Official Platform Constraints

Reviewed against official Android documentation (`ActivityOptions`, Connected Displays, Multi-Display Recommended Practices) and real-world implementations observed in HyperXR and Loomis VR:

1. **Ordinary Unprivileged App Boundary (`VirtualDisplay` + `ActivityOptions.setLaunchDisplayId()`):**
   - Checking `PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS` confirms whether the OS supports multi-display activity launch, **not** whether an arbitrary third-party app may host other apps' activities.
   - Under AOSP `ActivityTaskSupervisor.isCallerAllowedToLaunchOnDisplay`, an ordinary app can only launch **its own** activities onto a `VirtualDisplay` it owns (`OWN_CONTENT_ONLY`). Attempting `startActivity(thirdPartyIntent, options.setLaunchDisplayId(vdId))` raises a **`SecurityException`** because untrusted apps cannot hijack or capture pixels/input of other UIDs' activities.
2. **Android 11+ Package Visibility (`<queries>`):**
   - Without `<queries><intent><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent></queries>` in `AndroidManifest.xml`, `PackageManager.queryIntentActivities()` hides nearly all user-installed apps on API 30+. Legacy JIM-VR omitted `<queries>`, breaking App Library discovery on modern phones.
3. **What Shizuku Legitimately Enables (and What It Cannot):**
   - **Shizuku** (`dev.rikka.shizuku:api` / `provider`, Apache-2.0) binds a `UserService` running under the user-authorized `adb` (`com.android.shell`, UID 2000) context enabled via Wireless Debugging (Android 11+) or USB ADB (Android 7–10) — no root required.
   - Inside a Shizuku shell-privileged `UserService` (especially reliable on Android 11–16; best on Android 13+), shell privileges can create a trusted `VirtualDisplay` attached to JIM-VR's OpenGL `SurfaceTexture`, launch multi-window-compatible third-party apps onto that display (`am start --display <id>`), and inject touch/key events (`InputManager` on that `displayId`).
   - **Hard Limitations Even With Shizuku:**
     - **OEM & Android Version Variance:** Some OEM ROMs (MIUI/HyperOS, ColorOS, FunTouch, OneUI security builds) restrict hidden `DisplayManager` flags or block specific apps on virtual displays.
     - **DRM & `FLAG_SECURE`:** Banking apps, Netflix, Disney+, Prime Video, and DRM-protected streams set `WindowManager.LayoutParams.FLAG_SECURE` or hardware-protected video buffers — Android renders them **solid black** on any virtual display or screen capture. JIM-VR **respects** these protections and never attempts to bypass DRM.
     - **Non-Resizable Apps:** Apps with `resizeableActivity="false"` or fixed-portrait lock may letterbox or refuse freeform scaling.
     - **Reboot Reset:** Wireless Debugging Shizuku stops on phone reboot and must be re-started by the user.
4. **Android 14+ `MediaProjection` Rules (for Companion Phone Link):**
   - Single-use consent per session (`createScreenCaptureIntent()`), mandatory `foregroundServiceType="mediaProjection"`, mandatory `MediaProjection.Callback` registration (`onStop`, `onCapturedContentResize`, `onCapturedContentVisibilityChanged`).

---

## 2. Five-Tier JIM-VR Phone Application Ecosystem Architecture

Rather than pretending every Android app magically embeds without permissions, JIM-VR implements a transparent, five-method architecture where **Zero-Shizuku Native Mode is the default**:

### Method A — Native JIM-VR Spatial Applications (Zero-Shizuku Default, 100% Spatial)
Full first-class spatial windows rendered directly inside JIM-VR's unified workspace (usable in both 2D and stereo SBS VR):
- **Spatial Multi-Tab Browser** (desktop/mobile toggle, bookmarks, history, YouTube web playback, web apps like WhatsApp Web / Telegram Web / Messenger Web / Instagram Web / Docs / Gmail).
- **Spatial Media Player** (local video + audio + direct stream URLs + instant "Send to Cinema Theater").
- **Spatial Gallery & 3D Photos** (Photo Picker, 2D + SBS/360° photo viewer).
- **Spatial File Manager & Download Manager** (SAF + app recordings/exports).
- **Notes** (Room-backed), **Calculator**, **Calendar**, **Clock/Timer/Stopwatch**, **Camera & Onubad OCR Translator**, **3D Air Drawing Studio**, **Music Player**, **Floating Spatial Keyboard**, **System Dashboard & Device Monitor**, **VR Recording Manager**.

### Method B — Installed Android App Discovery & Compatibility Classifier
- Declares proper `<queries>` in `AndroidManifest.xml` for `ACTION_MAIN` + `CATEGORY_LAUNCHER` so all installed apps are genuinely discovered on Android 7–16+.
- Inspects each app's `ActivityInfo` (`resizeMode`, `launchMode`, package category) and device capabilities (`FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS`, Android API level, Shizuku status) to classify every installed app transparently:
  - **Embedded Spatial Ready** (when Optional Shizuku Mode is authorized + compatible API/app)
  - **Spatial Web App Available** (e.g., YouTube, Facebook, Instagram, WhatsApp Web, Telegram Web, Reddit, X, Gmail — opens directly in a floating JIM-VR spatial browser window with zero Shizuku!)
  - **External Launch + Safe Return** (launches native Android app externally with a quick-return notification/shortcut back to JIM-VR)
  - **Protected / DRM Caution** (banking/DRM apps flagged transparently before launch).

### Method C — Optional Advanced Shizuku Mode (Opt-In, Never Forced)
- **Zero-Shizuku remains the default.** Users never see scary root/ADB prompts unless they deliberately open **Settings / Phone Apps → Advanced Spatial App Mode (Shizuku)**.
- Includes a complete **bilingual step-by-step Setup Wizard**:
  1. Checks whether Shizuku is installed, binder alive, and permission granted (`Shizuku.pingBinder()`, `Shizuku.checkSelfPermission()`).
  2. Guides Wireless Debugging setup (Android 11+) or USB ADB setup without root.
  3. Handles `OnBinderDeadListener`, `OnRequestPermissionResultListener`, permission denial, and immediate graceful fallback to Method A / D / E if disconnected.
  4. When active, binds an isolated `ShizukuVirtualDisplayBridge` (`UserService` via AIDL) to host compatible apps inside a resizable floating `SurfaceTexture` window with touch/back/home/keyboard routing and clear DRM/compatibility warnings.

### Method D — JIM-VR Phone Link (Second-Phone / Companion Screen Mirroring over Local Wi-Fi & USB)
- When a user wants to view another Android phone's real apps (WhatsApp, Messenger, games, social feeds) inside a floating VR window **without Shizuku**, JIM-VR ships **both ends inside the same APK**:
  - **VR Receiver Mode (inside JIM-VR Spatial Workspace):** Listens on local Wi-Fi (TCP H.264/JPEG low-latency frame stream + UDP discovery + 4-digit pairing PIN, or USB `adb forward` localhost tunnel), decodes video via hardware `MediaCodec` onto a resizable floating spatial window (portrait or landscape auto-aspect, distance/scale controls, reconnect button, optional audio stream, and touch/keyboard control channel when permitted by companion accessibility/IME mode).
  - **Companion Sender Mode (selectable on a 2nd Android phone running JIM-VR):** Requests fresh Android 14/15-compliant `MediaProjection` consent, captures screen via hardware H.264 `MediaCodec` encoder (adaptive 720p/1080p, 30–60 fps, 4–12 Mbps), streams strictly over LAN/USB with zero internet dependency, and clearly labels itself as **Live Screen Mirroring** (not local app virtualization) with DRM black-screen disclosure.

### Method E — Honest Compatibility Fallback
- For any app that cannot embed (no Shizuku, unsupported API, or `FLAG_SECURE`/DRM restriction):
  - Displays an explicit, beginner-friendly bilingual compatibility sheet explaining **why**, offering one-tap choices:
    1. **Open Web Version in Floating Spatial Window** (when available, e.g., YouTube / Messenger / Instagram / Facebook / Telegram)
    2. **Mirror via Phone Link** (from a second phone)
    3. **Enable Advanced Shizuku Mode** (if supported on Android 11+)
    4. **Open Externally in Android** (with clean state preservation and instant return to JIM-VR).
- **Zero fake app windows ever.**
