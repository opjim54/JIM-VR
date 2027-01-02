package com.jimvr.xr

import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Smooth room-tracking view orientation (pure math, GL thread only).
 *
 * The rendered view is always the phone's gyro pose (smooth at display rate) turned by a slowly eased world-frame
 * correction E that anchors it to ARCore: E follows ARCore's display orientation of each camera frame against the
 * gyro pose at that frame's capture time. Taking ARCore's orientation of every frame directly would pass ARCore's
 * frame-to-frame pose noise straight into the view (the whole picture and every window seen as a 30 Hz shake);
 * easing E keeps the anchor (no drift against the room) while the noise is filtered out. E is a rotation matrix
 * (columns x, y, z). The same construction works in pose-history space: see [PoseHistory.blend].
 */
class ViewLock {
    /** Eased world-frame correction E: rendered orientation = E * gyro. */
    private val err = FloatArray(16)
    private val target = FloatArray(16)
    private val tmp = FloatArray(16)
    private val next = FloatArray(16)
    private val prevErr = FloatArray(16)

    /** True once an anchor has been taken. */
    var active = false
        private set
    /** Size (radians) of the last change of E, for the tracking stats line ([Room]). */
    var lastStep = 0f
        private set

    fun reset() {
        active = false
        lastStep = 0f
    }

    /**
     * New anchor from ARCore: [arc] is ARCore's display orientation of the newest camera frame, [gyroAtFrame] the
     * gyro pose at the moment that frame was captured, [frameDt] the time (s) since the previous anchor.
     */
    fun anchor(arc: FloatArray, gyroAtFrame: FloatArray, frameDt: Float) {
        // target = arc * gyroAtFrame^T: the world-frame rotation that turns the gyro pose into ARCore's pose.
        transpose(gyroAtFrame, tmp)
        mul(target, arc, tmp)
        if (!active) {
            target.copyInto(err)
            active = true
            lastStep = 0f
            return
        }
        if (angle(err, target) > SNAP) {
            // ARCore's world was reset (relocalised): follow it at once instead of easing the view around.
            target.copyInto(err)
            lastStep = 0f
            return
        }
        val f = 1f - exp(-frameDt.coerceIn(0.004f, 0.25f) / TAU)
        err.copyInto(prevErr)
        PoseHistory.blend(err, target, f, next)
        next.copyInto(err)
        lastStep = angle(prevErr, err)
    }

    /**
     * Rendered orientation: [gyro] (head pose now) corrected by the eased anchor, written to [out].
     * False when there is no anchor yet: the caller then uses [gyro] unchanged.
     */
    fun apply(gyro: FloatArray, out: FloatArray): Boolean {
        if (!active) return false
        mul(out, err, gyro)
        return true
    }

    companion object {
        /** Time constant (s) of the eased anchor: ARCore frame-to-frame orientation noise drops about 3x at 30 fps. */
        private const val TAU = 0.3f
        /** Anchor changes larger than this (radians, about 6 degrees) are an ARCore world reset, not noise. */
        private const val SNAP = 0.1f

        /** Rotation product out = a * b (translation ignored). */
        private fun mul(out: FloatArray, a: FloatArray, b: FloatArray) {
            for (c in 0..2) {
                val b0 = b[c * 4]; val b1 = b[c * 4 + 1]; val b2 = b[c * 4 + 2]
                for (r in 0..2) out[c * 4 + r] = a[r] * b0 + a[4 + r] * b1 + a[8 + r] * b2
            }
            out[3] = 0f; out[7] = 0f; out[11] = 0f; out[12] = 0f; out[13] = 0f; out[14] = 0f; out[15] = 1f
        }

        private fun transpose(a: FloatArray, out: FloatArray) {
            for (c in 0..2) for (r in 0..2) out[c * 4 + r] = a[r * 4 + c]
            out[3] = 0f; out[7] = 0f; out[11] = 0f; out[12] = 0f; out[13] = 0f; out[14] = 0f; out[15] = 1f
        }

        /** Rotation angle (radians) between the rotation parts of [a] and [b]. */
        private fun angle(a: FloatArray, b: FloatArray): Float {
            var tr = 0f
            for (c in 0..2) for (r in 0..2) tr += a[c * 4 + r] * b[c * 4 + r]
            return acos(((tr - 1f) * 0.5f).coerceIn(-1f, 1f))
        }
    }
}

