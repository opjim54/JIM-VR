package com.example.engine

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.example.core.HandCursorState
import kotlin.math.hypot

/**
 * Converts live hand tracking pinch gestures, controller cursors, OR steady head-gaze dwell
 * into real Android MotionEvents dispatched on the root View.
 * Includes exact SBS left-eye coordinate mapping so VR Box gaze/pinch hits true UI positions.
 */
class GazePinchDispatcher(
    private val onDwellProgress: (Float) -> Unit,
    private val onClickHaptic: () -> Unit,
) {
    private var isPointerDown = false
    private var downTimeMs = 0L
    private var lastX = 0.5f
    private var lastY = 0.5f
    private var dwellAnchorX = 0.5f
    private var dwellAnchorY = 0.5f
    private var dwellStartMs = 0L
    private var dwellClicked = false
    private var lastPinchClickMs = 0L
    private var lastEdgeScrollMs = 0L

    fun process(
        rootView: View,
        cursor: HandCursorState,
        enabled: Boolean,
        sbsEnabled: Boolean = false,
        dwellDurationMs: Int = 950,
    ) {
        if (!enabled || !cursor.isDetected) {
            if (isPointerDown) {
                dispatchEvent(rootView, MotionEvent.ACTION_UP, lastX, lastY, sbsEnabled)
                isPointerDown = false
            }
            dwellStartMs = 0L
            dwellClicked = false
            onDwellProgress(0f)
            return
        }

        val now = SystemClock.uptimeMillis()
        val x = cursor.normX.coerceIn(0.02f, 0.98f)
        val y = cursor.normY.coerceIn(0.02f, 0.98f)
        lastX = x
        lastY = y

        // 1. Direct pinch-to-click / pinch-and-drag (works for hand, controller, companion phone)
        if (cursor.isPinching) {
            dwellStartMs = 0L
            onDwellProgress(0f)
            if (!isPointerDown && (now - lastPinchClickMs > 260L)) {
                downTimeMs = now
                dispatchEvent(rootView, MotionEvent.ACTION_DOWN, x, y, sbsEnabled)
                isPointerDown = true
                lastPinchClickMs = now
                onClickHaptic()
            } else if (isPointerDown) {
                dispatchEvent(rootView, MotionEvent.ACTION_MOVE, x, y, sbsEnabled)
            }
            return
        } else if (isPointerDown) {
            dispatchEvent(rootView, MotionEvent.ACTION_UP, x, y, sbsEnabled)
            isPointerDown = false
        }

        // 2. Gentle gaze-edge auto-scroll when staring near top or bottom 8% margin
        if ((y < 0.08f || y > 0.92f) && now - lastEdgeScrollMs > 180L) {
            lastEdgeScrollMs = now
            val scrollDir = if (y < 0.08f) 1f else -1f
            dispatchScroll(rootView, x, y, scrollDir * 1.4f, sbsEnabled)
        }

        // 3. Configurable gaze / pointer dwell click
        val dwellTargetMs = dwellDurationMs.coerceIn(400, 2000).toLong()
        val drift = hypot(x - dwellAnchorX, y - dwellAnchorY)
        if (drift > DWELL_RADIUS_NORM || dwellStartMs == 0L) {
            dwellAnchorX = x
            dwellAnchorY = y
            dwellStartMs = now
            dwellClicked = false
            onDwellProgress(0f)
        } else if (!dwellClicked) {
            val elapsed = now - dwellStartMs
            val progress = (elapsed.toFloat() / dwellTargetMs.toFloat()).coerceIn(0f, 1f)
            onDwellProgress(progress)
            if (progress >= 1f) {
                dwellClicked = true
                onClickHaptic()
                downTimeMs = now
                dispatchEvent(rootView, MotionEvent.ACTION_DOWN, x, y, sbsEnabled)
                dispatchEvent(rootView, MotionEvent.ACTION_UP, x, y, sbsEnabled)
                onDwellProgress(0f)
            }
        }
    }

    /** Programmatic instant click (for gamepad A / companion remote tap). */
    fun clickNow(rootView: View, normX: Float, normY: Float, sbsEnabled: Boolean) {
        val now = SystemClock.uptimeMillis()
        downTimeMs = now
        onClickHaptic()
        dispatchEvent(rootView, MotionEvent.ACTION_DOWN, normX, normY, sbsEnabled)
        dispatchEvent(rootView, MotionEvent.ACTION_UP, normX, normY, sbsEnabled)
    }

    /** Programmatic vertical scroll (for controller D-pad / L1-R1). */
    fun scrollBy(rootView: View, normX: Float, normY: Float, deltaV: Float, sbsEnabled: Boolean) {
        dispatchScroll(rootView, normX, normY, deltaV, sbsEnabled)
    }

    private fun dispatchEvent(rootView: View, action: Int, normX: Float, normY: Float, sbsEnabled: Boolean) {
        val (px, py) = mapNormalizedToRootPx(normX, normY, rootView.width, rootView.height, sbsEnabled)
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(downTimeMs, now, action, px, py, 0)
        rootView.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun dispatchScroll(rootView: View, normX: Float, normY: Float, deltaV: Float, sbsEnabled: Boolean) {
        val (px, py) = mapNormalizedToRootPx(normX, normY, rootView.width, rootView.height, sbsEnabled)
        val now = SystemClock.uptimeMillis()
        val props = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE })
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                x = px
                y = py
                setAxisValue(MotionEvent.AXIS_VSCROLL, deltaV)
            },
        )
        val event = MotionEvent.obtain(
            now, now, MotionEvent.ACTION_SCROLL,
            1, props, coords, 0, 0, 1f, 1f, 0, 0,
            android.view.InputDevice.SOURCE_MOUSE, 0,
        )
        rootView.dispatchGenericMotionEvent(event)
        event.recycle()
    }

    companion object {
        const val DWELL_RADIUS_NORM = 0.045f

        /** Pure JVM-testable coordinate mapper: maps normalized [0..1] eye cursor into Activity root px. */
        fun mapNormalizedToRootPx(
            normX: Float,
            normY: Float,
            rootWidthPx: Int,
            rootHeightPx: Int,
            sbsEnabled: Boolean,
        ): Pair<Float, Float> {
            val w = rootWidthPx.coerceAtLeast(1).toFloat()
            val h = rootHeightPx.coerceAtLeast(1).toFloat()
            val eyeWidth = if (sbsEnabled) w * 0.5f else w
            return (normX.coerceIn(0f, 1f) * eyeWidth) to (normY.coerceIn(0f, 1f) * h)
        }
    }
}
