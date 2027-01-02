package com.jimvr.core.tracking

import com.jimvr.core.math.Quat
import com.jimvr.core.math.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Allocation-free 1D One-Euro adaptive low-pass filter.
 * Strongly smooths low-velocity hand/head jitter while remaining responsive during fast motion.
 */
class OneEuroFilter(
    private val minCutoffHz: Float = 1.2f,
    private val beta: Float = 0.08f,
    private val dCutoffHz: Float = 1.0f
) {
    private var initialized = false
    private var prevX = 0f
    private var prevDx = 0f

    fun reset() {
        initialized = false
        prevX = 0f
        prevDx = 0f
    }

    fun filter(x: Float, dtSeconds: Float): Float {
        val dt = dtSeconds.coerceIn(0.001f, 0.25f)
        if (!initialized) {
            initialized = true
            prevX = x
            prevDx = 0f
            return x
        }
        val dx = (x - prevX) / dt
        val edAlpha = smoothingFactor(dt, dCutoffHz)
        val edx = edAlpha * dx + (1f - edAlpha) * prevDx
        val cutoff = minCutoffHz + beta * abs(edx)
        val alpha = smoothingFactor(dt, cutoff)
        val filtered = alpha * x + (1f - alpha) * prevX
        prevX = filtered
        prevDx = edx
        return filtered
    }

    private fun smoothingFactor(dt: Float, cutoffHz: Float): Float {
        val r = 2f * PI.toFloat() * cutoffHz * dt
        return r / (r + 1f)
    }
}

/**
 * Continuously unwraps cyclic angles in degrees (-180..180) so One-Euro filtering never
 * experiences a ~360 deg/dt derivative spike across the +/-180 seam.
 */
class UnwrappedAngleTracker {
    private var initialized = false
    private var unwrappedDeg = 0f
    private var lastRawDeg = 0f

    fun reset(initialDeg: Float = 0f) {
        initialized = false
        unwrappedDeg = initialDeg
        lastRawDeg = initialDeg
    }

    fun update(rawDeg: Float): Float {
        if (!initialized) {
            initialized = true
            lastRawDeg = rawDeg
            unwrappedDeg = rawDeg
            return unwrappedDeg
        }
        var delta = rawDeg - lastRawDeg
        while (delta > 180f) delta -= 360f
        while (delta < -180f) delta += 360f
        unwrappedDeg += delta
        lastRawDeg = rawDeg
        return unwrappedDeg
    }
}

class HysteresisGate(
    private val activateThreshold: Float,
    private val releaseThreshold: Float,
    private val activateBelow: Boolean = true
) {
    var active: Boolean = false
        private set

    fun update(value: Float): Boolean {
        active = if (activateBelow) {
            if (!active) value <= activateThreshold else value < releaseThreshold
        } else {
            if (!active) value >= activateThreshold else value > releaseThreshold
        }
        return active
    }

    fun forceRelease() {
        active = false
    }
}

enum class HeadTrackingMode {
    ARCORE_6DOF,
    GYRO_3DOF,
    VISUAL_NO_GYRO,
    TOUCH_FALLBACK
}

data class HeadPoseState(
    val yawDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val orientation: Quat = Quat.IDENTITY,
    val mode: HeadTrackingMode = HeadTrackingMode.GYRO_3DOF,
    val driftStatus: String = "Calibrated"
)

/**
 * Pure-JVM head pose fusion, recenter, continuous unwrap, and 2nd-order angular lookahead predictor.
 */
