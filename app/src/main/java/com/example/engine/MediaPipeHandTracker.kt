package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.core.HandCursorState
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Pure JVM-testable math helpers for MediaPipe 21-landmark hand gesture decoding.
 */
object HandGestureMath {
    const val WRIST = 0
    const val THUMB_TIP = 4
    const val INDEX_MCP = 5
    const val INDEX_PIP = 6
    const val INDEX_TIP = 8
    const val MIDDLE_MCP = 9
    const val MIDDLE_PIP = 10
    const val MIDDLE_TIP = 12
    const val RING_PIP = 14
    const val RING_TIP = 16
    const val PINKY_MCP = 17
    const val PINKY_PIP = 18
    const val PINKY_TIP = 20

    const val PINCH_ON_RATIO = 0.36f
    const val PINCH_OFF_RATIO = 0.50f
    const val PINCH_FAR_RATIO = 1.05f

    data class Point3(val x: Float, val y: Float, val z: Float)

    fun distance3D(a: Point3, b: Point3): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        val dz = a.z - b.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    /** Scale-invariant ratio: thumb-index tip distance divided by palm size (wrist -> middle MCP). */
    fun computePinchRatio(points: List<Point3>): Float {
        if (points.size <= PINKY_TIP) return 1f
        val palmLen = distance3D(points[WRIST], points[MIDDLE_MCP]).coerceAtLeast(1e-4f)
        return distance3D(points[THUMB_TIP], points[INDEX_TIP]) / palmLen
    }

    fun pinchStrengthFromRatio(ratio: Float): Float =
        ((PINCH_FAR_RATIO - ratio) / (PINCH_FAR_RATIO - PINCH_ON_RATIO)).coerceIn(0f, 1f)

    /** True when at least 3 of the 4 fingers (index..pinky) are clearly extended beyond their PIP joint. */
    fun areFingersOpen(points: List<Point3>): Boolean {
        if (points.size <= PINKY_TIP) return false
        val wrist = points[WRIST]
        var extended = 0
        val pairs = intArrayOf(INDEX_TIP, INDEX_PIP, MIDDLE_TIP, MIDDLE_PIP, RING_TIP, RING_PIP, PINKY_TIP, PINKY_PIP)
        var i = 0
        while (i < pairs.size) {
            val tipDist = distance3D(points[pairs[i]], wrist)
            val pipDist = distance3D(points[pairs[i + 1]], wrist)
            if (tipDist > pipDist * 1.12f) extended++
            i += 2
        }
        return extended >= 3
    }

    /**
     * Checks whether the palm faces the camera using signed 2D cross product of
     * (index_mcp - wrist) x (pinky_mcp - wrist) matched to handedness.
     */
    fun isPalmFacingCamera(points: List<Point3>, isRightHand: Boolean, mirroredView: Boolean): Boolean {
        if (points.size <= PINKY_MCP) return false
        val w = points[WRIST]
        val idx = points[INDEX_MCP]
        val pnk = points[PINKY_MCP]
        val ax = idx.x - w.x
        val ay = idx.y - w.y
        val bx = pnk.x - w.x
        val by = pnk.y - w.y
        val crossZ = ax * by - ay * bx
        val adjusted = if (mirroredView) -crossZ else crossZ
        return if (isRightHand) adjusted < -0.004f else adjusted > 0.004f
    }

    /**
     * Debounced hysteresis pinch tracker allowing brief occlusion during drag gestures.
     */
    class PinchStateTracker(
        private val onFramesRequired: Int = 2,
        private val offFramesRequired: Int = 2,
        private val maxDropFramesWhilePinched: Int = 10,
        private val maxDropFramesWhenIdle: Int = 5,
    ) {
        var isPinching: Boolean = false
            private set
        private var closeStreak = 0
        private var openStreak = 0
        private var missedFrames = 0

        fun update(pinchRatio: Float): Boolean {
            missedFrames = 0
            if (!isPinching) {
                closeStreak = if (pinchRatio < PINCH_ON_RATIO) closeStreak + 1 else 0
                if (closeStreak >= onFramesRequired) {
                    isPinching = true
                    openStreak = 0
                }
            } else {
                openStreak = if (pinchRatio > PINCH_OFF_RATIO) openStreak + 1 else 0
                if (openStreak >= offFramesRequired) {
                    isPinching = false
                    closeStreak = 0
                }
            }
            return isPinching
        }

        /** Returns true if hand should be considered fully lost. */
        fun onHandMissing(): Boolean {
            missedFrames++
            val limit = if (isPinching) maxDropFramesWhilePinched else maxDropFramesWhenIdle
            if (missedFrames >= limit) {
                isPinching = false
                closeStreak = 0
                openStreak = 0
                return true
            }
            return false
        }

        fun reset() {
            isPinching = false
            closeStreak = 0
            openStreak = 0
            missedFrames = 0
        }
    }

