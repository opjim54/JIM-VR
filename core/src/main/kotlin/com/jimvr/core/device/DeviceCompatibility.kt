package com.jimvr.core.device

import com.jimvr.core.tracking.HeadTrackingMode
import kotlinx.serialization.Serializable

@Serializable
enum class GraphicsQualityProfile(
    val fboScale: Float,
    val particleCount: Int,
    val targetFps: Int,
    val handIntervalMs: Long,
    val enableChromaticAberration: Boolean,
    val enableBlurGlass: Boolean
) {
    LOW(0.65f, 40, 60, 66L, false, false),
    MEDIUM(0.80f, 85, 60, 40L, true, true),
    HIGH(0.95f, 140, 60, 33L, true, true),
    ULTRA(1.00f, 200, 90, 22L, true, true)
}

@Serializable
enum class ThermalLevel(val labelEn: String, val labelBn: String) {
    COOL("Cool", "স্বাভাবিক"),
    WARM("Warm", "হালকা গরম"),
    HOT("Hot", "গরম"),
    CRITICAL("Critical", "অত্যধিক গরম")
}

@Serializable
enum class FeatureSupportLevel {
    SUPPORTED,
    LIMITED_FALLBACK,
    UNAVAILABLE
}

@Serializable
data class DeviceCapabilitiesSnapshot(
    val manufacturer: String = "Android",
    val model: String = "Device",
    val apiLevel: Int = 34,
    val totalRamMb: Int = 6144,
    val cpuCores: Int = 8,
    val hasGyroscope: Boolean = true,
    val hasAccelerometer: Boolean = true,
    val hasMagnetometer: Boolean = true,
    val hasRearCamera: Boolean = true,
    val hasFrontCamera: Boolean = true,
    val hasMicrophone: Boolean = true,
    val arCoreSupported: Boolean = false,
    val supportsSecondaryDisplays: Boolean = false,
    val shizukuInstalled: Boolean = false,
    val shizukuAuthorized: Boolean = false,
    val maxRefreshRateHz: Float = 60f,
    val maxEncoderHeight: Int = 1080,
    val maxEncoderFps: Int = 60,
    val glesMajorVersion: Int = 3
) {
    val recommendedProfile: GraphicsQualityProfile
        get() = DeviceTierClassifier.classify(this)

    val bestHeadTrackingMode: HeadTrackingMode
        get() = when {
            arCoreSupported && hasRearCamera && hasGyroscope -> HeadTrackingMode.ARCORE_6DOF
            hasGyroscope -> HeadTrackingMode.GYRO_3DOF
            hasRearCamera && hasAccelerometer -> HeadTrackingMode.VISUAL_NO_GYRO
            else -> HeadTrackingMode.TOUCH_FALLBACK
        }

    val handTrackingSupport: FeatureSupportLevel
        get() = when {
            !hasRearCamera && !hasFrontCamera -> FeatureSupportLevel.UNAVAILABLE
            totalRamMb < 2500 || cpuCores < 4 -> FeatureSupportLevel.LIMITED_FALLBACK
            else -> FeatureSupportLevel.SUPPORTED
        }

    val sixDofSupport: FeatureSupportLevel
        get() = when {
            arCoreSupported && hasRearCamera -> FeatureSupportLevel.SUPPORTED
            hasGyroscope -> FeatureSupportLevel.LIMITED_FALLBACK
            else -> FeatureSupportLevel.UNAVAILABLE
        }

    val thirdPartyWindowSupport: FeatureSupportLevel
        get() = when {
            apiLevel >= 30 && shizukuAuthorized -> FeatureSupportLevel.SUPPORTED
            else -> FeatureSupportLevel.LIMITED_FALLBACK // Native Spatial + Web Apps + Phone Link
        }
}

object DeviceTierClassifier {
    fun classify(caps: DeviceCapabilitiesSnapshot): GraphicsQualityProfile {
        return when {
            caps.totalRamMb >= 10_000 && caps.cpuCores >= 8 && caps.maxRefreshRateHz >= 89.5f && caps.apiLevel >= 31 ->
                GraphicsQualityProfile.ULTRA
            caps.totalRamMb >= 6_000 && caps.cpuCores >= 8 && caps.apiLevel >= 29 ->
                GraphicsQualityProfile.HIGH
            caps.totalRamMb >= 3_500 && caps.cpuCores >= 4 ->
                GraphicsQualityProfile.MEDIUM
            else ->
                GraphicsQualityProfile.LOW
        }
    }
}

/**
 * Hysteresis-protected thermal governor (1.5 C deadband) that prevents oscillation
 * between thermal tiers and dynamically adjusts render/hand budgets.
 */
class ThermalStateMachine {
    var currentLevel: ThermalLevel = ThermalLevel.COOL
        private set

    fun update(tempCelsius: Float, osThermalStatus: Int = 0): ThermalLevel {
        val osLevel = when {
            osThermalStatus >= 4 -> ThermalLevel.CRITICAL
            osThermalStatus == 3 -> ThermalLevel.HOT
            osThermalStatus == 2 -> ThermalLevel.WARM
            else -> ThermalLevel.COOL
        }
        val tempLevel = when (currentLevel) {
            ThermalLevel.COOL -> when {
                tempCelsius >= 46.5f -> ThermalLevel.CRITICAL
                tempCelsius >= 42.5f -> ThermalLevel.HOT
                tempCelsius >= 38.5f -> ThermalLevel.WARM
                else -> ThermalLevel.COOL
            }
            ThermalLevel.WARM -> when {
                tempCelsius >= 46.5f -> ThermalLevel.CRITICAL
                tempCelsius >= 42.5f -> ThermalLevel.HOT
                tempCelsius <= 37.0f -> ThermalLevel.COOL
                else -> ThermalLevel.WARM
            }
            ThermalLevel.HOT -> when {
                tempCelsius >= 46.5f -> ThermalLevel.CRITICAL
                tempCelsius <= 41.0f -> ThermalLevel.WARM
                else -> ThermalLevel.HOT
            }
            ThermalLevel.CRITICAL -> when {
                tempCelsius <= 45.0f -> ThermalLevel.HOT
                else -> ThermalLevel.CRITICAL
            }
        }
        currentLevel = if (osLevel.ordinal > tempLevel.ordinal) osLevel else tempLevel
        return currentLevel
    }

    fun effectiveProfile(base: GraphicsQualityProfile): GraphicsQualityProfile = when (currentLevel) {
        ThermalLevel.COOL -> base
        ThermalLevel.WARM -> if (base == GraphicsQualityProfile.ULTRA) GraphicsQualityProfile.HIGH else base
        ThermalLevel.HOT -> GraphicsQualityProfile.LOW
        ThermalLevel.CRITICAL -> GraphicsQualityProfile.LOW
    }

    fun effectiveHandIntervalMs(base: GraphicsQualityProfile): Long = when (currentLevel) {
        ThermalLevel.COOL -> base.handIntervalMs
        ThermalLevel.WARM -> (base.handIntervalMs * 1.4f).toLong().coerceAtLeast(45L)
        ThermalLevel.HOT -> 90L
        ThermalLevel.CRITICAL -> 150L
    }
}