class HeadFusionCore(
    private val lookaheadSec: Float = 0.020f
) {
    private val yawUnwrapper = UnwrappedAngleTracker()
    private val yawFilter = OneEuroFilter(minCutoffHz = 2.0f, beta = 0.14f)
    private val pitchFilter = OneEuroFilter(minCutoffHz = 2.0f, beta = 0.14f)
    private val rollFilter = OneEuroFilter(minCutoffHz = 1.6f, beta = 0.10f)

    private var recenterYawOffsetDeg = 0f
    private var recenterPitchOffsetDeg = 0f
    private var lastRawYawUnwrapped = 0f
    private var lastRawPitch = 0f
    private var prevYawRateDegSec = 0f
    private var prevPitchRateDegSec = 0f

    var latestPose: HeadPoseState = HeadPoseState()
        private set

    fun recenter() {
        recenterYawOffsetDeg = lastRawYawUnwrapped
        recenterPitchOffsetDeg = lastRawPitch * 0.5f
    }

    fun reset() {
        yawUnwrapper.reset()
        yawFilter.reset()
        pitchFilter.reset()
        rollFilter.reset()
        recenterYawOffsetDeg = 0f
        recenterPitchOffsetDeg = 0f
        prevYawRateDegSec = 0f
        prevPitchRateDegSec = 0f
        latestPose = HeadPoseState()
    }

    fun update(
        rawYawDeg: Float,
        rawPitchDeg: Float,
        rawRollDeg: Float,
        yawRateDegSec: Float = 0f,
        pitchRateDegSec: Float = 0f,
        dtSeconds: Float = 1f / 60f,
        posX: Float = 0f,
        posY: Float = 0f,
        posZ: Float = 0f,
        mode: HeadTrackingMode = HeadTrackingMode.GYRO_3DOF,
        driftStatus: String = "Locked"
    ): HeadPoseState {
        val dt = dtSeconds.coerceIn(0.002f, 0.1f)
        val unwrapped = yawUnwrapper.update(rawYawDeg)
        lastRawYawUnwrapped = unwrapped
        lastRawPitch = rawPitchDeg

        // 2nd-order velocity + clamped acceleration lookahead
        val yawAccel = ((yawRateDegSec - prevYawRateDegSec) / dt).coerceIn(-4500f, 4500f)
        val pitchAccel = ((pitchRateDegSec - prevPitchRateDegSec) / dt).coerceIn(-4500f, 4500f)
        prevYawRateDegSec = yawRateDegSec
        prevPitchRateDegSec = pitchRateDegSec

        val predYaw = unwrapped + yawRateDegSec * lookaheadSec + 0.4f * yawAccel * lookaheadSec * lookaheadSec
        val predPitch = (rawPitchDeg + pitchRateDegSec * lookaheadSec + 0.4f * pitchAccel * lookaheadSec * lookaheadSec)
            .coerceIn(-85f, 85f)

        val smoothYaw = yawFilter.filter(predYaw, dt) - recenterYawOffsetDeg
        val smoothPitch = (pitchFilter.filter(predPitch, dt) - recenterPitchOffsetDeg).coerceIn(-85f, 85f)
        val smoothRoll = rollFilter.filter(rawRollDeg, dt).coerceIn(-60f, 60f)

        val wrappedYaw = normalizeDeg180(smoothYaw)
        val quat = Quat.fromYawPitchRollDeg(wrappedYaw, smoothPitch, smoothRoll)

        // Honest 6DoF vs 3DoF: only emit translational coords in true ARCORE_6DOF mode
        val outPosX = if (mode == HeadTrackingMode.ARCORE_6DOF) posX else 0f
        val outPosY = if (mode == HeadTrackingMode.ARCORE_6DOF) posY else 0f
        val outPosZ = if (mode == HeadTrackingMode.ARCORE_6DOF) posZ else 0f

        latestPose = HeadPoseState(
            yawDeg = wrappedYaw,
            pitchDeg = smoothPitch,
            rollDeg = smoothRoll,
            posX = outPosX,
            posY = outPosY,
            posZ = outPosZ,
            orientation = quat,
            mode = mode,
            driftStatus = driftStatus
        )
        return latestPose
    }

    companion object {
        fun normalizeDeg180(deg: Float): Float {
            var d = deg % 360f
            if (d > 180f) d -= 360f
            if (d < -180f) d += 360f
            return d
        }
    }
}

// =====================================================================
//  Hand Tracking Pipeline & Robust Spatial Gesture State Machine
// =====================================================================

enum class HandSide { LEFT, RIGHT }

enum class HandGestureType {
    NONE,
    PINCH_CLICK,
    PINCH_HOLD_DRAG,
    INDEX_POKE,
    PALM_MENU,
    TWO_HAND_RESIZE,
    SCROLL
}

data class HandLandmarkFrame(
    val side: HandSide,
    val confidence: Float,
    val wrist: Vec3,
    val thumbTip: Vec3,
    val indexMcp: Vec3,
    val indexTip: Vec3,
    val middleMcp: Vec3,
    val middleTip: Vec3,
    val ringTip: Vec3,
    val pinkyMcp: Vec3,
    val pinkyTip: Vec3,
    val timestampMs: Long
)

