package com.jimvr.xr.tracking

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.WindowManager
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.ar.core.ArCoreApk
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import com.jimvr.core.device.DeviceCapabilitiesSnapshot
import com.jimvr.core.device.ThermalLevel
import com.jimvr.core.device.ThermalStateMachine
import com.jimvr.core.math.Vec3
import com.jimvr.core.tracking.HandInteractionState
import com.jimvr.core.tracking.HandLandmarkFrame
import com.jimvr.core.tracking.HandPipelineCore
import com.jimvr.core.tracking.HandSide
import com.jimvr.core.tracking.HeadFusionCore
import com.jimvr.core.tracking.HeadPoseState
import com.jimvr.core.tracking.HeadTrackingMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

/**
 * Honest runtime Android hardware & capability scanner (zero fake telemetry).
 */
object AndroidDeviceProbe {
    fun scan(context: Context): DeviceCapabilitiesSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1024)

        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val hasGyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null ||
            sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null
        val hasAccel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        val hasMag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null

        var hasRearCam = false
        var hasFrontCam = false
        runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            cm?.cameraIdList?.forEach { id ->
                val facing = cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) hasRearCam = true
                if (facing == CameraCharacteristics.LENS_FACING_FRONT) hasFrontCam = true
            }
        }

        val pm = context.packageManager
        val hasMic = pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
        val secondaryDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            pm.hasSystemFeature(PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS)
        } else false

        val arCoreOk = runCatching {
            val avail = ArCoreApk.getInstance().checkAvailability(context)
            avail.isSupported
        }.getOrDefault(false)

        val shizukuInstalled = runCatching {
            pm.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)
        val shizukuAuthorized = runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        var maxHz = 60f
        runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            @Suppress("DEPRECATION")
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) context.display else wm?.defaultDisplay
            display?.supportedModes?.forEach { mode ->
                if (mode.refreshRate > maxHz) maxHz = mode.refreshRate
            }
        }

        var maxEncH = 1080
        var maxEncFps = 30
        runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (info in list.codecInfos) {
                if (!info.isEncoder) continue
                if (info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }) {
                    val vc = info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)?.videoCapabilities ?: continue
                    maxEncH = max(maxEncH, vc.supportedHeights.upper.coerceAtMost(2160))
                    if (vc.areSizeAndRateSupported(1920, 1080, 60.0)) maxEncFps = 60
                }
            }
        }

        val glesMajor = runCatching {
            val cfg = am?.deviceConfigurationInfo
            if (cfg != null && cfg.reqGlEsVersion >= 0x30000) 3 else 2
        }.getOrDefault(3)

        return DeviceCapabilitiesSnapshot(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            apiLevel = Build.VERSION.SDK_INT,
            totalRamMb = totalRamMb,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            hasGyroscope = hasGyro,
            hasAccelerometer = hasAccel,
            hasMagnetometer = hasMag,
            hasRearCamera = hasRearCam,
            hasFrontCamera = hasFrontCam,
            hasMicrophone = hasMic,
            arCoreSupported = arCoreOk,
            supportsSecondaryDisplays = secondaryDisplay,
            shizukuInstalled = shizukuInstalled,
            shizukuAuthorized = shizukuAuthorized,
            maxRefreshRateHz = maxHz,
            maxEncoderHeight = maxEncH,
            maxEncoderFps = maxEncFps,
            glesMajorVersion = glesMajor
        )
    }
}

/**
 * Live battery & OS thermal monitor backed by ThermalStateMachine hysteresis.
 */
class AndroidThermalMonitor(private val context: Context) {
    private val machine = ThermalStateMachine()
    private val _level = MutableStateFlow(ThermalLevel.COOL)
    val level: StateFlow<ThermalLevel> = _level.asStateFlow()
    private val _tempC = MutableStateFlow(32f)
    val tempC: StateFlow<Float> = _tempC.asStateFlow()
    private val _batteryPct = MutableStateFlow(100)
    val batteryPct: StateFlow<Int> = _batteryPct.asStateFlow()

    fun pollNow(): ThermalLevel {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawTemp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) ?: 320
        val celsius = rawTemp / 10f
        _tempC.value = celsius

        val lvl = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        _batteryPct.value = ((lvl * 100f) / scale).toInt().coerceIn(0, 100)

        val osStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.currentThermalStatus ?: 0
            }.getOrDefault(0)
        } else 0

        val next = machine.update(celsius, osStatus)
        _level.value = next
        return next
    }
}

