package com.example.engine

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.example.core.HandCursorState
import kotlin.math.hypot

/**
 * Converts live hand tracking pinch gestures or steady gaze dwell into real
 * Android MotionEvents dispatched on the Activity's root view, enabling genuine
 * hands-free click and drag control across EVERY screen, button, and floating window.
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

    private val dwellDurationMs = 950L
    private val dwellRadiusNorm = 0.045f

    fun process(rootView: View, cursor: HandCursorState, enabled: Boolean) {
        if (!enabled || !cursor.isDetected) {
            if (isPointerDown) {
                dispatchEvent(rootView, MotionEvent.ACTION_UP, lastX, lastY)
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

        // 1. Direct optical pinch-to-click / pinch-and-drag
        if (cursor.isPinching) {
            dwellStartMs = 0L
            onDwellProgress(0f)
            if (!isPointerDown && (now - lastPinchClickMs > 280L)) {
                downTimeMs = now
                dispatchEvent(rootView, MotionEvent.ACTION_DOWN, x, y)
                isPointerDown = true
                lastPinchClickMs = now
                onClickHaptic()
            } else if (isPointerDown) {
                dispatchEvent(rootView, MotionEvent.ACTION_MOVE, x, y)
            }
            return
        } else if (isPointerDown) {
            dispatchEvent(rootView, MotionEvent.ACTION_UP, x, y)
            isPointerDown = false
        }

        // 2. Gaze / steady-hand dwell click
        val drift = hypot(x - dwellAnchorX, y - dwellAnchorY)
        if (drift > dwellRadiusNorm || dwellStartMs == 0L) {
            dwellAnchorX = x
            dwellAnchorY = y
            dwellStartMs = now
            dwellClicked = false
            onDwellProgress(0f)
        } else if (!dwellClicked) {
            val elapsed = now - dwellStartMs
            val progress = (elapsed.toFloat() / dwellDurationMs.toFloat()).coerceIn(0f, 1f)
            onDwellProgress(progress)
            if (progress >= 1f) {
                dwellClicked = true
                onClickHaptic()
                downTimeMs = now
                dispatchEvent(rootView, MotionEvent.ACTION_DOWN, x, y)
                dispatchEvent(rootView, MotionEvent.ACTION_UP, x, y)
                onDwellProgress(0f)
            }
        }
    }

    private fun dispatchEvent(rootView: View, action: Int, normX: Float, normY: Float) {
        val px = normX * rootView.width.toFloat()
        val py = normY * rootView.height.toFloat()
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(
            downTimeMs,
            now,
            action,
            px,
            py,
            0,
        )
        rootView.dispatchTouchEvent(event)
        event.recycle()
    }
}