data class HandInteractionState(
    val tracked: Boolean = false,
    val twoHandsTracked: Boolean = false,
    val cursorX: Float = 0.5f,
    val cursorY: Float = 0.5f,
    val depthMeters: Float = 0.45f,
    val isPinching: Boolean = false,
    val pinchJustStarted: Boolean = false,
    val pinchJustReleased: Boolean = false,
    val isDragging: Boolean = false,
    val dragDeltaX: Float = 0f,
    val dragDeltaY: Float = 0f,
    val scrollDeltaY: Float = 0f,
    val indexPokeTriggered: Boolean = false,
    val palmMenuTriggered: Boolean = false,
    val palmHoldProgress: Float = 0f,
    val twoHandScaleFactor: Float = 1f,
    val activeGesture: HandGestureType = HandGestureType.NONE,
    val confidence: Float = 0f,
    val trackingLostReleased: Boolean = false
)

/**
 * Clean-room spatial hand interaction pipeline:
 * - Decomposed One-Euro filtering (heavy on noisy Z depth, responsive on X/Y aim)
 * - Scale-invariant pinch ratio with hysteresis, 2-frame release latch, and fist-guard
 * - 120ms aim-freeze on pinch onset so finger convergence never jerks cursor off buttons
 * - Index-finger poke depth crossing with 150ms debounce
 * - Palm-facing hold (420ms) for universal floating menu
 * - Two-hand pinch spread ratio for window resizing
 * - Occlusion coasting (380ms) followed by GUARANTEED safe forced release (never stuck holding!)
 */
