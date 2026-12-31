package com.example.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import com.example.core.HeadPose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Dual-mode head tracker supporting both Gyro/RotationVector headsets AND
 * Gyro-less budget Android devices via smoothed Accelerometer + Magnetometer fusion.
 */
class HeadTrackerEngine(context: Context) : SensorEventListener {
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(SensorManager::class.java)
    private val displayManager = appContext.getSystemService(DisplayManager::class.java)

    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val _pose = MutableStateFlow(HeadPose())
    val pose: StateFlow<HeadPose> = _pose.asStateFlow()

    val hasHardwareGyro: Boolean = rotationSensor != null

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientation = FloatArray(3)
    private val gravity = FloatArray(3)
    private val magnetic = FloatArray(3)
    private var hasGravity = false
    private var hasMag = false

    private var baseYaw = 0f
    private var basePitch = 0f
    private var smoothYaw = 0f
    private var smoothPitch = 0f
    private var smoothRoll = 0f
    private var needsRecenter = true
    private var forceNoGyro = true
    private var isRunning = false

    fun setNoGyroPreferred(enabled: Boolean) {
        if (forceNoGyro != enabled) {
            forceNoGyro = enabled
            if (isRunning) {
                stop()
                start()
            }
        }
    }

    fun recenter() {
        needsRecenter = true
    }

    fun start() {
        if (isRunning || sensorManager == null) return
        val useGyro = rotationSensor != null && !forceNoGyro
        if (useGyro) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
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

    override fun onSensorChanged(event: SensorEvent) {
        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                remapAndEmit(rotation, usingGyro = true)
            }

            Sensor.TYPE_ACCELEROMETER -> {
                val alpha = 0.16f
                gravity[0] = gravity[0] + alpha * (event.values[0] - gravity[0])
                gravity[1] = gravity[1] + alpha * (event.values[1] - gravity[1])
                gravity[2] = gravity[2] + alpha * (event.values[2] - gravity[2])
                hasGravity = true
                if (hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, magnetic)) {
                    remapAndEmit(rotation, usingGyro = false)
                } else {
                    // Pure accelerometer fallback when magnetometer is absent
                    val ax = gravity[0]
                    val ay = gravity[1]
                    val az = gravity[2]
                    val norm = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(0.001f)
                    val pitchDeg = Math.toDegrees(atan2(ay.toDouble(), az.toDouble())).toFloat()
                    val rollDeg = Math.toDegrees(atan2(ax.toDouble(), norm.toDouble())).toFloat()
                    emitAngles(rawYaw = rollDeg * 1.4f, rawPitch = pitchDeg, rawRoll = rollDeg * 0.3f, usingGyro = false)
                }
            }

            Sensor.TYPE_MAGNETIC_FIELD -> {
                val alpha = 0.14f
                magnetic[0] = magnetic[0] + alpha * (event.values[0] - magnetic[0])
                magnetic[1] = magnetic[1] + alpha * (event.values[1] - magnetic[1])
                magnetic[2] = magnetic[2] + alpha * (event.values[2] - magnetic[2])
                hasMag = true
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
        val rawYaw = Math.toDegrees(orientation[0].toDouble()).toFloat()
        val rawPitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
        val rawRoll = Math.toDegrees(orientation[2].toDouble()).toFloat()
        emitAngles(rawYaw, rawPitch, rawRoll, usingGyro)
    }

    private fun emitAngles(rawYaw: Float, rawPitch: Float, rawRoll: Float, usingGyro: Boolean) {
        if (needsRecenter) {
            baseYaw = rawYaw
            basePitch = rawPitch
            needsRecenter = false
        }
        val relYaw = wrapAngle(rawYaw - baseYaw).coerceIn(-65f, 65f)
        val relPitch = wrapAngle(rawPitch - basePitch).coerceIn(-45f, 45f)
        val relRoll = rawRoll.coerceIn(-35f, 35f)
        val smoothing = if (usingGyro) 0.24f else 0.14f
        smoothYaw += (relYaw - smoothYaw) * smoothing
        smoothPitch += (relPitch - smoothPitch) * smoothing
        smoothRoll += (relRoll - smoothRoll) * smoothing
        _pose.value = HeadPose(
            yawDeg = smoothYaw,
            pitchDeg = smoothPitch,
            rollDeg = smoothRoll,
            usingGyro = usingGyro,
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
