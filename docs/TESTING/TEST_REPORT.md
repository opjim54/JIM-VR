# JIM-VR v3.0.0 — Automated Verification & Build Report

**Date:** 2027-01-02
**Toolchain:** Temurin JDK 17 (`17.0.21.1+2`), Gradle `8.14.3`, Android Gradle Plugin `8.13.2`, Kotlin `2.2.21`, Android SDK `36` (`build-tools;36.0.0`)
**Application Identity:** `applicationId = com.aistudio.airxr.vrmkqz` · `namespace = com.jimvr.xr` · `versionCode = 3` · `versionName = 3.0.0` · `minSdk = 26` · `targetSdk = 35` · `compileSdk = 36`

---

## 1. Automated Unit Test Suite (`:app:testDebugUnitTest`)

- **Command:** `gradle.bat :app:testDebugUnitTest --rerun --no-daemon --stacktrace`
- **Outcome:** **7 / 7 PASSED** (`0` failures, `0` errors, `0` skipped · Suite duration: `0.103 s`, Gradle build duration: `1m 19s`, exit code `0`)

| Test Case (`com.jimvr.xr.JimVrSpatialTests`) | Status | Duration |
|---|---|---|
| `lensGeometry_distortionIsSymmetricMonotonicAndBounded` | PASS | 0.008 s |
| `pinchDetector_requiresTwoFramesHysteresisAndToleratesBriefLoss` | PASS | 0.009 s |
| `headTracker_quaternionIntegrationAndMatrixOrthonormality` | PASS | 0.009 s |
| `thermalGuard_hysteresisAndStatusEscalation` | PASS | 0.002 s |
| `pcStreamProtocol_addressParsingSizingAndNalScanning` | PASS | 0.010 s |
| `environmentCatalogAndBundledAssetsAreCompleteAndLicenseClean` | PASS | 0.062 s |
| `vrGameModesIncludeAllFourStereo3dGames` | PASS | 0.001 s |

---

## 2. APK Assembly, R8 Minification, Vital Lint & Signature Verification

- **Command:** `gradle.bat :app:assembleDebug :app:assembleRelease --no-daemon --stacktrace`
- **Outcome:** **BUILD SUCCESSFUL** (`exit code 0`, duration `3m 54s`), including `:app:minifyReleaseWithR8` and `:app:lintVitalRelease`.

| Artifact | Path | Verified Size | `apksigner verify` |
|---|---|---|---|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | **53.29 MB** (55,873,699 B) | **PASS** (`exit 0`, `CN=Android Debug`, SHA-256 `65309067...`) |
| Release APK (R8 Minified) | `app/build/outputs/apk/release/app-release.apk` | **35.70 MB** (37,431,627 B) | **PASS** (`exit 0`, local debug fallback; CI signs with `KEYSTORE_BASE64`) |

### `aapt2 dump badging` & Embedded Asset Verification (`app-release.apk`)
- **Package:** `com.aistudio.airxr.vrmkqz`, `versionCode='3'`, `versionName='3.0.0'`
- **SDK Range:** `minSdkVersion='26'`, `targetSdkVersion='35'`, `compileSdkVersion='36'`
- **Visible Label:** `application-label='JIM-VR'` (consistent across all locales)
- **Main Launcher:** `com.jimvr.xr.StartActivity`
- **Native ABIs:** `arm64-v8a`, `armeabi-v7a`
- **Bundled Assets Verified Inside `app-release.apk`:**
  - `assets/environments/*.webp`: **26** photorealistic 2048×1024 360° panoramas
  - `assets/previews/*.jpg`: **26** preview thumbnails
  - `assets/hand_landmarker.task`: **7,819,105 bytes**
  - Proprietary Apple `sf_pro*` files: **0** (replaced with SIL OFL `inter.ttf`, `hind_siliguri.ttf`, `space_grotesk.ttf`)

---

## 3. Scope & Honesty Boundary (Physical Hardware QA)

No physical Android phone was connected via `adb devices` in this workstation environment. Therefore:
- **Verified with fresh execution evidence:** All 7 spatial unit tests, Kotlin/AIDL compilation, R8 minification, `lintVitalRelease`, `apksigner verify` on both Debug and Release APKs, `aapt2 dump badging`, and embedded asset/license integrity inside the packaged APK.
- **Pending manual check on your physical Android phone:** Live launch in both **Start VR (Headset Stereo)** and **Single Screen (Phone Check Mode)**, bare-hand tracking latency & Katana slicing responsiveness in `Kopa Katana 3D`, live YouTube/Browser `WebView` rendering inside 3D windows, local video playback in Cinema Hall, and thermal pacing over extended play — see [DEVICE_QA_CHECKLIST.md](DEVICE_QA_CHECKLIST.md).
