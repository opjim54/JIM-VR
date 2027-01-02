package com.jimvr.core.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun lengthSq() = x * x + y * y + z * z
    fun length() = sqrt(lengthSq())
    fun normalized(): Vec3 {
        val l = length()
        return if (l > 1e-6f) Vec3(x / l, y / l, z / l) else ZERO
    }
    fun distanceTo(o: Vec3) = (this - o).length()
    fun lerp(o: Vec3, t: Float): Vec3 {
        val c = t.coerceIn(0f, 1f)
        return Vec3(x + (o.x - x) * c, y + (o.y - y) * c, z + (o.z - z) * c)
    }

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val UP = Vec3(0f, 1f, 0f)
        val FORWARD = Vec3(0f, 0f, -1f)
    }
}

data class Quat(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f, val w: Float = 1f) {
    fun normalized(): Quat {
        val n = sqrt(x * x + y * y + z * z + w * w)
        return if (n > 1e-6f) Quat(x / n, y / n, z / n, w / n) else IDENTITY
    }

    fun conjugate() = Quat(-x, -y, -z, w)

    operator fun times(o: Quat): Quat = Quat(
        w * o.x + x * o.w + y * o.z - z * o.y,
        w * o.y - x * o.z + y * o.w + z * o.x,
        w * o.z + x * o.y - y * o.x + z * o.w,
        w * o.w - x * o.x - y * o.y - z * o.z
    )

    fun rotate(v: Vec3): Vec3 {
        val qv = Vec3(x, y, z)
        val t = qv.cross(v) * 2f
        return v + t * w + qv.cross(t)
    }

    fun angleTo(other: Quat): Float {
        val d = abs((x * other.x + y * other.y + z * other.z + w * other.w).coerceIn(-1f, 1f))
        return 2f * acos(d)
    }

    /** Returns column-major 3x3 rotation matrix (9 floats). */
    fun toMat3(): FloatArray {
        val n = normalized()
        val xx = n.x * n.x; val yy = n.y * n.y; val zz = n.z * n.z
        val xy = n.x * n.y; val xz = n.x * n.z; val yz = n.y * n.z
        val wx = n.w * n.x; val wy = n.w * n.y; val wz = n.w * n.z
        return floatArrayOf(
            1f - 2f * (yy + zz), 2f * (xy + wz), 2f * (xz - wy),
            2f * (xy - wz), 1f - 2f * (xx + zz), 2f * (yz + wx),
            2f * (xz + wy), 2f * (yz - wx), 1f - 2f * (xx + yy)
        )
    }

    /** Returns column-major 4x4 rotation matrix (16 floats). */
    fun toMat4(): FloatArray {
        val m = toMat3()
        return floatArrayOf(
            m[0], m[1], m[2], 0f,
            m[3], m[4], m[5], 0f,
            m[6], m[7], m[8], 0f,
            0f, 0f, 0f, 1f
        )
    }

    /** Returns Euler (yawDeg, pitchDeg, rollDeg) in YXZ XR convention. */
    fun toYawPitchRollDeg(): Triple<Float, Float, Float> {
        val n = normalized()
        val sinP = (2f * (n.w * n.x - n.y * n.z)).coerceIn(-1f, 1f)
        val pitch = kotlin.math.asin(sinP)
        val yaw = atan2(2f * (n.w * n.y + n.x * n.z), 1f - 2f * (n.x * n.x + n.y * n.y))
        val roll = atan2(2f * (n.w * n.z + n.x * n.y), 1f - 2f * (n.x * n.x + n.z * n.z))
        val radToDeg = (180.0 / PI).toFloat()
        return Triple(yaw * radToDeg, pitch * radToDeg, roll * radToDeg)
    }

    companion object {
        val IDENTITY = Quat(0f, 0f, 0f, 1f)

        fun fromAxisAngle(axis: Vec3, radians: Float): Quat {
            val a = axis.normalized()
            val half = radians * 0.5f
            val s = sin(half)
            return Quat(a.x * s, a.y * s, a.z * s, cos(half)).normalized()
        }

        fun fromYawPitchRollDeg(yawDeg: Float, pitchDeg: Float, rollDeg: Float): Quat {
            val d2r = (PI / 180.0).toFloat()
            val qy = fromAxisAngle(Vec3(0f, 1f, 0f), yawDeg * d2r)
            val qp = fromAxisAngle(Vec3(1f, 0f, 0f), pitchDeg * d2r)
            val qr = fromAxisAngle(Vec3(0f, 0f, 1f), rollDeg * d2r)
            return (qy * qp * qr).normalized()
        }

        fun slerp(a: Quat, b: Quat, t: Float): Quat {
            val c = t.coerceIn(0f, 1f)
            var dot = a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w
            var bx = b.x; var by = b.y; var bz = b.z; var bw = b.w
            if (dot < 0f) {
                dot = -dot; bx = -bx; by = -by; bz = -bz; bw = -bw
            }
            if (dot > 0.9995f) {
                return Quat(
                    a.x + (bx - a.x) * c,
                    a.y + (by - a.y) * c,
                    a.z + (bz - a.z) * c,
                    a.w + (bw - a.w) * c
                ).normalized()
            }
            val theta0 = acos(dot.coerceIn(-1f, 1f))
            val theta = theta0 * c
            val sinTheta0 = sin(theta0)
            val s0 = cos(theta) - dot * sin(theta) / sinTheta0
            val s1 = sin(theta) / sinTheta0
            return Quat(s0 * a.x + s1 * bx, s0 * a.y + s1 * by, s0 * a.z + s1 * bz, s0 * a.w + s1 * bw).normalized()
        }
    }
}

data class Pose(
    val position: Vec3 = Vec3.ZERO,
    val orientation: Quat = Quat.IDENTITY
)

/**
 * Rotational Timewarp computes the small 3x3 rotation delta between the pose used when rendering
 * an eye frame and the latest predicted head pose right before screen scanout.
 */
object RotationalTimewarp {
    const val DEFAULT_MAX_RADIANS = 0.35f

    fun computeWarpMat3(
        renderedOrientation: Quat,
        presentOrientation: Quat,
        maxRadians: Float = DEFAULT_MAX_RADIANS
    ): FloatArray {
        val delta = (renderedOrientation.conjugate() * presentOrientation).normalized()
        val angle = delta.angleTo(Quat.IDENTITY)
        if (angle > maxRadians || angle < 1e-5f) {
            return Quat.IDENTITY.toMat3()
        }
        return delta.toMat3()
    }
}
