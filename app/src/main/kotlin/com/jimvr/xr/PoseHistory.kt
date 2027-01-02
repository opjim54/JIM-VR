package com.jimvr.xr

import kotlin.math.sqrt

/**
 * Short history of head poses (GL thread only). Each sample is the head-to-world rotation [PoseHistory.add]ed with
 * the time it describes. It lets the real-world camera picture be drawn from the head pose of the moment the frame
 * was captured instead of the current pose: the world stays in place while the head turns.
 */
class PoseHistory(private val capacity: Int = 64) {
    private val times = LongArray(capacity)
    private val poses = Array(capacity) { FloatArray(16) }
    private var count = 0
    private var next = 0

    fun clear() {
        count = 0
        next = 0
    }

    fun add(timeNanos: Long, m: FloatArray) {
        times[next] = timeNanos
        m.copyInto(poses[next], 0, 0, 16)
        next = (next + 1) % capacity
        if (count < capacity) count++
    }

    /**
     * Write into [out] the head pose at [timeNanos], blended between the two recorded samples around it, so it moves
     * smoothly with time instead of stepping from one sample to the next. False if nothing was recorded yet or
     * [timeNanos] is more than [maxAgeNanos] away from the recorded range (for example right after the app was in
     * the background, or when the time comes from a clock that does not match the head pose samples).
     */
    fun at(timeNanos: Long, out: FloatArray, maxAgeNanos: Long = MAX_AGE_NANOS): Boolean {
        if (count == 0) return false
        // Walk back from the newest sample to the first one recorded at or before [timeNanos].
        var older = -1
        var newer = -1
        for (i in 0 until count) {
            val idx = (next + capacity - 1 - i) % capacity
            if (times[idx] <= timeNanos) {
                older = idx
                break
            }
            newer = idx
        }
        if (older < 0) {
            // Before the oldest sample (for example a camera frame that started before VR did): use the oldest as it
            // is, but only while that sample is still recent enough.
            if (times[newer] - timeNanos > maxAgeNanos) return false
            poses[newer].copyInto(out, 0, 0, 16)
            return true
        }
        if (timeNanos - times[older] > maxAgeNanos) return false
        if (newer >= 0 && times[newer] - timeNanos > maxAgeNanos) return false
        val span = if (newer >= 0) times[newer] - times[older] else 0L
        if (span <= 0L) {
            poses[older].copyInto(out, 0, 0, 16)
            return true
        }
        val f = ((timeNanos - times[older]).toDouble() / span).toFloat().coerceIn(0f, 1f)
        blend(poses[older], poses[newer], f, out)
        return true
    }

    internal companion object {
        const val MAX_AGE_NANOS = 200_000_000L

        /** Rotation part of [a] and [b] mixed by [f] and re-orthonormalised (columns x, y, z of a rotation matrix). */
        @JvmStatic
        fun blend(a: FloatArray, b: FloatArray, f: Float, out: FloatArray) {
            val g = 1f - f
            // First column.
            var x = a[0] * g + b[0] * f
            var y = a[1] * g + b[1] * f
            var z = a[2] * g + b[2] * f
            var n = 1f / sqrt(x * x + y * y + z * z)
            x *= n; y *= n; z *= n
            val x0 = x; val x1 = y; val x2 = z
            // Second column, made perpendicular to the first.
            var u = a[4] * g + b[4] * f
            var v = a[5] * g + b[5] * f
            var w = a[6] * g + b[6] * f
            val d = u * x0 + v * x1 + w * x2
            u -= d * x0; v -= d * x1; w -= d * x2
            n = 1f / sqrt(u * u + v * v + w * w)
            u *= n; v *= n; w *= n
            // Third column: cross product of the first two keeps it a proper rotation.
            out[0] = x0; out[1] = x1; out[2] = x2; out[3] = 0f
            out[4] = u; out[5] = v; out[6] = w; out[7] = 0f
            out[8] = x1 * w - x2 * v; out[9] = x2 * u - x0 * w; out[10] = x0 * v - x1 * u; out[11] = 0f
            out[12] = 0f; out[13] = 0f; out[14] = 0f; out[15] = 1f
        }
    }
}