class HandPipelineCore(
    private val sensitivity: Float = 1.0f
) {
    private val filterX = OneEuroFilter(minCutoffHz = 1.4f, beta = 0.12f)
    private val filterY = OneEuroFilter(minCutoffHz = 1.4f, beta = 0.12f)
    private val filterZ = OneEuroFilter(minCutoffHz = 0.55f, beta = 0.04f)

    private var pinchActive = false
    private var openConsecutiveFrames = 0
    private var pinchStartTimeMs = 0L
    private var pinchStartCursorX = 0.5f
    private var pinchStartCursorY = 0.5f
    private var lastCursorX = 0.5f
    private var lastCursorY = 0.5f
    private var frozenAimX = 0.5f
    private var frozenAimY = 0.5f

    private var lastTrackedMs = 0L
    private var lastPokeMs = 0L
    private var prevPokeDepth = 0.5f
    private var palmHoldStartMs = 0L
    private var palmFired = false

    private var lastTwoHandSpan = 0f
    private var lastTimestampMs = 0L

    // Aim history ring buffer for pre-pinch aim freeze (120ms lookback)
    private val histTime = LongArray(16)
    private val histX = FloatArray(16)
    private val histY = FloatArray(16)
    private var histIdx = 0
    private var histCount = 0

    fun reset() {
        filterX.reset(); filterY.reset(); filterZ.reset()
        pinchActive = false
        openConsecutiveFrames = 0
        palmHoldStartMs = 0L
        palmFired = false
        lastTwoHandSpan = 0f
        histCount = 0
    }

    fun process(
        primary: HandLandmarkFrame?,
        secondary: HandLandmarkFrame?,
        nowMs: Long,
        palmMenuEnabled: Boolean = true,
        sensitivityScale: Float = sensitivity
    ): HandInteractionState {
        val dtSec = if (lastTimestampMs > 0L) ((nowMs - lastTimestampMs) / 1000f).coerceIn(0.005f, 0.2f) else 1f / 30f
        lastTimestampMs = nowMs

        // Handle tracking loss with brief coasting, then GUARANTEED safe release!
        if (primary == null || primary.confidence < 0.35f) {
            val lostMs = if (lastTrackedMs > 0L) nowMs - lastTrackedMs else Long.MAX_VALUE
            val wasPinching = pinchActive
            if (lostMs <= 380L && wasPinching) {
                return HandInteractionState(
                    tracked = false,
                    cursorX = lastCursorX,
                    cursorY = lastCursorY,
                    isPinching = true,
                    isDragging = true,
                    activeGesture = HandGestureType.PINCH_HOLD_DRAG,
                    confidence = 0f
                )
            }
            // Tracking truly lost: MUST release any held grab/pinch immediately!
            pinchActive = false
            openConsecutiveFrames = 0
            palmHoldStartMs = 0L
            palmFired = false
            lastTwoHandSpan = 0f
            return HandInteractionState(
                tracked = false,
                cursorX = lastCursorX,
                cursorY = lastCursorY,
                isPinching = false,
                pinchJustReleased = wasPinching,
                trackingLostReleased = wasPinching,
                activeGesture = HandGestureType.NONE,
                confidence = 0f
            )
        }

        lastTrackedMs = nowMs

        // Scale-invariant palm baseline
        val palmLen = max(0.03f, primary.wrist.distanceTo(primary.middleMcp))
        val pinchDist = primary.thumbTip.distanceTo(primary.indexTip)
        val pinchRatio = pinchDist / palmLen

        // Fist guard: reject false pinch when middle/ring/pinky are tightly curled into palm
        val middleCurl = primary.middleTip.distanceTo(primary.wrist) / palmLen
        val ringCurl = primary.ringTip.distanceTo(primary.wrist) / palmLen
        val pinkyCurl = primary.pinkyTip.distanceTo(primary.wrist) / palmLen
        val isClosedFist = middleCurl < 0.92f && ringCurl < 0.90f && pinkyCurl < 0.88f

        val sens = sensitivityScale.coerceIn(0.6f, 1.5f)
        val closeThreshold = 0.36f * sens
        val openThreshold = 0.52f * sens

        val prevPinch = pinchActive
        if (!pinchActive) {
            if (!isClosedFist && pinchRatio <= closeThreshold) {
                pinchActive = true
                openConsecutiveFrames = 0
                pinchStartTimeMs = nowMs
                val stableAim = lookupAimBefore(nowMs - 120L)
                frozenAimX = stableAim.first
                frozenAimY = stableAim.second
                pinchStartCursorX = frozenAimX
                pinchStartCursorY = frozenAimY
            }
        } else {
            // 2-frame open latch prevents brief landmark noise from dropping dragged windows
            if (pinchRatio >= openThreshold || isClosedFist) {
                openConsecutiveFrames++
                if (openConsecutiveFrames >= 2) {
                    pinchActive = false
                    openConsecutiveFrames = 0
                }
            } else {
                openConsecutiveFrames = 0
            }
        }

        val pinchJustStarted = pinchActive && !prevPinch
        val pinchJustReleased = !pinchActive && prevPinch

        // Raw pointer: midpoint between index tip and thumb tip
        val rawX = ((primary.indexTip.x + primary.thumbTip.x) * 0.5f).coerceIn(0f, 1f)
        val rawY = ((primary.indexTip.y + primary.thumbTip.y) * 0.5f).coerceIn(0f, 1f)
        val rawZ = primary.indexTip.z.coerceIn(0.15f, 1.5f)

        val sx = filterX.filter(rawX, dtSec).coerceIn(0f, 1f)
        val sy = filterY.filter(rawY, dtSec).coerceIn(0f, 1f)
        val sz = filterZ.filter(rawZ, dtSec).coerceIn(0.15f, 1.5f)

        // Record pre-pinch aim history when not pinching
        if (!pinchActive) {
            histTime[histIdx] = nowMs
            histX[histIdx] = sx
            histY[histIdx] = sy
            histIdx = (histIdx + 1) % histTime.size
            if (histCount < histTime.size) histCount++
        }

        // During first 160ms of pinch (click window), hold frozen aim unless clearly dragging (>0.035)
        val dragMag = hypot(sx - pinchStartCursorX, sy - pinchStartCursorY)
        val isDragging = pinchActive && (dragMag > 0.035f || (nowMs - pinchStartTimeMs) > 220L)
        val outX = if (pinchActive && !isDragging) frozenAimX else sx
        val outY = if (pinchActive && !isDragging) frozenAimY else sy

        val dx = if (isDragging) outX - lastCursorX else 0f
        val dy = if (isDragging) outY - lastCursorY else 0f
        val scrollDy = if (isDragging && abs(dy) > abs(dx) * 1.25f) dy else 0f
        lastCursorX = outX
        lastCursorY = outY

        // Index-finger direct poke detection (extended index, curled middle/ring, forward Z impulse)
        val indexExt = primary.indexTip.distanceTo(primary.wrist) / palmLen
        val pokePose = !pinchActive && indexExt > 1.45f && middleCurl < 1.15f
        val forwardPush = prevPokeDepth - sz
        val indexPoke = pokePose && forwardPush > 0.045f && (nowMs - lastPokeMs) > 180L
        if (indexPoke) lastPokeMs = nowMs
        prevPokeDepth = sz

        // Open palm facing user check (cross-product normal + all fingers extended)
        val v1 = primary.indexMcp - primary.wrist
        val v2 = primary.pinkyMcp - primary.wrist
        val normal = v1.cross(v2).normalized()
        val facingCamera = if (primary.side == HandSide.RIGHT) normal.z < -0.52f else normal.z > 0.52f
        val fingersOpen = indexExt > 1.45f && middleCurl > 1.45f && ringCurl > 1.35f && pinkyCurl > 1.20f
        val palmOpen = palmMenuEnabled && !pinchActive && facingCamera && fingersOpen

        var palmMenuTriggered = false
        var palmProgress = 0f
        if (palmOpen) {
            if (palmHoldStartMs == 0L) palmHoldStartMs = nowMs
            val held = (nowMs - palmHoldStartMs).toFloat()
            palmProgress = (held / 420f).coerceIn(0f, 1f)
            if (held >= 420f && !palmFired) {
                palmFired = true
                palmMenuTriggered = true
            }
        } else {
            palmHoldStartMs = 0L
            palmFired = false
        }

        // Two-hand pinch resize calculation
        var twoHandScale = 1f
        val bothTracked = secondary != null && secondary.confidence >= 0.40f
        if (bothTracked && pinchActive) {
            val secPalm = max(0.03f, secondary!!.wrist.distanceTo(secondary.middleMcp))
            val secPinch = (secondary.thumbTip.distanceTo(secondary.indexTip) / secPalm) <= openThreshold
            if (secPinch) {
                val span = hypot(primary.indexTip.x - secondary.indexTip.x, primary.indexTip.y - secondary.indexTip.y)
                if (lastTwoHandSpan > 0.05f && span > 0.05f) {
                    twoHandScale = (span / lastTwoHandSpan).coerceIn(0.85f, 1.18f)
                }
                lastTwoHandSpan = span
            } else {
                lastTwoHandSpan = 0f
            }
        } else {
            lastTwoHandSpan = 0f
        }

        val gesture = when {
            palmMenuTriggered -> HandGestureType.PALM_MENU
            bothTracked && abs(twoHandScale - 1f) > 0.012f -> HandGestureType.TWO_HAND_RESIZE
            indexPoke -> HandGestureType.INDEX_POKE
            abs(scrollDy) > 0.008f -> HandGestureType.SCROLL
            isDragging -> HandGestureType.PINCH_HOLD_DRAG
            pinchJustStarted -> HandGestureType.PINCH_CLICK
            else -> HandGestureType.NONE
        }

        return HandInteractionState(
            tracked = true,
            twoHandsTracked = bothTracked,
            cursorX = outX,
            cursorY = outY,
            depthMeters = sz,
            isPinching = pinchActive,
            pinchJustStarted = pinchJustStarted,
            pinchJustReleased = pinchJustReleased,
            isDragging = isDragging,
            dragDeltaX = dx,
            dragDeltaY = dy,
            scrollDeltaY = scrollDy,
            indexPokeTriggered = indexPoke,
            palmMenuTriggered = palmMenuTriggered,
            palmHoldProgress = palmProgress,
            twoHandScaleFactor = twoHandScale,
            activeGesture = gesture,
            confidence = primary.confidence,
            trackingLostReleased = false
        )
    }

    private fun lookupAimBefore(targetMs: Long): Pair<Float, Float> {
        if (histCount == 0) return lastCursorX to lastCursorY
        var bestX = lastCursorX
        var bestY = lastCursorY
        var bestDiff = Long.MAX_VALUE
        for (i in 0 until histCount) {
            val d = abs(histTime[i] - targetMs)
            if (d < bestDiff) {
                bestDiff = d
                bestX = histX[i]
                bestY = histY[i]
            }
        }
        return bestX to bestY
    }
}