/**
 * Eye position for room tracking (pure math, GL thread only): ARCore's camera position low-pass filtered so
 * frame-to-frame pose noise does not shake the windows or the app library. While the head is still (or moving
 * steadily, so the prediction is right) the low-pass is long and ARCore's position noise is filtered out almost
 * completely; when the motion changes (start, stop, turn) the residual grows and the low-pass opens up at once,
 * so real movement is followed without lag or overshoot. It is deliberately NOT moved ahead:
 * the camera picture is drawn from the pose of the frame it came from, so keeping the windows at that same
 * position keeps them glued to the room picture while the head moves. Moving the eye ahead by a measured speed
 * only adds noise (the speed estimate is noisy and late) and makes the windows swing past the room whenever the
 * head stops; the smoothing alone has a gain below 1 at every frequency and no overshoot at all.
 */
class EyeSmooth {
    /** Smoothed ARCore position (meters, scene frame) of the newest accepted frame. */
    private val pos = FloatArray(3)
    /** Eased head speed (m/s, scene frame): used only to predict where the next frame should be (glitch gate). */
    private val vel = FloatArray(3)
    /** Last accepted ARCore position and its time (for the speed estimate). */
    private val prev = FloatArray(3)
    private var prevTime = 0L
    /** First position of a run of frames that disagree with the prediction, and how many frames the run has lasted. */
    private val away = FloatArray(3)
    private var awayCount = 0
    private var stamp = 0L

    /** True after the first tracked frame. */
    val ready get() = stamp != 0L

    fun reset() {
        stamp = 0L
        prevTime = 0L
        awayCount = 0
        for (i in 0..2) { pos[i] = 0f; vel[i] = 0f; prev[i] = 0f; away[i] = 0f }
    }

    /** Tracking lost: stay at the last position (the speed estimate restarts from the next frame). */
    fun hold() {
        vel[0] = 0f; vel[1] = 0f; vel[2] = 0f
        prevTime = 0L
        awayCount = 0
    }

    /** New tracked ARCore position p[off], p[off + 1], p[off + 2] (meters) captured at [timeNs] (ARCore frame timestamp). */
    fun add(p: FloatArray, off: Int, timeNs: Long) {
        val px = p[off]; val py = p[off + 1]; val pz = p[off + 2]
        if (stamp == 0L || timeNs <= stamp) {
            // First frame, or time went backwards (session restarted): start again from this frame, at rest.
            start(px, py, pz, timeNs)
            return
        }
        val dt = (timeNs - stamp) * 1e-9f
        if (dt > GAP) {
            // Long gap (frames stopped): nothing to smooth against.
            start(px, py, pz, timeNs)
            return
        }
        // Where this frame should be if the head kept moving as before.
        val ax = pos[0] + vel[0] * dt
        val ay = pos[1] + vel[1] * dt
        val az = pos[2] + vel[2] * dt
        val rx = px - ax
        val ry = py - ay
        val rz = pz - az
        if (rx * rx + ry * ry + rz * rz > JUMP * JUMP) {
            // Far from the prediction: either a one-frame tracking glitch or a real jump of ARCore's world
            // (relocalised). A glitch lasts a frame or two and returns; a real jump stays. Follow only after
            // CONFIRM frames in a row that stay near each other, so a glitch never moves the windows.
            val dx = px - away[0]; val dy = py - away[1]; val dz = pz - away[2]
            if (awayCount > 0 && dx * dx + dy * dy + dz * dz < CONSISTENT * CONSISTENT) awayCount++ else awayCount = 1
            away[0] = px; away[1] = py; away[2] = pz
            if (awayCount >= CONFIRM) {
                // Real jump: follow it now. Keep the measured speed when it looks like movement (a fast start),
                // drop it for a large relocation (a 40 cm jump is not head movement).
                val jx = px - prev[0]; val jy = py - prev[1]; val jz = pz - prev[2]
                val elapsed = if (prevTime != 0L) (timeNs - prevTime) * 1e-9f else 0f
                pos[0] = px; pos[1] = py; pos[2] = pz
                prev[0] = px; prev[1] = py; prev[2] = pz
                prevTime = timeNs
                awayCount = 0
                if (elapsed > 0.001f && elapsed <= 0.2f && jx * jx + jy * jy + jz * jz <= 0.25f * 0.25f) {
                    setVel(jx / elapsed, jy / elapsed, jz / elapsed)
                } else {
                    vel[0] = 0f; vel[1] = 0f; vel[2] = 0f
                }
            }
            stamp = timeNs
            return
        }
        awayCount = 0
        // Speed estimate from accepted frames (only feeds the prediction used by the gate above).
        val elapsed = if (prevTime != 0L) (timeNs - prevTime) * 1e-9f else 0f
        if (elapsed > 0.001f) {
            val kv = 1f - exp(-elapsed / SPEED)
            vel[0] += ((px - prev[0]) / elapsed - vel[0]) * kv
            vel[1] += ((py - prev[1]) / elapsed - vel[1]) * kv
            vel[2] += ((pz - prev[2]) / elapsed - vel[2]) * kv
            clampVel()
        }
        prev[0] = px; prev[1] = py; prev[2] = pz
        prevTime = timeNs
        // Position: predictor-corrector: keep moving with the eased speed, then take a share of the residual.
        // A small residual means the prediction was right (the head is still, or moving steadily): the share is
        // then taken with the long time constant SMOOTH_STILL, so ARCore's frame-to-frame position noise barely
        // moves the eye and the windows stay rock still against the camera picture. A larger residual means the
        // motion changed (start, stop, turn): the share is taken with the short SMOOTH, so the eye follows at
        // once, with no lag and no overshoot. Steady motion is carried by the prediction term, not the residual.
        val residual = sqrt(rx * rx + ry * ry + rz * rz)
        val moving = smoothstep(RESIDUAL_STILL, RESIDUAL_MOVE, residual)
        val k = 1f - exp(-dt / (SMOOTH + (SMOOTH_STILL - SMOOTH) * (1f - moving)))
        pos[0] = ax + rx * k; pos[1] = ay + ry * k; pos[2] = az + rz * k
        stamp = timeNs
    }

