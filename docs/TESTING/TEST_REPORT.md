# JIM-VR v2.0.0 — Automated Verification & Build Report

**Date:** 2027-01-02
**Toolchain:** Temurin JDK 17 (`17.0.21.1+2`), Gradle `8.14.3`, Android Gradle Plugin `8.13.2`, Kotlin `2.2.21`, Jetpack Compose BOM `2025.12.00`, Android SDK `36` (`build-tools;36.0.0`)
**Application Identity:** `applicationId = com.aistudio.airxr.vrmkqz` · `namespace = com.jimvr.xr` · `versionCode = 2` · `versionName = 2.0.0` · `minSdk = 24` · `targetSdk = 36`

---

## 1. Automated Test Execution Results

### 1.1 Pure-JVM XR Core Suite (`:core:test`)
- **Command:** `gradle.bat :core:test --rerun :app:testDebugUnitTest --rerun --no-daemon`
- **Outcome:** **11 / 11 PASSED** (0 failures, 0 errors, 0 skipped · Duration: `0.393 s`)

| Test Case | Status | Duration |
|---|---|---|
| `spatialMath_quaternionAndTimewarpClamp` | PASS | 0.001 s |
| `oneEuroFilter_reducesStillJitterDramatically` | PASS | 0.001 s |
| `headTracking_unwrappedAngleHasZeroSeamSpikeAndHonest3Dof` | PASS | 0.006 s |
| `handPipeline_pinchFistGuardAndMandatoryReleaseOnLoss` | PASS | 0.021 s |
| `optics_all46PresetsValidAndUsesBothK1AndK2` | PASS | 0.010 s |
| `spatialWindowManager_layoutsAnchorsAndPersistence` | PASS | 0.138 s |
| `placesCatalog_hasAll26RequiredEnvironments` | PASS | 0.014 s |
| `deviceCompatibility_tierAndThermalHysteresis` | PASS | 0.009 s |
| `phoneAppEcosystem_classifierAndPhoneLinkProtocol` | PASS | 0.013 s |
| `arcade_all9CategoriesCoveredAndEnginesDeterministic` | PASS | 0.045 s |
| `bilingualVoiceAndUserManual_complete27GuidesAndSearch` | PASS | 0.131 s |

### 1.2 Android Robolectric & Packaging Integrity Suite (`:app:testDebugUnitTest`)
- **Outcome:** **7 / 7 PASSED** (0 failures, 0 errors, 0 skipped · Duration: `5.579 s`)

| Test Case | Status | Duration |
|---|---|---|
| `enAndBnStringsHave100PercentKeyAndFormatParity` | PASS | 0.193 s |
| `bundledPhotorealisticAssetsAndManifestAreCompleteAndNonEmpty` | PASS | 0.199 s |
| `recordingFormatMathHandlesAllFourModesAndPauseDuration` | PASS | 0.136 s |
| `spatialAudioMixerMasterMuteSilencesSfxAndAmbienceCompletely` | PASS | 4.202 s |
| `onubadOcrEngineTranslatesCommonEnglishPhrasesOfflineToBangla` | PASS | 0.119 s |
| `localSqliteDbPersistsNotesFoldersScoresAchievementsAndOcrHistory` | PASS | 0.569 s |
| `catalogCompletenessChecksAcrossViewersManualAndArcade` | PASS | 0.160 s |

**Total Automated Tests:** **18 / 18 PASSED (100%)**

### Real Production Bugs Caught & Fixed by Automated Verification
1. **Unescaped apostrophe in `values-bn/strings.xml`** (`rec_empty`) → caught by AAPT2 resource compilation and fixed with typographic quotes.
2. **Eager ML Kit client initialization in `Application.onCreate()`** (`OnubadOcrEngine`) → caught by Robolectric (`MlKitContext has not been initialized`); converted to lazy guarded initialization, speeding up cold start and eliminating crash risk on de-Googled / non-GMS Android builds.
3. **Android 7.0–10.0 SQLite `ON CONFLICT ... DO UPDATE` syntax incompatibility** in `JimVrLocalDb.recordGameScore` → caught by Robolectric SQLite; rewritten using API 24-universal `SELECT` + `insertWithOnConflict(..., CONFLICT_REPLACE)`.

---

## 2. APK Assembly, R8 Minification, Lint & Signature Verification

- **Command:** `gradle.bat :app:assembleDebug :app:assembleRelease --no-daemon`
- **Outcome:** **BUILD SUCCESSFUL** (`exit code 0`, duration `7m 36s`), including `:app:minifyReleaseWithR8` and `:app:lintVitalRelease`.

| Artifact | Path | Verified Size | `apksigner verify` |
|---|---|---|---|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | **132.83 MB** (139,286,587 B) | PASS (`CN=Android Debug`, SHA-256 `65309067...`) |
| Release APK (R8 Minified) | `app/build/outputs/apk/release/app-release.apk` | **110.04 MB** (115,390,447 B) | PASS (local `debug.keystore` fallback; CI signs with `KEYSTORE_BASE64`/`my-upload-key.jks`) |

### `aapt2 dump badging` & Embedded Asset Verification (`app-release.apk`)
- **Package:** `com.aistudio.airxr.vrmkqz`, `versionCode=2`, `versionName=2.0.0`
- **SDK Range:** `minSdkVersion=24`, `targetSdkVersion=36`, `compileSdkVersion=36`
- **Visible Labels:** `application-label='JIM-VR'`, `application-label-bn='JIM-VR'`
- **Main Launcher:** `com.jimvr.xr.MainActivity`
- **Native ABIs:** `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` (universal APK; Google Play App Bundle or per-ABI split drops per-device download size further)
- **Bundled Assets Inside Release APK:**
  - `assets/environments/*.webp`: **26** photorealistic 2048×1024 panoramas
  - `assets/previews/*.jpg`: **26** static 512×256 thumbnails
  - `assets/models/*`: **12** files (3 CC0 photogrammetry glTF models + textures/bins)
  - `assets/hand_landmarker.task`: **7,819,105 bytes**
  - `assets/asset_manifest.json`: **22,561 bytes**

---

## 3. Scope & Honesty Boundary (Physical Hardware QA)

No physical Android phone was attached via `adb devices` in this workstation environment. Therefore:
- **Verified with fresh execution evidence:** All 18 pure-JVM & Robolectric tests, EN↔বাংলা string & format parity, asset bundling, OpenGL/Compose compilation, R8 minification, vital lint, APK signing, and manifest badging.
- **Pending manual execution on physical handsets:** Live 60/90 FPS thermal/frame-pacing profiling, ARCore 6DoF tracking in physical room lighting, real VR Box lens alignment, physical Bluetooth controller pairing, Android 14/15 `MediaProjection` system consent dialog, and two-phone Wi-Fi Phone Link test — see [DEVICE_QA_CHECKLIST.md](DEVICE_QA_CHECKLIST.md).
