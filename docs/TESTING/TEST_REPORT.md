# JIM-VR v3.0.0 — Automated & Physical Hardware Verification Report

**Date:** 2027-01-02
**Toolchain:** Temurin JDK 17 (`17.0.21.1+2`), Gradle `8.14.3`, Android Gradle Plugin `8.13.2`, Kotlin `2.2.21`, Android SDK `36` (`build-tools;36.0.0`)
**Application Identity:** `applicationId = com.aistudio.airxr.vrmkqz` · `namespace = com.jimvr.xr` · `versionCode = 3` · `versionName = 3.0.0` · `minSdk = 26` · `targetSdk = 35` · `compileSdk = 36`

---

## 1. Automated Unit Test Suite (`:app:testDebugUnitTest`)

- **Command:** `gradle.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --no-daemon --stacktrace`
- **Outcome:** **7 / 7 PASSED** (`0` failures, `0` errors, `0` skipped · exit code `0`)

| Test Case (`com.jimvr.xr.JimVrSpatialTests`) | Status |
|---|---|
| `lensGeometry_distortionIsSymmetricMonotonicAndBounded` | PASS |
| `pinchDetector_requiresTwoFramesHysteresisAndToleratesBriefLoss` | PASS |
| `headTracker_quaternionIntegrationAndMatrixOrthonormality` | PASS |
| `thermalGuard_hysteresisAndStatusEscalation` | PASS |
| `pcStreamProtocol_addressParsingSizingAndNalScanning` | PASS |
| `environmentCatalogAndBundledAssetsAreCompleteAndLicenseClean` | PASS |
| `vrGameModesIncludeAllFourStereo3dGames` | PASS |

---

## 2. Signed APK Assembly, R8 Minification & Vital Lint

- **Outcome:** **BUILD SUCCESSFUL** (`exit code 0`), including `:app:minifyReleaseWithR8` and `:app:lintVitalRelease`.
- **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk` (**53.29 MB**, `apksigner verify` PASS)
- **Release APK (R8 Minified):** `app/build/outputs/apk/release/app-release.apk` (**35.70 MB**, `apksigner verify` PASS)
- **`aapt2 dump badging`:** `package='com.aistudio.airxr.vrmkqz'`, `versionCode='3'`, `versionName='3.0.0'`, `minSdkVersion='26'`, `targetSdkVersion='35'`, `application-label='JIM-VR'`, `launchable-activity='com.jimvr.xr.StartActivity'`, `native-code='arm64-v8a' 'armeabi-v7a'`, **26** 360° panoramas, **26** thumbnails, `hand_landmarker.task` (`7,819,105 B`), **0** proprietary `sf_pro` fonts.

---

## 3. Physical Android Device Live Verification (ADB USB)

- **Tested Device:** **Realme `RMX3710`** (Android 15 / API 35, MediaTek Helio G88 `mt6768`, Mali-G52 MC2, OpenGL ES 3.2, `1080×2400 @ 480dpi`, `arm64-v8a`)
- **Installed Binary:** `app-release.apk` (`adb install -r -g` → `Success`)

| Live Hardware Scenario | Result | Observed Evidence |
|---|---|---|
| Cold Start (`StartActivity`) | **PASS** | Displayed in `778 ms`, zero crashes, crisp dark UI, `✓ Camera Permission Allowed`, Stereo + Single Screen launch buttons |
| Single Screen (Phone Check Mode) | **PASS** | Locked **58–60.08 FPS** (`15.1–17.8 ms` frame time), photorealistic 360° Sunrise Valley, curved frosted-glass `More` panel + bottom pill dock, MediaPipe `libmediapipe_tasks_jni.so` GPU delegate active on Mali-G52 MC2 |
| Instant `Places` 360° Switching | **PASS** | Tapping `Places` → `Starry Night` switched 360° world instantaneously to Milky Way starry canyon at **59 FPS** |
| Animated Luxury Cinema Hall + Zero-Shizuku YouTube | **PASS** | Tapping `Cinema` switched surroundings immediately to Luxury Cinema Hall with elevated gold-framed 3D screen & Cinema Media Control Bar; tapping `YouTube` dismissed welcome card and opened live `m.youtube.com` 3D `WebView` with top toolbar & side controls (zero Shizuku) |
| Real 3D `Kopa Katana 3D` Game + Slicing | **PASS** | Swinging across flying 3D glowing cubes sliced targets cleanly into spinning 3D halves + 3D cyan sparks + floating multi-tone orange/amber 3D sky lanterns; live score climbed cleanly to `2100` (`x7` combo) |
| Headset Stereo VR (`Start VR`) | **PASS** | Dual-eye barrel-distorted stereo rendering at **55–60.06 FPS**, zero crashes, zero accidental startup gaze-dwell clicks |

### Real-Hardware Bugs Caught & Fixed During Live Device Testing
1. **3D Games World-Axis Spawning (`VrGames3D.kt`):** Targets previously spawned along fixed world `-Z`; fixed by locking a player-facing horizontal arena basis (`fwd`, `right`, `arenaYawDeg`) from `headM` on game start so all 4 3D games always spawn directly ahead of your facing direction.
2. **Cinema Screen Elevation & Control Bar Padding (`Scene.kt`):** Raised giant Cinema screen to `8.5°` pitch (fixing an earlier `0.18°` pitch typo), widened the frosted Cinema Media Control Bar (`1.52f`) so `✕` sits cleanly inside the pill, and auto-dismissed the static welcome card when opening YouTube in the theater.
3. **Accidental Center-Icon Gaze Dwell on Open (`Scene.kt`):** Scoped gaze dwell to Headset Stereo VR mode with a `2.2s` startup grace period so holding the phone in Single Screen or just opening Stereo VR never triggers accidental clicks.
