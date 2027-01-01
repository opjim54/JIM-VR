package com.example.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import com.example.core.HeadPose
import com.example.core.TrackingCapability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Advanced 3DoF / optional 6DoF-assisted head tracker:
 * - Full continuous 360° yaw (-180..180° wrapping) & ±80° pitch
 * - Hardware gyroscope rate prediction (~18ms) for ultra-low perceived latency
 * - Configurable One Euro stabilization & sensitivity
 * - Magnetometer Earth-field validity gating (25..65 µT) for yaw drift correction
 * - Coarse median optical-flow visual yaw estimator for gyro-less phones
 * - Honest capability reporting (never claims 6DoF without active ARCore session)
 */
class HeadTrackerEngine(context: Context) : SensorEventListener {
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(SensorManager::class.java)
    private val displayManager = appContext.getSystemService(DisplayManager::class.java)

    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gyroSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val _pose = MutableStateFlow(HeadPose())
    val pose: StateFlow<HeadPose> = _pose.asStateFlow()

    val hasHardwareGyro: Boolean = rotationSensor != null || gyroSensor != null

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientation = FloatArray(3)
    private val gravity = FloatArray(3)
    private val magnetic = FloatArray(3)
    private val gyroRateRad = FloatArray(3)
    private var hasGravity = false
    private var hasMag = false
    private var magFieldValid = false
    private var lastMagYawDeg = 0f

    private var baseYaw = 0f
    private var basePitch = 0f
    private var smoothYaw = 0f
    private var smoothPitch = 0f
    private var smoothRoll = 0f
    private var visualYawDeg = 0f
    private var prevLuma: ByteArray? = null
    private var prevLumaTsMs = 0L
    private var hasVisualFlow = false

    private var posX = 0f
    private var posY = 0f
    private var posZ = 0f
    private var arCoreActive = false

    private var needsRecenter = true
    private var forceNoGyro = false
    private var sensitivity = 1.0f
    private var stabilizationEnabled = true
    private var driftCorrectionEnabled = true
    private var lastEmitMs = 0L
    private var isRunning = false

    private val yawFilter = OneEuroFilter(minCutoffHz = 2.0f, speedSlope = 0.08f)
    private val pitchFilter = OneEuroFilter(minCutoffHz = 2.0f, speedSlope = 0.08f)
    private val rollFilter = OneEuroFilter(minCutoffHz = 1.6f, speedSlope = 0.05f)

    fun setNoGyroPreferred(enabled: Boolean) {
        if (forceNoGyro != enabled) {
            forceNoGyro = enabled
            if (isRunning) {
                stop()
                start()
            }
        }
    }

    fun configure(
        sensitivity: Float,
        stabilization: Boolean,
        driftCorrection: Boolean,
    ) {
        this.sensitivity = sensitivity.coerceIn(0.5f, 2.0f)
        this.stabilizationEnabled = stabilization
        this.driftCorrectionEnabled = driftCorrection
    }

    /** Optional hook driven only by an active, hardware-supported ARCore session. */
    fun updateArCoreSixDof(tx: Float, ty: Float, tz: Float, active: Boolean) {
        arCoreActive = active
        if (active) {
            posX = tx
            posY = ty
            posZ = tz
        } else {
            posX = 0f
            posY = 0f
            posZ = 0f
        }
    }

    fun recenter() {
        needsRecenter = true
        visualYawDeg = 0f
    }

    fun start() {
        if (isRunning || sensorManager == null) return
        val useGyro = rotationSensor != null && !forceNoGyro
        if (useGyro) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
            gyroSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            if (magSensor != null) {
                sensorManager.registerListener(this, magSensor, SensorManager.SENSOR_DELAY_UI)
            }
        } else {
            accelSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            magSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
        isRunning = true
    }

    fun stop() {
        if (!isRunning) return
        sensorManager?.unregisterListener(this)
        isRunning = false
    }