    /**
     * Tracks a steady palm-facing hold (~400ms) to trigger Universal Menu without flicker.
     */
    class PalmHoldTrigger(private val holdDurationMs: Long = 420L) {
        private var holdStartMs = 0L
        private var firedForCurrentHold = false
        var progress: Float = 0f
            private set

        /** Returns true once on the frame the hold threshold completes. */
        fun update(isPalmPose: Boolean, nowMs: Long): Boolean {
            if (!isPalmPose) {
                holdStartMs = 0L
                firedForCurrentHold = false
                progress = 0f
                return false
            }
            if (holdStartMs == 0L) {
                holdStartMs = nowMs
                progress = 0f
                return false
            }
            val elapsed = (nowMs - holdStartMs).coerceAtLeast(0L)
            progress = (elapsed.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
            if (!firedForCurrentHold && elapsed >= holdDurationMs) {
                firedForCurrentHold = true
                return true
            }
            return false
        }

        fun reset() {
            holdStartMs = 0L
            firedForCurrentHold = false
            progress = 0f
        }
    }
}

/**
 * Real MediaPipe 21-landmark hand tracker running off the UI thread on CameraX frames.
 * Features:
 * - One Euro Filter smoothing on cursor X/Y (low jitter when still, snappy when fast)
 * - Scale-invariant 3D pinch ratio with hysteresis + occlusion grace period
 * - Open-palm facing menu gesture (hold ~420ms)
 * - Pinch-drag scroll velocity delta
 * - Optional downsampled luma callback for optical-flow head yaw fallback on no-gyro devices
 * - Automatic honest fallback to lightweight skin/motion HandTrackingAnalyzer if MediaPipe init fails
 */
class MediaPipeHandTracker(
    context: Context,
    private val sensitivityProvider: () -> Float,
    private val mirrorHorizontalProvider: () -> Boolean,
    private val palmMenuEnabledProvider: () -> Boolean,
    private val throttleIntervalMsProvider: () -> Long = { 34L },
    private val onHandState: (HandCursorState) -> Unit,
    private val onPalmMenuToggle: () -> Unit = {},
    private val onLumaFrame: ((ByteArray, Int, Int, Long) -> Unit)? = null,
) : ImageAnalysis.Analyzer {

    private val appContext = context.applicationContext
    private var landmarker: HandLandmarker? = null
    private var initAttempted = false
    private var usingMediaPipe = false
    private var lastFrameMs = 0L
    private var lastEmitMs = 0L
    private var prevSmoothedX = 0.5f
    private var prevSmoothedY = 0.5f

    private val filterX = OneEuroFilter(minCutoffHz = 1.4f, speedSlope = 0.055f)
    private val filterY = OneEuroFilter(minCutoffHz = 1.4f, speedSlope = 0.055f)
    private val pinchTracker = HandGestureMath.PinchStateTracker()
    private val palmTrigger = HandGestureMath.PalmHoldTrigger(420L)

    private val fallbackAnalyzer = HandTrackingAnalyzer(
        sensitivityProvider = sensitivityProvider,
        onHandState = onHandState,
    )

    // Reusable buffers to keep GC churn minimal
    private var argbBuffer: IntArray? = null
    private var workBitmap: Bitmap? = null
    private var rotatedBitmap: Bitmap? = null
    private var lumaGrid: ByteArray? = null
    private val matrix = Matrix()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    val isMediaPipeActive: Boolean get() = usingMediaPipe

    private fun ensureInitialized() {
        if (initAttempted) return
        initAttempted = true
        // Try CPU delegate first for maximum compatibility across budget Android GPUs; GPU can be erratic headless
        val cpuAttempt = runCatching {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath("hand_landmarker.task")
                .setDelegate(Delegate.CPU)
                .build()
            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setNumHands(1)
                .setMinHandDetectionConfidence(0.45f)
                .setMinHandPresenceConfidence(0.45f)
                .setMinTrackingConfidence(0.42f)
                .build()
            HandLandmarker.createFromOptions(appContext, options)
        }
        landmarker = cpuAttempt.getOrNull()
        usingMediaPipe = landmarker != null
    }

    override fun analyze(image: ImageProxy) {
        val now = SystemClock.uptimeMillis()
        val interval = throttleIntervalMsProvider().coerceIn(28L, 120L)
        if (now - lastFrameMs < interval) {
            image.close()
            return
        }
        val dtSec = if (lastEmitMs == 0L) 0.033f else ((now - lastEmitMs) / 1000f).coerceIn(0.008f, 0.25f)
        lastFrameMs = now

        // Feed compact luma grid to visual optical-flow estimator if caller needs no-gyro fallback
        onLumaFrame?.let { callback ->
            extractCompactLuma(image)?.let { (grid, gw, gh) ->
                callback(grid, gw, gh, now)
            }
        }

        ensureInitialized()
        val mp = landmarker
        if (mp == null) {
            fallbackAnalyzer.analyze(image)
            return
        }

        val bitmap = yuvToScaledRotatedBitmap(image)
        image.close()
        if (bitmap == null) return

        val result = runCatching {
            val mpImage = BitmapImageBuilder(bitmap).build()
            mp.detect(mpImage)
        }.getOrNull()

        val hands = result?.landmarks()
        if (hands.isNullOrEmpty()) {
            val lost = pinchTracker.onHandMissing()
            palmTrigger.reset()
            if (lost) {
                filterX.reset()
                filterY.reset()
                onHandState(
                    HandCursorState(
                        normX = prevSmoothedX,
                        normY = prevSmoothedY,
                        isDetected = false,
                        isPinching = false,
                        confidence = 0f,
                        usingMediaPipe = true,
                        sourceLabel = "IDLE",
                    ),
                )
            }
            return
        }

        val rawHand: List<NormalizedLandmark> = hands[0]
        val handednessList = result.handednesses()
        val rawScore = handednessList.firstOrNull()?.firstOrNull()?.score() ?: 0.75f
        val category = handednessList.firstOrNull()?.firstOrNull()?.categoryName() ?: "Right"
        val isRight = category.equals("Right", ignoreCase = true)
        val mirrorX = mirrorHorizontalProvider()

        val points3 = rawHand.map { lm ->
            HandGestureMath.Point3(
                x = if (mirrorX) 1f - lm.x() else lm.x(),
                y = lm.y(),
                z = lm.z(),
            )
        }
        val landmarks2d = points3.map { it.x to it.y }

        // Cursor tracks midpoint of thumb tip & index tip during pinch, or index tip when pointing
        val ratio = HandGestureMath.computePinchRatio(points3)
        val pinchStrength = HandGestureMath.pinchStrengthFromRatio(ratio)
        val isPinching = pinchTracker.update(ratio)
        val anchor = if (isPinching) {
            val tx = points3[HandGestureMath.THUMB_TIP].x
            val ty = points3[HandGestureMath.THUMB_TIP].y
            val ix = points3[HandGestureMath.INDEX_TIP].x
            val iy = points3[HandGestureMath.INDEX_TIP].y
            ((tx + ix) * 0.5f) to ((ty + iy) * 0.5f)
        } else {
            points3[HandGestureMath.INDEX_TIP].x to points3[HandGestureMath.INDEX_TIP].y
        }

        val sens = sensitivityProvider().coerceIn(0.6f, 2.2f)
        val mappedX = (0.5f + (anchor.first - 0.5f) * sens).coerceIn(0.02f, 0.98f)
        val mappedY = (0.5f + (anchor.second - 0.5f) * sens).coerceIn(0.02f, 0.98f)

        val sx = filterX.filter(mappedX, dtSec).coerceIn(0.02f, 0.98f)
        val sy = filterY.filter(mappedY, dtSec).coerceIn(0.02f, 0.98f)
        val dx = sx - prevSmoothedX
        val dy = sy - prevSmoothedY
        val velocity = (hypot(dx, dy) / dtSec).coerceIn(0f, 12f)
        val scrollDeltaY = if (isPinching) dy else 0f

        prevSmoothedX = sx
        prevSmoothedY = sy
        lastEmitMs = now

        val palmOpen = HandGestureMath.areFingersOpen(points3)
        val palmFacing = palmOpen &&
            !isPinching &&
            pinchStrength < 0.4f &&
            HandGestureMath.isPalmFacingCamera(points3, isRight, mirrorX)

        if (palmMenuEnabledProvider() && palmTrigger.update(palmFacing, now)) {
            onPalmMenuToggle()
        } else if (!palmMenuEnabledProvider()) {
            palmTrigger.reset()
        }

        val gestureLabel = when {
            isPinching && hypot(dx, dy) > 0.015f -> "Pinch Drag"
            isPinching -> "Pinch Select"
            palmFacing -> "Open Palm Menu"
            velocity > 1.8f -> "Air Swipe"
            else -> "Pointing"
        }

        onHandState(
            HandCursorState(
                normX = sx,
                normY = sy,
                velocity = velocity,
                scrollDeltaY = scrollDeltaY,
                isDetected = true,
                isPinching = isPinching,
                pinchStrength = pinchStrength,
                confidence = rawScore.coerceIn(0.1f, 1f),
                palmFacing = palmFacing,
                palmMenuProgress = palmTrigger.progress,
                gestureLabel = gestureLabel,
                usingMediaPipe = true,
                landmarks = landmarks2d,
                sourceLabel = if (isPinching) "CAM-PINCH" else "CAM-MP",
            ),
        )
    }

    private fun extractCompactLuma(image: ImageProxy): Triple<ByteArray, Int, Int>? {
        val yPlane = image.planes.getOrNull(0) ?: return null
        val gw = 32
        val gh = 24
        val out = lumaGrid ?: ByteArray(gw * gh).also { lumaGrid = it }
        val buf = yPlane.buffer
        val limit = buf.limit()
        val rowStride = yPlane.rowStride
        val stepX = (image.width / gw).coerceAtLeast(1)
        val stepY = (image.height / gh).coerceAtLeast(1)
        var idx = 0
        for (gy in 0 until gh) {
            val rowOff = (gy * stepY).coerceAtMost(image.height - 1) * rowStride
            for (gx in 0 until gw) {
                val p = rowOff + (gx * stepX).coerceAtMost(image.width - 1)
                out[idx++] = if (p < limit) buf.get(p) else 128.toByte()
            }
        }
        return Triple(out, gw, gh)
    }

    private fun yuvToScaledRotatedBitmap(image: ImageProxy): Bitmap? {
        val planes = image.planes
        if (planes.size < 3) return null
        val srcW = image.width
        val srcH = image.height
        val targetMax = 320
        val scale = (targetMax.toFloat() / maxOf(srcW, srcH).toFloat()).coerceAtMost(1f)
        val dstW = (srcW * scale).toInt().coerceAtLeast(64)
        val dstH = (srcH * scale).toInt().coerceAtLeast(64)
        val pixels = argbBuffer?.takeIf { it.size == dstW * dstH } ?: IntArray(dstW * dstH).also { argbBuffer = it }

        val yBuf = planes[0].buffer
        val uBuf = planes[1].buffer
        val vBuf = planes[2].buffer
        val yRow = planes[0].rowStride
        val uRow = planes[1].rowStride
        val vRow = planes[2].rowStride
        val uPix = planes[1].pixelStride
        val vPix = planes[2].pixelStride
        val yLim = yBuf.limit()
        val uLim = uBuf.limit()
        val vLim = vBuf.limit()

        var outIdx = 0
        for (dy in 0 until dstH) {
            val sy = (dy * srcH) / dstH
            val yOff = sy * yRow
            val uvRow = sy shr 1
            for (dx in 0 until dstW) {
                val sx = (dx * srcW) / dstW
                val uvCol = sx shr 1
                val yi = yOff + sx
                val ui = uvRow * uRow + uvCol * uPix
                val vi = uvRow * vRow + uvCol * vPix
                val yVal = if (yi < yLim) (yBuf.get(yi).toInt() and 0xFF) else 128
                val uVal = (if (ui < uLim) (uBuf.get(ui).toInt() and 0xFF) else 128) - 128
                val vVal = (if (vi < vLim) (vBuf.get(vi).toInt() and 0xFF) else 128) - 128
                val r = (yVal + (1.370705f * vVal).toInt()).coerceIn(0, 255)
                val g = (yVal - (0.337633f * uVal).toInt() - (0.698001f * vVal).toInt()).coerceIn(0, 255)
                val b = (yVal + (1.732446f * uVal).toInt()).coerceIn(0, 255)
                pixels[outIdx++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        val work = workBitmap?.takeIf { it.width == dstW && it.height == dstH }
            ?: Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888).also { workBitmap = it }
        work.setPixels(pixels, 0, dstW, 0, 0, dstW, dstH)

        val deg = image.imageInfo.rotationDegrees
        if (deg == 0) return work

        val rotW = if (deg == 90 || deg == 270) dstH else dstW
        val rotH = if (deg == 90 || deg == 270) dstW else dstH
        val rot = rotatedBitmap?.takeIf { it.width == rotW && it.height == rotH }
            ?: Bitmap.createBitmap(rotW, rotH, Bitmap.Config.ARGB_8888).also { rotatedBitmap = it }
        matrix.reset()
        matrix.postTranslate(-dstW * 0.5f, -dstH * 0.5f)
        matrix.postRotate(deg.toFloat())
        matrix.postTranslate(rotW * 0.5f, rotH * 0.5f)
        Canvas(rot).drawBitmap(work, matrix, paint)
        return rot
    }

    fun close() {
        runCatching { landmarker?.close() }
        landmarker = null
        usingMediaPipe = false
    }
}