    /** Copy the smoothed eye position to [out] (x, y, z). */
    fun at(out: FloatArray) {
        out[0] = pos[0]; out[1] = pos[1]; out[2] = pos[2]
    }

    private fun start(px: Float, py: Float, pz: Float, timeNs: Long) {
        pos[0] = px; pos[1] = py; pos[2] = pz
        prev[0] = px; prev[1] = py; prev[2] = pz
        away[0] = px; away[1] = py; away[2] = pz
        prevTime = timeNs
        stamp = timeNs
        awayCount = 0
        vel[0] = 0f; vel[1] = 0f; vel[2] = 0f
    }

    /** Smooth 0..1 ramp between [a] and [b]. */
    private fun smoothstep(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun setVel(vx: Float, vy: Float, vz: Float) {
        vel[0] = vx; vel[1] = vy; vel[2] = vz
        clampVel()
    }

    private fun clampVel() {
        val s2 = vel[0] * vel[0] + vel[1] * vel[1] + vel[2] * vel[2]
        if (s2 > MAX_SPEED * MAX_SPEED) {
            val s = MAX_SPEED / sqrt(s2)
            vel[0] *= s; vel[1] *= s; vel[2] *= s
        }
    }

    companion object {
        /** Low-pass time constant (s) of the position while the motion changes (residual above RESIDUAL_MOVE). */
        private const val SMOOTH = 0.03f
        /** Low-pass time constant (s) while the head is still or moving steadily (residual below RESIDUAL_STILL). */
        private const val SMOOTH_STILL = 0.20f
        /** Residual (m) below which the frame is treated as noise or steady motion. */
        private const val RESIDUAL_STILL = 0.0015f
        /** Residual (m) above which the motion counts as changed and the short time constant SMOOTH is used. */
        private const val RESIDUAL_MOVE = 0.008f
        /** Low-pass time constant (s) of the speed estimate used by the glitch gate. */
        private const val SPEED = 0.10f
        /** Faster speeds (m/s) than this between two frames are never head movement. */
        private const val MAX_SPEED = 2.5f
        /** Frame spacing (s) larger than this is a gap, not movement. */
        private const val GAP = 0.25f
        /** Distance (m) a frame may differ from the prediction before it is treated as a glitch or a jump. */
        private const val JUMP = 0.035f
        /** Distance (m) between suspicious frames for them to count as the same jump. */
        private const val CONSISTENT = 0.08f
        /** Suspicious frames in a row before the position follows (about 100 ms at 30 fps). */
        private const val CONFIRM = 3
    }
}
