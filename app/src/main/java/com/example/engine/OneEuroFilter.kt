package com.example.engine

import kotlin.math.PI
import kotlin.math.abs

/**
 * Allocation-free adaptive low-pass filter (One Euro algorithm) that suppresses
 * cursor jitter when stationary while preserving low-latency responsiveness during fast swipes.
 */
class OneEuroFilter(
    var minCutoffHz: Float = 1.2f,
    var speedSlope: Float = 0.04f,
    var derivativeCutoffHz: Float = 1.0f,
) {
    private var initialized = false
    private var previousValue = 0f
    private var previousDerivative = 0f

    val lastVelocity: Float get() = previousDerivative

    fun reset() {
        initialized = false
        previousValue = 0f
        previousDerivative = 0f
    }

    fun filter(value: Float, dtSeconds: Float): Float {
        if (!initialized || dtSeconds <= 1e-5f) {
            initialized = true
            previousValue = value
            previousDerivative = 0f
            return value
        }
        val rawDerivative = (value - previousValue) / dtSeconds
        val smoothedDerivative = blend(
            current = rawDerivative,
            previous = previousDerivative,
            factor = smoothingFactor(derivativeCutoffHz, dtSeconds),
        )
        previousDerivative = smoothedDerivative
        val adaptiveCutoff = (minCutoffHz + speedSlope * abs(smoothedDerivative)).coerceAtLeast(0.1f)
        val filtered = blend(
            current = value,
            previous = previousValue,
            factor = smoothingFactor(adaptiveCutoff, dtSeconds),
        )
        previousValue = filtered
        return filtered
    }

    private fun smoothingFactor(cutoffHz: Float, dtSeconds: Float): Float {
        val omega = 2f * PI.toFloat() * cutoffHz * dtSeconds
        return omega / (omega + 1f)
    }

    private fun blend(current: Float, previous: Float, factor: Float): Float =
        previous + factor * (current - previous)
}

/**
 * Dual-threshold hysteresis gate to eliminate rapid toggling / false double clicks
 * when noisy sensor or vision ratios hover near a threshold.
 */
class HysteresisGate(
    private val activateThreshold: Float,
    private val releaseThreshold: Float,
    private val activeBelow: Boolean = true,
) {
    var isActive: Boolean = false
        private set

    fun reset() {
        isActive = false
    }

    /** Returns true if active state changed into active on this update. */
    fun update(value: Float): Boolean {
        val wasActive = isActive
        isActive = if (activeBelow) {
            if (isActive) value < releaseThreshold else value < activateThreshold
        } else {
            if (isActive) value > releaseThreshold else value > activateThreshold
        }
        return isActive && !wasActive
    }
}