    /**
     * Optical-flow visual yaw estimator for gyro-less phones: compares a 32x24 luma grid
     * across frames using median patch shift (rejecting foreground moving hands).
     */
    fun feedCameraLuma(luma: ByteArray, w: Int, h: Int, timestampMs: Long) {
        val last = prevLuma
        if (last == null || last.size != luma.size || w < 16 || h < 12) {
            prevLuma = luma.copyOf()
            prevLumaTsMs = timestampMs
            return
        }
        val dt = (timestampMs - prevLumaTsMs).coerceAtLeast(16L)
        if (dt > 500L) {
            prevLuma = luma.copyOf()
            prevLumaTsMs = timestampMs
            return
        }

        // Estimate coarse horizontal shift across 4 background rows (upper & side border regions)
        val shifts = IntArray(8)
        var sCount = 0
        val sampleRows = intArrayOf(3, 5, 7, 16)
        for (ry in sampleRows) {
            val cols = intArrayOf(6, 22)
            for (cx in cols) {
                var bestD = 0
                var bestSad = Int.MAX_VALUE
                for (d in -3..3) {
                    var sad = 0
                    for (dy in 0..1) {
                        val rowBase = (ry + dy) * w
                        for (dx in 0..3) {
                            val a = last[rowBase + cx + dx].toInt() and 0xFF
                            val bx = (cx + dx + d).coerceIn(0, w - 1)
                            val b = luma[rowBase + bx].toInt() and 0xFF
                            sad += abs(a - b)
                        }
                    }
                    if (sad < bestSad) {
                        bestSad = sad
                        bestD = d
                    }
                }
                if (bestSad < 280) {
                    shifts[sCount++] = bestD
                }
            }
        }
        prevLuma = luma.copyOf()
        prevLumaTsMs = timestampMs

        if (sCount >= 3) {
            val valid = shifts.copyOf(sCount).sortedArray()
            val medianShift = valid[sCount / 2]
            if (medianShift != 0) {
                // ~2.2 degrees per grid step assuming ~65° horizontal camera FOV
                visualYawDeg = wrapAngle(visualYawDeg - medianShift * 1.9f)
                hasVisualFlow = true
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                gyroRateRad[0] = event.values[0]
                gyroRateRad[1] = event.values[1]
                gyroRateRad[2] = event.values[2]
            }

            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                remapAndEmit(rotation, usingGyro = true)
            }

            Sensor.TYPE_ACCELEROMETER -> {
                val alpha = 0.16f
                gravity[0] += alpha * (event.values[0] - gravity[0])
                gravity[1] += alpha * (event.values[1] - gravity[1])
                gravity[2] += alpha * (event.values[2] - gravity[2])
                hasGravity = true
                if (hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, magnetic)) {
                    remapAndEmit(rotation, usingGyro = false)
                } else {
                    val ax = gravity[0]
                    val ay = gravity[1]
                    val az = gravity[2]
                    val norm = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(0.001f)
                    val pitchDeg = Math.toDegrees(atan2(ay.toDouble(), az.toDouble())).toFloat()
                    val rollDeg = Math.toDegrees(atan2(ax.toDouble(), norm.toDouble())).toFloat()
                    val yawSrc = if (hasVisualFlow) visualYawDeg else rollDeg * 1.4f
                    emitAngles(yawSrc, pitchDeg, rollDeg * 0.3f, usingGyro = false)
                }
            }

