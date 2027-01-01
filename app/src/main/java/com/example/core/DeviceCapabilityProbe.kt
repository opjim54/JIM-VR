package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.view.Display
import androidx.compose.runtime.Immutable
import com.google.ar.core.ArCoreApk

@Immutable
data class DeviceCapabilitiesReport(
    val manufacturer: String = Build.MANUFACTURER,
    val model: String = Build.MODEL,
    val androidVersion: String = Build.VERSION.RELEASE ?: "?",
    val sdkInt: Int = Build.VERSION.SDK_INT,
    val supportedAbis: String = Build.SUPPORTED_ABIS.joinToString(", "),
    val totalRamMb: Long = 0L,
    val availRamMb: Long = 0L,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val screenWidthPx: Int = 0,
    val screenHeightPx: Int = 0,
    val maxRefreshRate: Float = 60f,
    val supports90Hz: Boolean = false,
    val supportsAgslShaders: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
    val hasGyro: Boolean = false,
    val hasRotationVector: Boolean = false,
    val hasAccel: Boolean = false,
    val hasMag: Boolean = false,
    val cameraCount: Int = 0,
    val hasFrontCamera: Boolean = false,
    val hasBackCamera: Boolean = false,
    val arCoreStatus: String = "Checking…",
    val arCore6DofSupported: Boolean = false,
    val mediaPipeModelReady: Boolean = false,
    val maxEncoderWidth: Int = 1280,
    val maxEncoderHeight: Int = 720,
    val supports1080pRec: Boolean = false,
    val supports1440pRec: Boolean = false,
    val supports60FpsRec: Boolean = false,
    val recommendedQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
) {
    val trackingSummaryEn: String
        get() = when {
            arCore6DofSupported -> "6DoF (ARCore) + 3DoF Gyro"
            hasGyro || hasRotationVector -> "3DoF (Hardware Gyroscope)"
            hasAccel && cameraCount > 0 -> "3DoF (Camera Optical Flow + Accel)"
            hasAccel && hasMag -> "3DoF (Accelerometer + Magnetometer)"
            else -> "Limited (Accelerometer Fallback)"
        }

    val trackingSummaryBn: String
        get() = when {
            arCore6DofSupported -> "6DoF (ARCore) + 3DoF জাইরো"
            hasGyro || hasRotationVector -> "3DoF (হার্ডওয়্যার জাইরোস্কোপ)"
            hasAccel && cameraCount > 0 -> "3DoF (ক্যামেরা + অ্যাক্সেল)"
            hasAccel && hasMag -> "3DoF (অ্যাক্সেল + ম্যাগনেটোমিটার)"
            else -> "সীমিত (অ্যাক্সেল ফলব্যাক)"
        }
}

/**
 * Honestly probes actual hardware capabilities — never assumes 6DoF, 90 Hz,
 * or 1440p encoding when the phone does not report support.
 */
object DeviceCapabilityProbe {
    fun probe(context: Context): DeviceCapabilitiesReport {
        val app = context.applicationContext
        val sm = app.getSystemService(SensorManager::class.java)
        val am = app.getSystemService(ActivityManager::class.java)
        val dm = app.getSystemService(DisplayManager::class.java)
        val cm = app.getSystemService(CameraManager::class.java)

        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(memInfo) }
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)

        val metrics = app.resources.displayMetrics
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val maxHz = runCatching {
            display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: display?.refreshRate ?: 60f
        }.getOrDefault(60f)

        val hasGyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
        val hasRotVec = sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null ||
            sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
        val hasAccel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        val hasMag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null

        var cameraCount = 0
        var hasFront = false
        var hasBack = false
        runCatching {
            val ids = cm?.cameraIdList.orEmpty()
            cameraCount = ids.size
            for (id in ids) {
                val facing = cm?.getCameraCharacteristics(id)
                    ?.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING)
                if (facing == android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT) hasFront = true
                if (facing == android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK) hasBack = true
            }
        }

        val (arStatus, arSupported) = runCatching {
            when (ArCoreApk.getInstance().checkAvailability(app)) {
                ArCoreApk.Availability.SUPPORTED_INSTALLED -> "Installed (6DoF ready)" to true
                ArCoreApk.Availability.SUPPORTED_APK_TOO_OLD -> "Update required (ARCore)" to false
                ArCoreApk.Availability.SUPPORTED_NOT_INSTALLED -> "Supported (install Play Services for AR)" to false
                ArCoreApk.Availability.UNKNOWN_CHECKING -> "Checking availability…" to false
                ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE -> "Not supported (3DoF only)" to false
                else -> "Unavailable (3DoF only)" to false
            }
        }.getOrDefault("Unavailable (3DoF only)" to false)

        val modelReady = runCatching {
            app.assets.open("hand_landmarker.task").use { it.available() >= 0 }
        }.getOrDefault(false)

        var maxW = 1280
        var maxH = 720
        var supports60Rec = false
        runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (info in list.codecInfos) {
                if (!info.isEncoder) continue
                if (!info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }) continue
                val caps = info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).videoCapabilities ?: continue
                maxW = maxOf(maxW, caps.supportedWidths.upper)
                maxH = maxOf(maxH, caps.supportedHeights.upper)
                if (caps.isSizeSupported(1920, 1080)) {
                    val fpsRange = caps.getSupportedFrameRatesFor(1920, 1080)
                    if (fpsRange.upper >= 59.0) supports60Rec = true
                }
            }
        }

        val recommended = when {
            totalRamMb >= 7500L && Build.VERSION.SDK_INT >= 33 && maxHz >= 88f -> GraphicsQuality.ULTRA
            totalRamMb >= 5000L && Build.VERSION.SDK_INT >= 30 -> GraphicsQuality.HIGH
            totalRamMb >= 3000L -> GraphicsQuality.MEDIUM
            else -> GraphicsQuality.LOW
        }

        return DeviceCapabilitiesReport(
            totalRamMb = totalRamMb,
            availRamMb = availRamMb,
            screenWidthPx = metrics.widthPixels,
            screenHeightPx = metrics.heightPixels,
            maxRefreshRate = maxHz,
            supports90Hz = maxHz >= 88f,
            hasGyro = hasGyro,
            hasRotationVector = hasRotVec,
            hasAccel = hasAccel,
            hasMag = hasMag,
            cameraCount = cameraCount,
            hasFrontCamera = hasFront,
            hasBackCamera = hasBack,
            arCoreStatus = arStatus,
            arCore6DofSupported = arSupported,
            mediaPipeModelReady = modelReady,
            maxEncoderWidth = maxW,
            maxEncoderHeight = maxH,
            supports1080pRec = maxW >= 1920 && maxH >= 1080,
            supports1440pRec = maxW >= 2560 && maxH >= 1440,
            supports60FpsRec = supports60Rec,
            recommendedQuality = recommended,
        )
    }
}