/**
 * Clean 3-tier Android Head Tracker:
 * - Tier 1: External GL-thread ARCore 6DoF pose feed (when enabled & actively tracking)
 * - Tier 2: Properly display-rotation-remapped GAME_ROTATION_VECTOR + landscape-axis gyro prediction
 * - Tier 3: Accelerometer + thread-safe rotation-corrected optical flow fallback for no-gyro phones
 */
class AndroidHeadTracker(private val context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val fusion = HeadFusionCore()
    private val rotMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val eulerRad = FloatArray(3)
    private val gravity = FloatArray(3)
    private val geomag = FloatArray(3)
    private var hasGravity = false
    private var hasGeomag = false

    @Volatile private var gyroYawRateDegSec = 0f
    @Volatile private var gyroPitchRateDegSec = 0f
    @Volatile private var visualYawDeg = 0f
    @Volatile private var arCoreActive = false
    @Volatile private var lastEventNs = 0L

    private var prevLuma: ByteArray? = null
    private var hasGyro = false
    private var running = false

    private val _pose = MutableStateFlow(HeadPoseState())
    val pose: StateFlow<HeadPoseState> = _pose.asStateFlow()

    fun start() {
        if (running || sensorManager == null) return
        running = true
        val gameRot = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        hasGyro = gameRot != null || gyro != null
        if (gameRot != null) sensorManager.registerListener(this, gameRot, SensorManager.SENSOR_DELAY_GAME)
        if (gyro != null) sensorManager.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME)
        if (accel != null) sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME)
        if (mag != null) sensorManager.registerListener(this, mag, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() {
        if (!running) return
        running = false
        arCoreActive = false
        sensorManager?.unregisterListener(this)
    }

    fun recenter() {
        fusion.recenter()
        _pose.value = fusion.latestPose
    }

    /** Called strictly from GL render thread when ARCore reports TrackingState.TRACKING. */
    fun feedArCore6Dof(yawDeg: Float, pitchDeg: Float, rollDeg: Float, posX: Float, posY: Float, posZ: Float, dtSec: Float) {
        arCoreActive = true
        _pose.value = fusion.update(
            rawYawDeg = yawDeg,
            rawPitchDeg = pitchDeg,
            rawRollDeg = rollDeg,
            yawRateDegSec = gyroYawRateDegSec,
            pitchRateDegSec = gyroPitchRateDegSec,
            dtSeconds = dtSec,
            posX = posX,
            posY = posY,
            posZ = posZ,
            mode = HeadTrackingMode.ARCORE_6DOF,
            driftStatus = "6DoF Locked"
        )
    }

    fun clearArCoreActive() {
        arCoreActive = false
    }

    /** Rotation-corrected coarse 24x18 luma SAD yaw estimator for no-gyro devices (thread-safe). */
    fun feedCameraOpticalFlow(luma24x18: ByteArray) {
        if (hasGyro || arCoreActive) return
        val prev = prevLuma
        if (prev != null && prev.size == luma24x18.size && luma24x18.size == 24 * 18) {
            var bestShift = 0
            var bestSad = Long.MAX_VALUE
            for (shift in -3..3) {
                var sad = 0L
                for (y in 2 until 16) {
                    val row = y * 24
                    for (x in 4 until 20) {
                        val a = prev[row + x].toInt() and 0xFF
                        val b = luma24x18[row + x + shift].toInt() and 0xFF
                        sad += abs(a - b)
                    }
                }
                if (sad < bestSad) { bestSad = sad; bestShift = shift }
            }
            if (bestShift != 0 && bestSad < 14000L) {
                visualYawDeg = HeadFusionCore.normalizeDeg180(visualYawDeg - bestShift * 1.45f)
            }
        }
        prevLuma = luma24x18.copyOf()
    }

    fun nudgeManualLook(deltaYawDeg: Float, deltaPitchDeg: Float) {
        visualYawDeg = HeadFusionCore.normalizeDeg180(visualYawDeg + deltaYawDeg)
        val cur = _pose.value
        _pose.value = fusion.update(
            rawYawDeg = cur.yawDeg + deltaYawDeg,
            rawPitchDeg = (cur.pitchDeg + deltaPitchDeg).coerceIn(-80f, 80f),
            rawRollDeg = cur.rollDeg,
            mode = if (hasGyro) HeadTrackingMode.GYRO_3DOF else HeadTrackingMode.TOUCH_FALLBACK,
            driftStatus = "Manual Look"
        )
    }

    private fun displayRotation(): Int {
        return runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            @Suppress("DEPRECATION")
            val d = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) context.display else wm?.defaultDisplay
            d?.rotation ?: Surface.ROTATION_90
        }.getOrDefault(Surface.ROTATION_90)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (arCoreActive) return
        val dtSec = if (lastEventNs > 0L) ((event.timestamp - lastEventNs) * 1e-9f).coerceIn(0.004f, 0.08f) else 1f / 60f

        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                val r2d = 57.29578f
                when (displayRotation()) {
                    Surface.ROTATION_90 -> {
                        gyroYawRateDegSec = event.values[0] * r2d
                        gyroPitchRateDegSec = -event.values[1] * r2d
                    }
                    Surface.ROTATION_270 -> {
                        gyroYawRateDegSec = -event.values[0] * r2d
                        gyroPitchRateDegSec = event.values[1] * r2d
                    }
                    else -> {
                        gyroYawRateDegSec = event.values[1] * r2d
                        gyroPitchRateDegSec = event.values[0] * r2d
                    }
                }
            }
            Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_ROTATION_VECTOR -> {
                lastEventNs = event.timestamp
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                remapForCurrentDisplay(rotMatrix, remappedMatrix)
                SensorManager.getOrientation(remappedMatrix, eulerRad)
                val r2d = 57.29578f
                val yaw = -eulerRad[0] * r2d
                val pitch = -eulerRad[1] * r2d
                val roll = eulerRad[2] * r2d
                _pose.value = fusion.update(
                    rawYawDeg = yaw,
                    rawPitchDeg = pitch,
                    rawRollDeg = roll,
                    yawRateDegSec = gyroYawRateDegSec,
                    pitchRateDegSec = gyroPitchRateDegSec,
                    dtSeconds = dtSec,
                    mode = HeadTrackingMode.GYRO_3DOF,
                    driftStatus = "3DoF Gyro"
                )
            }
            Sensor.TYPE_ACCELEROMETER -> {
                System.arraycopy(event.values, 0, gravity, 0, 3)
                hasGravity = true
                if (!hasGyro) updateNoGyroFallback(event.timestamp, dtSec)
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                System.arraycopy(event.values, 0, geomag, 0, 3)
                hasGeomag = true
                if (!hasGyro) updateNoGyroFallback(event.timestamp, dtSec)
            }
        }
    }

    private fun updateNoGyroFallback(timestampNs: Long, dtSec: Float) {
        if (!hasGravity) return
        lastEventNs = timestampNs
        val r2d = 57.29578f
        if (hasGeomag && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomag)) {
            remapForCurrentDisplay(rotMatrix, remappedMatrix)
            SensorManager.getOrientation(remappedMatrix, eulerRad)
            val fusedYaw = HeadFusionCore.normalizeDeg180((-eulerRad[0] * r2d) * 0.35f + visualYawDeg * 0.65f)
            _pose.value = fusion.update(
                rawYawDeg = fusedYaw,
                rawPitchDeg = (-eulerRad[1] * r2d).coerceIn(-75f, 75f),
                rawRollDeg = (eulerRad[2] * r2d).coerceIn(-45f, 45f),
                dtSeconds = dtSec,
                mode = HeadTrackingMode.VISUAL_NO_GYRO,
                driftStatus = "No-Gyro Visual"
            )
        } else {
            val pitch = atan2(gravity[2].toDouble(), gravity[0].toDouble()).toFloat() * r2d
            _pose.value = fusion.update(
                rawYawDeg = visualYawDeg,
                rawPitchDeg = pitch.coerceIn(-70f, 70f),
                rawRollDeg = 0f,
                dtSeconds = dtSec,
                mode = HeadTrackingMode.VISUAL_NO_GYRO,
                driftStatus = "No-Gyro Tilt"
            )
        }
    }

    private fun remapForCurrentDisplay(inR: FloatArray, outR: FloatArray) {
        when (displayRotation()) {
            Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(inR, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, outR)
            Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(inR, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, outR)
            Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(inR, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, outR)
            else -> System.arraycopy(inR, 0, outR, 0, 9)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

/**
 * Crash-guarded MediaPipe LIVE_STREAM hand tracker with GPU -> CPU fallback,
 * zero unbounded camera queues, live thermal cadence updates, and pure-JVM HandPipelineCore.
 */
class MediaPipeLiveHandTracker(
    private val context: Context,
    private val headTracker: AndroidHeadTracker
) : ImageAnalysis.Analyzer {

    private val corePipeline = HandPipelineCore()
    private val _state = MutableStateFlow(HandInteractionState())
    val state: StateFlow<HandInteractionState> = _state.asStateFlow()

    private val _acceleratorLabel = MutableStateFlow("Initializing")
    val acceleratorLabel: StateFlow<String> = _acceleratorLabel.asStateFlow()

    private val inFlight = AtomicBoolean(false)
    private val lastSubmitMs = AtomicLong(0L)

    @Volatile var minIntervalMs: Long = 33L
    @Volatile var sensitivity: Float = 1.0f
    @Volatile var palmMenuEnabled: Boolean = true
    @Volatile var enabled: Boolean = true

    private var landmarker: HandLandmarker? = null

    fun initialize() {
        if (landmarker != null) return
        val prefs = context.getSharedPreferences("jimvr_native_guard", Context.MODE_PRIVATE)
        val gpuFailedPreviously = prefs.getBoolean("mp_gpu_crash_v2", false)

        if (!gpuFailedPreviously) {
            prefs.edit().putBoolean("mp_gpu_crash_v2", true).commit()
            val gpuAttempt = createLandmarker(Delegate.GPU)
            if (gpuAttempt != null) {
                prefs.edit().putBoolean("mp_gpu_crash_v2", false).commit()
                landmarker = gpuAttempt
                _acceleratorLabel.value = "MediaPipe GPU"
                return
            }
        }
        landmarker = createLandmarker(Delegate.CPU)
        _acceleratorLabel.value = if (landmarker != null) "MediaPipe CPU (XNNPACK)" else "Gaze Fallback"
    }

    private fun createLandmarker(delegate: Delegate): HandLandmarker? = runCatching {
        val base = BaseOptions.builder()
            .setModelAssetPath("hand_landmarker.task")
            .setDelegate(delegate)
            .build()
        val opts = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(base)
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setNumHands(2)
            .setMinHandDetectionConfidence(0.45f)
            .setMinHandPresenceConfidence(0.45f)
            .setMinTrackingConfidence(0.42f)
            .setResultListener { res, _ -> onMediaPipeResult(res) }
            .setErrorListener { inFlight.set(false) }
            .build()
        HandLandmarker.createFromOptions(context, opts)
    }.getOrNull()

    override fun analyze(image: ImageProxy) {
        try {
            if (!enabled) return
            val now = SystemClock.uptimeMillis()
            if (now - lastSubmitMs.get() < minIntervalMs) return
            if (!inFlight.compareAndSet(false, true)) return
            lastSubmitMs.set(now)

            // Feed tiny rotated 24x18 luma sample to HeadTracker for no-gyro fallback
            val yPlane = image.planes.firstOrNull()
            if (yPlane != null) {
                val sample = extractCompactLuma(yPlane.buffer, image.width, image.height, yPlane.rowStride, image.imageInfo.rotationDegrees)
                headTracker.feedCameraOpticalFlow(sample)
            }

            val lm = landmarker ?: run {
                inFlight.set(false)
                return
            }
            val rawBmp = image.toBitmap()
            val rotDeg = image.imageInfo.rotationDegrees
            val finalBmp = if (rotDeg != 0) {
                val m = Matrix().apply { postRotate(rotDeg.toFloat()) }
                Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, m, false).also { rawBmp.recycle() }
            } else rawBmp

            val mpImg = BitmapImageBuilder(finalBmp).build()
            lm.detectAsync(mpImg, now)
        } catch (_: Throwable) {
            inFlight.set(false)
        } finally {
            image.close()
        }
    }

    private fun onMediaPipeResult(result: HandLandmarkerResult) {
        inFlight.set(false)
        val now = SystemClock.uptimeMillis()
        val hands = result.landmarks()
        val handedness = result.handednesses()

        fun toFrame(idx: Int): HandLandmarkFrame? {
            val lms = hands.getOrNull(idx) ?: return null
            if (lms.size < 21) return null
            val cat = handedness.getOrNull(idx)?.firstOrNull()
            val side = if (cat?.categoryName()?.equals("Left", ignoreCase = true) == true) HandSide.LEFT else HandSide.RIGHT
            val conf = cat?.score() ?: 0.85f
            fun p(i: Int) = Vec3(lms[i].x(), lms[i].y(), (0.45f - lms[i].z()).coerceIn(0.15f, 1.5f))
            return HandLandmarkFrame(
                side = side, confidence = conf,
                wrist = p(0), thumbTip = p(4), indexMcp = p(5), indexTip = p(8),
                middleMcp = p(9), middleTip = p(12), ringTip = p(16), pinkyMcp = p(17), pinkyTip = p(20),
                timestampMs = now
            )
        }

        _state.value = corePipeline.process(
            primary = toFrame(0),
            secondary = toFrame(1),
            nowMs = now,
            palmMenuEnabled = palmMenuEnabled,
            sensitivityScale = sensitivity
        )
    }

    private fun extractCompactLuma(buf: java.nio.ByteBuffer, w: Int, h: Int, rowStride: Int, rotDeg: Int): ByteArray {
        val out = ByteArray(24 * 18)
        val limit = buf.limit()
        for (oy in 0 until 18) {
            for (ox in 0 until 24) {
                val nx = ox / 24f
                val ny = oy / 18f
                val (sx, sy) = when (rotDeg) {
                    90 -> ny to (1f - nx)
                    270 -> (1f - ny) to nx
                    180 -> (1f - nx) to (1f - ny)
                    else -> nx to ny
                }
                val ix = (sx * (w - 1)).toInt().coerceIn(0, w - 1)
                val iy = (sy * (h - 1)).toInt().coerceIn(0, h - 1)
                val idx = iy * rowStride + ix
                out[oy * 24 + ox] = if (idx in 0 until limit) buf.get(idx) else 0
            }
        }
        return out
    }

    fun close() {
        runCatching { landmarker?.close() }
        landmarker = null
        corePipeline.reset()
    }
}

/**
 * Connected Bluetooth / USB Controller & VR Remote Hub.
 */
data class ConnectedControllerInfo(
    val deviceId: Int,
    val name: String,
    val profile: String
)

class ControllerHub {
    private val _controllers = MutableStateFlow<List<ConnectedControllerInfo>>(emptyList())
    val controllers: StateFlow<List<ConnectedControllerInfo>> = _controllers.asStateFlow()

    private val _lastEventLabel = MutableStateFlow("None")
    val lastEventLabel: StateFlow<String> = _lastEventLabel.asStateFlow()

    fun refreshDevices() {
        val found = mutableListOf<ConnectedControllerInfo>()
        for (id in InputDevice.getDeviceIds()) {
            val dev = InputDevice.getDevice(id) ?: continue
            val sources = dev.sources
            val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (!isGamepad) continue
            val n = dev.name.lowercase()
            val profile = when {
                n.contains("xbox") -> "Xbox Gamepad"
                n.contains("dualshock") || n.contains("dualsense") || n.contains("wireless controller") -> "PlayStation"
                n.contains("joy-con") || n.contains("nintendo") || n.contains("pro controller") -> "Nintendo"
                n.contains("vr") || n.contains("shinecon") || n.contains("mocute") -> "VR Box Remote"
                else -> "HID Gamepad"
            }
            found.add(ConnectedControllerInfo(id, dev.name, profile))
        }
        _controllers.value = found
    }

    fun onKeyEvent(event: KeyEvent): String? {
        if (event.action != KeyEvent.ACTION_DOWN) return null
        val action = when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_VOLUME_UP -> "SELECT"
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> "BACK"
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_MENU -> "NAVIGATOR"
            KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_BUTTON_X -> "RECENTER"
            KeyEvent.KEYCODE_DPAD_LEFT -> "LEFT"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "RIGHT"
            KeyEvent.KEYCODE_DPAD_UP -> "UP"
            KeyEvent.KEYCODE_DPAD_DOWN -> "DOWN"
            else -> null
        }
        if (action != null) _lastEventLabel.value = action
        return action
    }

    fun extractStickDelta(event: MotionEvent): Pair<Float, Float> {
        val x = event.getAxisValue(MotionEvent.AXIS_X)
        val y = event.getAxisValue(MotionEvent.AXIS_Y)
        val dead = 0.16f
        val dx = if (abs(x) > dead) x else 0f
        val dy = if (abs(y) > dead) y else 0f
        return dx to dy
    }
}