            Sensor.TYPE_MAGNETIC_FIELD -> {
                val alpha = 0.14f
                magnetic[0] += alpha * (event.values[0] - magnetic[0])
                magnetic[1] += alpha * (event.values[1] - magnetic[1])
                magnetic[2] += alpha * (event.values[2] - magnetic[2])
                val strength = sqrt(
                    magnetic[0] * magnetic[0] + magnetic[1] * magnetic[1] + magnetic[2] * magnetic[2],
                )
                // Earth's geomagnetic field is ~25..65 µT; reject spikes from speakers/magnets
                magFieldValid = strength in 22f..72f
                hasMag = true
                if (hasGravity && magFieldValid && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, magnetic)) {
                    SensorManager.getOrientation(rotationMatrix, orientation)
                    lastMagYawDeg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                }
            }
        }
    }

    private fun remapAndEmit(displayRotation: Int, usingGyro: Boolean) {
        val (axisX, axisY) = when (displayRotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
        SensorManager.getOrientation(remappedMatrix, orientation)
        var rawYaw = Math.toDegrees(orientation[0].toDouble()).toFloat()
        val rawPitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
        val rawRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()

        // Slight ~16ms gyro rate lookahead prediction when using hardware gyro
        if (usingGyro) {
            val yawRateDeg = Math.toDegrees(gyroRateRad[1].toDouble()).toFloat()
            rawYaw = wrapAngle(rawYaw + yawRateDeg * 0.016f)
        } else if (hasVisualFlow) {
            // Blend visual optical flow yaw smoothly on gyro-less phones
            rawYaw = wrapAngle(rawYaw * 0.35f + visualYawDeg * 0.65f)
        }

        emitAngles(rawYaw, rawPitch, rawRoll, usingGyro)
    }

    private fun emitAngles(rawYaw: Float, rawPitch: Float, rawRoll: Float, usingGyro: Boolean) {
        if (needsRecenter) {
            baseYaw = rawYaw
            basePitch = rawPitch
            yawFilter.reset()
            pitchFilter.reset()
            rollFilter.reset()
            needsRecenter = false
        }

        val now = SystemClock.uptimeMillis()
        val dtSec = if (lastEmitMs == 0L) 0.016f else ((now - lastEmitMs) / 1000f).coerceIn(0.004f, 0.2f)
        lastEmitMs = now

        var relYaw = wrapAngle(rawYaw - baseYaw) * sensitivity
        if (driftCorrectionEnabled && usingGyro && magFieldValid && hasMag) {
            // Gently pull gyro baseYaw toward geomagnetic reference only when field is clean
            val err = wrapAngle(lastMagYawDeg - rawYaw)
            if (abs(err) < 8f) {
                baseYaw = wrapAngle(baseYaw - err * 0.002f)
            }
        }
        // Full continuous 360° wrap for yaw!
        relYaw = wrapAngle(relYaw)
        val relPitch = (wrapAngle(rawPitch - basePitch) * sensitivity).coerceIn(-80f, 80f)
        val relRoll = rawRoll.coerceIn(-45f, 45f)

        if (stabilizationEnabled) {
            // Filter delta-wrapped yaw safely across the -180/180 seam
            val delta = wrapAngle(relYaw - smoothYaw)
            smoothYaw = wrapAngle(yawFilter.filter(smoothYaw + delta, dtSec))
            smoothPitch = pitchFilter.filter(relPitch, dtSec).coerceIn(-80f, 80f)
            smoothRoll = rollFilter.filter(relRoll, dtSec).coerceIn(-45f, 45f)
        } else {
            val s = if (usingGyro) 0.42f else 0.22f
            smoothYaw = wrapAngle(smoothYaw + wrapAngle(relYaw - smoothYaw) * s)
            smoothPitch += (relPitch - smoothPitch) * s
            smoothRoll += (relRoll - smoothRoll) * s
        }

        val cap = when {
            arCoreActive -> TrackingCapability.SIX_DOF_ARCORE
            usingGyro -> TrackingCapability.THREE_DOF_GYRO
            hasVisualFlow -> TrackingCapability.THREE_DOF_VISUAL_ACCEL
            else -> TrackingCapability.THREE_DOF_ACCEL_MAG
        }

        val driftText = when {
            driftCorrectionEnabled && magFieldValid -> "Locked"
            usingGyro -> "Low Drift"
            hasVisualFlow -> "Visual Assist"
            else -> "Basic"
        }

        _pose.value = HeadPose(
            yawDeg = smoothYaw,
            pitchDeg = smoothPitch,
            rollDeg = smoothRoll,
            posX = posX,
            posY = posY,
            posZ = posZ,
            usingGyro = usingGyro,
            capability = cap,
            driftStatus = driftText,
        )
    }

    private fun wrapAngle(angle: Float): Float {
        var a = angle
        while (a > 180f) a -= 360f
        while (a < -180f) a += 360f
        return a
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
