package com.example.engine

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.core.HandCursorState
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Ultra-lightweight native CameraX optical hand/motion tracker running off the UI thread.
 * Analyzes downscaled YUV frames for skin-tone + frame-diff motion centroid and rapid
 * cluster contraction (pinch proxy) so it stays silky smooth at 60 FPS with zero Shizuku
 * or heavy ML runtime downloads.
 */
class HandTrackingAnalyzer(
    private val sensitivityProvider: () -> Float,
    private val onHandState: (HandCursorState) -> Unit,
) : ImageAnalysis.Analyzer {

    private var prevLuma: ByteArray? = null
    private var prevX = 0.5f
    private var prevY = 0.5f
    private var prevSpread = 0.28f
    private var lastFrameMs = 0L

    override fun analyze(image: ImageProxy) {
        val now = System.currentTimeMillis()
        // Cap analyzer cadence to ~28 Hz so camera thread never steals UI frame budget
        if (now - lastFrameMs < 34L) {
            image.close()
            return
        }
        lastFrameMs = now

        val yPlane = image.planes.getOrNull(0)
        if (yPlane == null) {
            image.close()
            return
        }

        val width = image.width
        val height = image.height
        val yBuffer = yPlane.buffer
        val rowStride = yPlane.rowStride
        val step = (width / 40).coerceAtLeast(4)

        val sampledSize = ((width / step) + 1) * ((height / step) + 1)
        val currLuma = ByteArray(sampledSize)
        val lastLuma = prevLuma

        var sumX = 0f
        var sumY = 0f
        var sumW = 0f
        var sumX2 = 0f
        var sumY2 = 0f
        var idx = 0

        val uPlane = image.planes.getOrNull(1)
        val vPlane = image.planes.getOrNull(2)
        val hasChroma = uPlane != null && vPlane != null

        var y = 0
        while (y < height && idx < currLuma.size) {
            val rowOffset = y * rowStride
            var x = 0
            while (x < width && idx < currLuma.size) {
                val pIndex = rowOffset + x
                val luma = if (pIndex < yBuffer.limit()) (yBuffer.get(pIndex).toInt() and 0xFF) else 128
                currLuma[idx] = luma.toByte()

                var motion = 0f
                if (lastLuma != null && idx < lastLuma.size) {
                    val prev = lastLuma[idx].toInt() and 0xFF
                    val diff = abs(luma - prev)
                    if (diff > 18) motion = (diff - 18) / 140f
                }

                var skinWeight = 0f
                if (hasChroma && luma in 65..240) {
                    val cx = x / 2
                    val cy = y / 2
                    val uIdx = cy * uPlane.rowStride + cx * uPlane.pixelStride
                    val vIdx = cy * vPlane.rowStride + cx * vPlane.pixelStride
                    if (uIdx < uPlane.buffer.limit() && vIdx < vPlane.buffer.limit()) {
                        val u = uPlane.buffer.get(uIdx).toInt() and 0xFF
                        val v = vPlane.buffer.get(vIdx).toInt() and 0xFF
                        if (u in 82..126 && v in 132..176) {
                            skinWeight = 0.65f
                        }
                    }
                }

                val weight = (motion * 1.4f + skinWeight).coerceAtMost(2f)
                if (weight > 0.35f) {
                    val nx = x.toFloat() / width.toFloat()
                    val ny = y.toFloat() / height.toFloat()
                    sumX += nx * weight
                    sumY += ny * weight
                    sumX2 += nx * nx * weight
                    sumY2 += ny * ny * weight
                    sumW += weight
                }
                idx++
                x += step
            }
            y += step
        }

        prevLuma = currLuma
        image.close()

        val sens = sensitivityProvider().coerceIn(0.6f, 2.2f)
        if (sumW > 12f) {
            val rawX = (sumX / sumW).coerceIn(0f, 1f)
            val rawY = (sumY / sumW).coerceIn(0f, 1f)
            val mappedX = (0.5f + (rawX - 0.5f) * sens).coerceIn(0.04f, 0.96f)
            val mappedY = (0.5f + (rawY - 0.5f) * sens).coerceIn(0.04f, 0.96f)

            val smooth = 0.34f
            val nextX = prevX + (mappedX - prevX) * smooth
            val nextY = prevY + (mappedY - prevY) * smooth
            val velocity = hypot(nextX - prevX, nextY - prevY) * 28f

            val varX = (sumX2 / sumW) - rawX * rawX
            val varY = (sumY2 / sumW) - rawY * rawY
            val spread = kotlin.math.sqrt((varX + varY).coerceAtLeast(0.0001f))
            val isPinching = spread < prevSpread * 0.78f && sumW > 18f
            prevSpread = prevSpread * 0.85f + spread * 0.15f
            prevX = nextX
            prevY = nextY

            onHandState(
                HandCursorState(
                    normX = nextX,
                    normY = nextY,
                    velocity = velocity.coerceIn(0f, 10f),
                    isDetected = true,
                    isPinching = isPinching,
                    confidence = (sumW / 120f).coerceIn(0.15f, 1f),
                    sourceLabel = if (isPinching) "CAM-PINCH" else "CAM-HAND",
                ),
            )
        } else {
            onHandState(
                HandCursorState(
                    normX = prevX,
                    normY = prevY,
                    velocity = 0f,
                    isDetected = false,
                    isPinching = false,
                    confidence = 0f,
                    sourceLabel = "IDLE",
                ),
            )
        }
    }
}
