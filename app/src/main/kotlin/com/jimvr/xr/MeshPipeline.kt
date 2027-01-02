package com.jimvr.xr

import android.opengl.GLES30.*
import android.opengl.Matrix
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Step 10 — Deterministic 64-bit SplitMix64 PRNG so the exact same world (terrain, trees, lamps,
 * fence posts, lanterns, coaster track) is rebuilt reproducibly from a single seed with zero saved map files.
 */
class SeededRng(seed: Long) {
    private var state = seed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL // 0x9E3779B97F4A7C15
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L // 0xBF58476D1CE4E5B9
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L // 0x94D049BB133111EB
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float = ((nextLong() ushr 40) and 0xFFFFFFL).toFloat() / 16777216f
    fun nextRange(lo: Float, hi: Float): Float = lo + (hi - lo) * nextFloat()
    fun nextInt(bound: Int): Int = ((nextLong() ushr 1) % bound.toLong()).toInt()
}

/**
 * Step 7 — Material Variant: lets differently colored / surfaced copies share one indexed GPU mesh.
 */
data class MaterialVariant(
    val r: Float,
    val g: Float,
    val b: Float,
    val a: Float = 1f,
    val metallic: Float = 0.25f,
    val roughness: Float = 0.45f,
    val emissive: Float = 0f,
    val sss: Float = 0f,
)

/**
 * Step 5 — Bounding-Sphere 6-Plane Gribb-Hartmann Frustum Culler.
 * Skips drawing individual 3D objects AND whole instanced spatial sectors outside the camera frustum.
 */
class FrustumCuller {
    // 6 planes x 4 floats (nx, ny, nz, d)
    val planes = FloatArray(24)

    fun extract(vp: FloatArray) {
        // Left: row3 + row0
        setPlane(0, vp[3] + vp[0], vp[7] + vp[4], vp[11] + vp[8], vp[15] + vp[12])
        // Right: row3 - row0
        setPlane(1, vp[3] - vp[0], vp[7] - vp[4], vp[11] - vp[8], vp[15] - vp[12])
        // Bottom: row3 + row1
        setPlane(2, vp[3] + vp[1], vp[7] + vp[5], vp[11] + vp[9], vp[15] + vp[13])
        // Top: row3 - row1
        setPlane(3, vp[3] - vp[1], vp[7] - vp[5], vp[11] - vp[9], vp[15] - vp[13])
        // Near: row3 + row2
        setPlane(4, vp[3] + vp[2], vp[7] + vp[6], vp[11] + vp[10], vp[15] + vp[14])
        // Far: row3 - row2
        setPlane(5, vp[3] - vp[2], vp[7] - vp[6], vp[11] - vp[10], vp[15] - vp[14])
    }

    private fun setPlane(idx: Int, a: Float, b: Float, c: Float, d: Float) {
        val len = sqrt(a * a + b * b + c * c).coerceAtLeast(1e-6f)
        val o = idx * 4
        planes[o] = a / len
        planes[o + 1] = b / len
        planes[o + 2] = c / len
        planes[o + 3] = d / len
    }

    fun isSphereVisible(cx: Float, cy: Float, cz: Float, radius: Float): Boolean {
        for (i in 0 until 6) {
            val o = i * 4
            val dist = planes[o] * cx + planes[o + 1] * cy + planes[o + 2] * cz + planes[o + 3]
            if (dist < -radius) return false
        }
        return true
    }
}

/**
 * Step 6 & 8 & 9 — Indexed, Hard-Edge-Safe Deduplicated, 16-bit/8-bit Quantized Mesh + Delta/ZigZag Codec.
 * Pure Kotlin (unit-testable on JVM without EGL!) before uploading to OpenGL ES 3.0.
 */
class IndexedQuantizedMesh(
    val name: String,
    val rawVertexCount: Int,
    val indexedVertexCount: Int,
    val indexCount: Int,
    val originX: Float,
    val originY: Float,
    val originZ: Float,
    val scaleX: Float,
    val scaleY: Float,
    val scaleZ: Float,
    val boundRadius: Float,
    /** Interleaved 16 bytes/vertex: 3x int16 pos, 4x int8 norm+pad, 4x uint8 rgba, 2x uint8 uv. */
    val packedVertices: ByteArray,
    val indices: ShortArray,
) {
    val rawUnquantizedBytes: Int get() = rawVertexCount * 44
    val quantizedBytes: Int get() = packedVertices.size + indices.size * 2
}

/**
 * Step 9 — Meshopt-inspired compact delta + zigzag + varint binary mesh compressor & fast decoder.
 */
object CompactMeshCodec {
    fun encode(mesh: IndexedQuantizedMesh): ByteArray {
        val out = ByteArrayOutputStream(mesh.quantizedBytes / 2)
        fun writeVarUInt(vIn: Int) {
            var v = vIn
            while ((v and 0x7F.inv()) != 0) {
                out.write((v and 0x7F) or 0x80)
                v = v ushr 7
            }
            out.write(v and 0x7F)
        }
        fun writeZigZag(d: Int) = writeVarUInt((d shl 1) xor (d shr 31))

        writeVarUInt(mesh.indexedVertexCount)
        writeVarUInt(mesh.indexCount)

        // Delta-encode 16-bit quantized positions + raw 8-bit normals/colors/uvs
        val bb = ByteBuffer.wrap(mesh.packedVertices).order(ByteOrder.LITTLE_ENDIAN)
        var px = 0; var py = 0; var pz = 0
        val attrTail = ByteArray(mesh.indexedVertexCount * 10)
        for (i in 0 until mesh.indexedVertexCount) {
            val x = bb.short.toInt()
            val y = bb.short.toInt()
            val z = bb.short.toInt()
            writeZigZag(x - px); writeZigZag(y - py); writeZigZag(z - pz)
            px = x; py = y; pz = z
            bb.get(attrTail, i * 10, 10)
        }
        // Delta-encode 16-bit indices (high-water / previous index prediction)
        var prevIdx = 0
        for (idx in mesh.indices) {
            val cur = idx.toInt() and 0xFFFF
            writeZigZag(cur - prevIdx)
            prevIdx = cur
        }
        out.write(attrTail)
        return out.toByteArray()
    }

    fun decode(
        compressed: ByteArray,
        name: String,
        rawVertexCount: Int,
        originX: Float, originY: Float, originZ: Float,
        scaleX: Float, scaleY: Float, scaleZ: Float,
        boundRadius: Float,
    ): IndexedQuantizedMesh {
        var pos = 0
        fun readVarUInt(): Int {
            var res = 0; var shift = 0
            while (true) {
                val b = compressed[pos++].toInt() and 0xFF
                res = res or ((b and 0x7F) shl shift)
                if ((b and 0x80) == 0) return res
                shift += 7
            }
        }
        fun readZigZag(): Int {
            val u = readVarUInt()
            return (u ushr 1) xor -(u and 1)
        }

        val vCount = readVarUInt()
        val iCount = readVarUInt()
        val xs = ShortArray(vCount)
        val ys = ShortArray(vCount)
        val zs = ShortArray(vCount)
        var px = 0; var py = 0; var pz = 0
        for (i in 0 until vCount) {
            px += readZigZag(); py += readZigZag(); pz += readZigZag()
            xs[i] = px.toShort(); ys[i] = py.toShort(); zs[i] = pz.toShort()
        }
        val indices = ShortArray(iCount)
        var prevIdx = 0
        for (i in 0 until iCount) {
            prevIdx += readZigZag()
            indices[i] = prevIdx.toShort()
        }
        val packed = ByteArray(vCount * 16)
        val bb = ByteBuffer.wrap(packed).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until vCount) {
            bb.putShort(xs[i])
            bb.putShort(ys[i])
            bb.putShort(zs[i])
            bb.put(compressed, pos + i * 10, 10)
        }
        return IndexedQuantizedMesh(
            name = name,
            rawVertexCount = rawVertexCount,
            indexedVertexCount = vCount,
            indexCount = iCount,
            originX = originX, originY = originY, originZ = originZ,
            scaleX = scaleX, scaleY = scaleY, scaleZ = scaleZ,
            boundRadius = boundRadius,
            packedVertices = packed,
            indices = indices,
        )
    }
}

/**
 * Step 6 & 8 Builder: deduplicates identical corners ONLY when position, normal, color & UV all match
 * (preserving sharp hard edges!), then quantizes to 16-bit signed short positions & 8-bit normals/colors.
 */
class MeshBuilder(private val name: String) {
    private class RawV(
        val x: Float, val y: Float, val z: Float,
        val nx: Float, val ny: Float, val nz: Float,
        val r: Float, val g: Float, val b: Float, val a: Float,
        val u: Float, val v: Float,
    )

    private val rawVerts = ArrayList<RawV>(128)

    fun tri(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f,
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
        nx /= len; ny /= len; nz /= len
        rawVerts.add(RawV(x0, y0, z0, nx, ny, nz, r, g, b, a, 0f, 0f))
        rawVerts.add(RawV(x1, y1, z1, nx, ny, nz, r, g, b, a, 1f, 0f))
        rawVerts.add(RawV(x2, y2, z2, nx, ny, nz, r, g, b, a, 0.5f, 1f))
    }

    fun smoothTri(
        x0: Float, y0: Float, z0: Float, nx0: Float, ny0: Float, nz0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, nx1: Float, ny1: Float, nz1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, nx2: Float, ny2: Float, nz2: Float, u2: Float, v2: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f,
    ) {
        rawVerts.add(RawV(x0, y0, z0, nx0, ny0, nz0, r, g, b, a, u0, v0))
        rawVerts.add(RawV(x1, y1, z1, nx1, ny1, nz1, r, g, b, a, u1, v1))
        rawVerts.add(RawV(x2, y2, z2, nx2, ny2, nz2, r, g, b, a, u2, v2))
    }

    fun quad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f,
    ) {
        rawVerts.add(RawV(x0, y0, z0, nx, ny, nz, r, g, b, a, 0f, 0f))
        rawVerts.add(RawV(x1, y1, z1, nx, ny, nz, r, g, b, a, 1f, 0f))
        rawVerts.add(RawV(x2, y2, z2, nx, ny, nz, r, g, b, a, 1f, 1f))
        rawVerts.add(RawV(x0, y0, z0, nx, ny, nz, r, g, b, a, 0f, 0f))
        rawVerts.add(RawV(x2, y2, z2, nx, ny, nz, r, g, b, a, 1f, 1f))
        rawVerts.add(RawV(x3, y3, z3, nx, ny, nz, r, g, b, a, 0f, 1f))
    }

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, r: Float = 1f, g: Float = 1f, b: Float = 1f) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, r, g, b)
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, r, g, b)
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, r, g, b)
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, r, g, b)
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, r, g, b)
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, r, g, b)
    }

    /** Lathe a smooth 3D profile around Y axis (ideal for Bowling Pins, Lanterns, Tree Canopies, Lamps). */
    fun addLathe(
        profileY: FloatArray,
        profileR: FloatArray,
        segments: Int,
        colorsR: FloatArray? = null,
        colorsG: FloatArray? = null,
        colorsB: FloatArray? = null,
    ) {
        val segs = segments.coerceAtLeast(3)
        val rings = profileY.size
        for (i in 0 until rings - 1) {
            val y0 = profileY[i]; val r0 = profileR[i]
            val y1 = profileY[i + 1]; val r1 = profileR[i + 1]
            val cr = colorsR?.get(i) ?: 1f
            val cg = colorsG?.get(i) ?: 1f
            val cb = colorsB?.get(i) ?: 1f
            val dy = y1 - y0
            val dr = r1 - r0
            val sl = sqrt(dy * dy + dr * dr).coerceAtLeast(1e-5f)
            val ny = -dr / sl
            val nr = dy / sl
            for (s in 0 until segs) {
                val a0 = (s.toFloat() / segs) * 2f * PI.toFloat()
                val a1 = ((s + 1).toFloat() / segs) * 2f * PI.toFloat()
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val u0 = s.toFloat() / segs; val u1 = (s + 1f) / segs
                val v0 = i.toFloat() / (rings - 1); val v1 = (i + 1f) / (rings - 1)
                val x00 = c0 * r0; val z00 = s0 * r0
                val x10 = c1 * r0; val z10 = s1 * r0
                val x11 = c1 * r1; val z11 = s1 * r1
                val x01 = c0 * r1; val z01 = s0 * r1
                val nx0 = c0 * nr; val nz0 = s0 * nr
                val nx1 = c1 * nr; val nz1 = s1 * nr
                if (r0 > 1e-4f) {
                    smoothTri(x00, y0, z00, nx0, ny, nz0, u0, v0, x10, y0, z10, nx1, ny, nz1, u1, v0, x11, y1, z11, nx1, ny, nz1, u1, v1, cr, cg, cb)
                }
                if (r1 > 1e-4f) {
                    smoothTri(x00, y0, z00, nx0, ny, nz0, u0, v0, x11, y1, z11, nx1, ny, nz1, u1, v1, x01, y1, z01, nx0, ny, nz0, u0, v1, cr, cg, cb)
                }
            }
        }
    }

    fun buildIndexedQuantized(): IndexedQuantizedMesh {
        val rawCount = rawVerts.size
        // Exact corner deduplication key: position + normal + color + UV all must match (hard edges preserved!)
        val unique = ArrayList<RawV>(rawCount)
        val map = HashMap<String, Int>(rawCount * 2)
        val indices = ShortArray(rawCount)

        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE

        for (i in 0 until rawCount) {
            val v = rawVerts[i]
            if (v.x < minX) minX = v.x; if (v.x > maxX) maxX = v.x
            if (v.y < minY) minY = v.y; if (v.y > maxY) maxY = v.y
            if (v.z < minZ) minZ = v.z; if (v.z > maxZ) maxZ = v.z
            val key = "${(v.x * 10000f).roundToInt()},${(v.y * 10000f).roundToInt()},${(v.z * 10000f).roundToInt()}|" +
                "${(v.nx * 1000f).roundToInt()},${(v.ny * 1000f).roundToInt()},${(v.nz * 1000f).roundToInt()}|" +
                "${(v.r * 255f).roundToInt()},${(v.g * 255f).roundToInt()},${(v.b * 255f).roundToInt()}|" +
                "${(v.u * 255f).roundToInt()},${(v.v * 255f).roundToInt()}"
            val existing = map[key]
            if (existing != null) {
                indices[i] = existing.toShort()
            } else {
                val id = unique.size
                map[key] = id
                unique.add(v)
                indices[i] = id.toShort()
            }
        }

        val ox = (minX + maxX) * 0.5f
        val oy = (minY + maxY) * 0.5f
        val oz = (minZ + maxZ) * 0.5f
        val sx = max((maxX - minX) * 0.5f, 1e-4f)
        val sy = max((maxY - minY) * 0.5f, 1e-4f)
        val sz = max((maxZ - minZ) * 0.5f, 1e-4f)
        val radius = sqrt(sx * sx + sy * sy + sz * sz)

        val packed = ByteArray(unique.size * 16)
        val bb = ByteBuffer.wrap(packed).order(ByteOrder.LITTLE_ENDIAN)
        for (v in unique) {
            // 16-bit signed short quantized positions (-32767..32767)
            val qx = (((v.x - ox) / sx).coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
            val qy = (((v.y - oy) / sy).coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
            val qz = (((v.z - oz) / sz).coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
            bb.putShort(qx); bb.putShort(qy); bb.putShort(qz)
            // 8-bit signed byte quantized normals (-127..127)
            bb.put((v.nx.coerceIn(-1f, 1f) * 127f).roundToInt().toByte())
            bb.put((v.ny.coerceIn(-1f, 1f) * 127f).roundToInt().toByte())
            bb.put((v.nz.coerceIn(-1f, 1f) * 127f).roundToInt().toByte())
            bb.put(0)
            // 8-bit unsigned color RGBA (0..255)
            bb.put((v.r.coerceIn(0f, 1f) * 255f).roundToInt().toByte())
            bb.put((v.g.coerceIn(0f, 1f) * 255f).roundToInt().toByte())
            bb.put((v.b.coerceIn(0f, 1f) * 255f).roundToInt().toByte())
            bb.put((v.a.coerceIn(0f, 1f) * 255f).roundToInt().toByte())
            // 8-bit unsigned UV (0..255)
            bb.put((v.u.coerceIn(0f, 1f) * 255f).roundToInt().toByte())
            bb.put((v.v.coerceIn(0f, 1f) * 255f).roundToInt().toByte())
        }

        return IndexedQuantizedMesh(
            name = name,
            rawVertexCount = rawCount,
            indexedVertexCount = unique.size,
            indexCount = indices.size,
            originX = ox, originY = oy, originZ = oz,
            scaleX = sx, scaleY = sy, scaleZ = sz,
            boundRadius = radius,
            packedVertices = packed,
            indices = indices,
        )
    }
}

/**
 * Pure-Kotlin 3-LOD Procedural Asset Library (verified in unit tests + uploaded to GLES 3.0 VAO/VBO/IBO).
 * Supports Step 3 (3-Tier LOD), Step 6 (Indexing), Step 8 (Quantization), Step 9 (Codec compression).
 */
object ProceduralMeshCatalog {
    fun buildCube(): IndexedQuantizedMesh = MeshBuilder("cube").apply {
        addBox(0f, 0f, 0f, 1f, 1f, 1f)
    }.buildIndexedQuantized()

    fun buildWedge(): IndexedQuantizedMesh = MeshBuilder("wedge").apply {
        tri(-0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0f, 0.5f, 0f)
        tri(0.5f, -0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0f, 0.5f, 0f)
        tri(0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0f, 0.5f, 0f)
        tri(-0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, 0f, 0.5f, 0f)
        quad(-0.5f, -0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f, 0f, -1f, 0f)
    }.buildIndexedQuantized()

    fun buildOctahedron(): IndexedQuantizedMesh = MeshBuilder("octa").apply {
        tri(0f, 0.5f, 0f, -0.5f, 0f, 0.5f, 0.5f, 0f, 0.5f)
        tri(0f, 0.5f, 0f, 0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f)
        tri(0f, 0.5f, 0f, 0.5f, 0f, -0.5f, -0.5f, 0f, -0.5f)
        tri(0f, 0.5f, 0f, -0.5f, 0f, -0.5f, -0.5f, 0f, 0.5f)
        tri(0f, -0.5f, 0f, 0.5f, 0f, 0.5f, -0.5f, 0f, 0.5f)
        tri(0f, -0.5f, 0f, 0.5f, 0f, -0.5f, 0.5f, 0f, 0.5f)
        tri(0f, -0.5f, 0f, -0.5f, 0f, -0.5f, 0.5f, 0f, -0.5f)
        tri(0f, -0.5f, 0f, -0.5f, 0f, 0.5f, -0.5f, 0f, -0.5f)
    }.buildIndexedQuantized()

    /** 3-LOD Lathed 3D Bowling Pin (white body + twin red neck stripes!). */
    fun buildBowlingPinLod(lod: Int): IndexedQuantizedMesh = MeshBuilder("bowling_pin_lod$lod").apply {
        val segs = when (lod) { 0 -> 16; 1 -> 8; else -> 5 }
        val y = floatArrayOf(0.00f, 0.04f, 0.14f, 0.22f, 0.28f, 0.31f, 0.34f, 0.38f, 0.41f)
        val r = floatArrayOf(0.001f, 0.042f, 0.068f, 0.056f, 0.030f, 0.031f, 0.041f, 0.038f, 0.001f)
        val cr = floatArrayOf(0.96f, 0.96f, 0.98f, 0.96f, 0.95f, 0.96f, 0.96f, 0.96f, 0.96f)
        val cg = floatArrayOf(0.95f, 0.95f, 0.97f, 0.95f, 0.16f, 0.16f, 0.95f, 0.95f, 0.95f)
        val cb = floatArrayOf(0.92f, 0.92f, 0.94f, 0.92f, 0.16f, 0.16f, 0.92f, 0.92f, 0.92f)
        addLathe(y, r, segs, cr, cg, cb)
    }.buildIndexedQuantized()

    /** 3-LOD Smooth 3D Sphere / Bowling Ball. */
    fun buildSphereLod(lod: Int): IndexedQuantizedMesh = MeshBuilder("sphere_lod$lod").apply {
        val segs = when (lod) { 0 -> 18; 1 -> 10; else -> 6 }
        val rings = when (lod) { 0 -> 11; 1 -> 6; else -> 4 }
        val y = FloatArray(rings)
        val r = FloatArray(rings)
        for (i in 0 until rings) {
            val phi = -PI.toFloat() * 0.5f + PI.toFloat() * (i.toFloat() / (rings - 1))
            y[i] = sin(phi) * 0.5f
            r[i] = max(0.001f, cos(phi) * 0.5f)
        }
        addLathe(y, r, segs)
    }.buildIndexedQuantized()

    /** 3-LOD Tapered Glowing 3D Fanush Sky Lantern. */
    fun buildLanternLod(lod: Int): IndexedQuantizedMesh = MeshBuilder("lantern_lod$lod").apply {
        val segs = when (lod) { 0 -> 14; 1 -> 7; else -> 4 }
        val y = floatArrayOf(-0.50f, -0.45f, -0.15f, 0.25f, 0.48f, 0.54f)
        val r = floatArrayOf(0.001f, 0.24f, 0.36f, 0.42f, 0.30f, 0.001f)
        val cr = floatArrayOf(1.00f, 1.00f, 1.00f, 0.98f, 0.92f, 0.85f)
        val cg = floatArrayOf(0.95f, 0.88f, 0.62f, 0.42f, 0.28f, 0.20f)
        val cb = floatArrayOf(0.55f, 0.40f, 0.16f, 0.10f, 0.08f, 0.06f)
        addLathe(y, r, segs, cr, cg, cb)
    }.buildIndexedQuantized()

    /** 3-LOD Alpine Pine Tree (shared for Roller Coaster & Horror Forest instanced sectors). */
    fun buildTreeLod(lod: Int): IndexedQuantizedMesh = MeshBuilder("tree_lod$lod").apply {
        val segs = when (lod) { 0 -> 12; 1 -> 6; else -> 4 }
        if (lod == 0) {
            val y = floatArrayOf(0.0f, 0.35f, 0.35f, 0.82f, 0.72f, 1.25f, 1.12f, 1.75f)
            val r = floatArrayOf(0.11f, 0.09f, 0.55f, 0.18f, 0.46f, 0.14f, 0.34f, 0.001f)
            val cr = floatArrayOf(0.32f, 0.32f, 0.12f, 0.14f, 0.11f, 0.15f, 0.10f, 0.16f)
            val cg = floatArrayOf(0.22f, 0.22f, 0.38f, 0.44f, 0.36f, 0.46f, 0.40f, 0.48f)
            val cb = floatArrayOf(0.14f, 0.14f, 0.16f, 0.18f, 0.16f, 0.19f, 0.17f, 0.20f)
            addLathe(y, r, segs, cr, cg, cb)
        } else if (lod == 1) {
            val y = floatArrayOf(0.0f, 0.35f, 0.35f, 1.10f, 0.98f, 1.75f)
            val r = floatArrayOf(0.11f, 0.09f, 0.54f, 0.18f, 0.38f, 0.001f)
            val cr = floatArrayOf(0.32f, 0.32f, 0.12f, 0.14f, 0.11f, 0.15f)
            val cg = floatArrayOf(0.22f, 0.22f, 0.38f, 0.44f, 0.40f, 0.46f)
            val cb = floatArrayOf(0.14f, 0.14f, 0.16f, 0.18f, 0.17f, 0.19f)
            addLathe(y, r, segs, cr, cg, cb)
        } else {
            val y = floatArrayOf(0.0f, 0.35f, 0.35f, 1.75f)
            val r = floatArrayOf(0.10f, 0.10f, 0.52f, 0.001f)
            val cr = floatArrayOf(0.32f, 0.32f, 0.12f, 0.14f)
            val cg = floatArrayOf(0.22f, 0.22f, 0.40f, 0.44f)
            val cb = floatArrayOf(0.14f, 0.14f, 0.17f, 0.19f)
            addLathe(y, r, segs, cr, cg, cb)
        }
    }.buildIndexedQuantized()

    /** 3-LOD Lamp Post / Neon Corridor Pillar. */
    fun buildPillarLod(lod: Int): IndexedQuantizedMesh = MeshBuilder("pillar_lod$lod").apply {
        val segs = when (lod) { 0 -> 10; 1 -> 6; else -> 4 }
        val y = floatArrayOf(0.0f, 0.12f, 0.15f, 0.92f, 0.94f, 1.0f)
        val r = floatArrayOf(0.24f, 0.22f, 0.11f, 0.10f, 0.18f, 0.16f)
        addLathe(y, r, segs)
    }.buildIndexedQuantized()
}

/**
 * Uploaded GPU Indexed Quantized Mesh (16-bit GL_SHORT pos + 8-bit GL_BYTE norm + 8-bit RGBA + 8-bit UV).
 * Supports both single-object draws AND GPU Instanced draws (`glDrawElementsInstanced`)!
 */
class GpuMesh(val cpu: IndexedQuantizedMesh) {
    val vbo: Int
    val ibo: Int
    val compressedBytes: Int
    val decodeMicros: Long

    init {
        // Round-trip through Step 9 CompactMeshCodec on load so compression/decompression is genuinely exercised & measured!
        val compressed = CompactMeshCodec.encode(cpu)
        compressedBytes = compressed.size
        val t0 = System.nanoTime()
        val decoded = CompactMeshCodec.decode(
            compressed, cpu.name, cpu.rawVertexCount,
            cpu.originX, cpu.originY, cpu.originZ,
            cpu.scaleX, cpu.scaleY, cpu.scaleZ, cpu.boundRadius,
        )
        decodeMicros = ((System.nanoTime() - t0) / 1000L).coerceAtLeast(1L)

        val ids = IntArray(2)
        glGenBuffers(2, ids, 0)
        vbo = ids[0]
        ibo = ids[1]

        val vBuf = ByteBuffer.allocateDirect(decoded.packedVertices.size).order(ByteOrder.nativeOrder())
        vBuf.put(decoded.packedVertices).position(0)
        glBindBuffer(GL_ARRAY_BUFFER, vbo)
        glBufferData(GL_ARRAY_BUFFER, decoded.packedVertices.size, vBuf, GL_STATIC_DRAW)

        val iBuf: ShortBuffer = ByteBuffer.allocateDirect(decoded.indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        iBuf.put(decoded.indices).position(0)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo)
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, decoded.indices.size * 2, iBuf, GL_STATIC_DRAW)

        glBindBuffer(GL_ARRAY_BUFFER, 0)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun bindVertexAttribs(prog: Program) {
        glBindBuffer(GL_ARRAY_BUFFER, vbo)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo)
        // loc 0: aPos (3x GL_SHORT normalized -1..1)
        glEnableVertexAttribArray(0)
        glVertexAttribPointer(0, 3, GL_SHORT, true, 16, 0)
        glVertexAttribDivisor(0, 0)
        // loc 1: aNorm (3x GL_BYTE normalized -1..1)
        glEnableVertexAttribArray(1)
        glVertexAttribPointer(1, 3, GL_BYTE, true, 16, 6)
        glVertexAttribDivisor(1, 0)
        // loc 2: aCol (4x GL_UNSIGNED_BYTE normalized 0..1)
        glEnableVertexAttribArray(2)
        glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, 16, 10)
        glVertexAttribDivisor(2, 0)
        // loc 3: aUv (2x GL_UNSIGNED_BYTE normalized 0..1)
        glEnableVertexAttribArray(3)
        glVertexAttribPointer(3, 2, GL_UNSIGNED_BYTE, true, 16, 14)
        glVertexAttribDivisor(3, 0)

        glUniform3f(prog["uQuantOrigin"], cpu.originX, cpu.originY, cpu.originZ)
        glUniform3f(prog["uQuantScale"], cpu.scaleX, cpu.scaleY, cpu.scaleZ)
    }

    fun release() {
        glDeleteBuffers(2, intArrayOf(vbo, ibo), 0)
    }
}

/** 3-Tier LOD Mesh Bundle (Step 3). */
class LodMeshSet(val lod0: GpuMesh, val lod1: GpuMesh, val lod2: GpuMesh) {
    fun pick(distance: Float, enableLod: Boolean): Pair<GpuMesh, Int> {
        if (!enableLod) return lod0 to 0
        return when {
            distance < 7.5f -> lod0 to 0
            distance < 18.0f -> lod1 to 1
            else -> lod2 to 2
        }
    }

    fun release() {
        lod0.release(); lod1.release(); lod2.release()
    }
}

/**
 * Step 1 — GPU Instanced Batch Streamer (`glDrawElementsInstanced`) grouped by spatial sector!
 * Per-instance layout (24 floats = 96 bytes):
 *   loc 4..7: mat4 iModel (16 floats)
 *   loc 8:    vec4 iColor (4 floats)
 *   loc 9:    vec4 iMatParams (metallic, roughness, emissive, sss)
 */
class InstanceBatcher(private val maxInstances: Int = 256) {
    private val data = FloatArray(maxInstances * FLOATS_PER_INST)
    private val buf: FloatBuffer = ByteBuffer.allocateDirect(maxInstances * FLOATS_PER_INST * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val vbo: Int
    var count = 0
        private set

    init {
        val ids = IntArray(1)
        glGenBuffers(1, ids, 0)
        vbo = ids[0]
        glBindBuffer(GL_ARRAY_BUFFER, vbo)
        glBufferData(GL_ARRAY_BUFFER, maxInstances * FLOATS_PER_INST * 4, null, GL_STREAM_DRAW)
        glBindBuffer(GL_ARRAY_BUFFER, 0)
    }

    fun clear() { count = 0 }

    fun push(model: FloatArray, mat: MaterialVariant) {
        if (count >= maxInstances) return
        val o = count * FLOATS_PER_INST
        System.arraycopy(model, 0, data, o, 16)
        data[o + 16] = mat.r; data[o + 17] = mat.g; data[o + 18] = mat.b; data[o + 19] = mat.a
        data[o + 20] = mat.metallic; data[o + 21] = mat.roughness; data[o + 22] = mat.emissive; data[o + 23] = mat.sss
        count++
    }

    fun flush(mesh: GpuMesh, prog: Program) {
        if (count == 0) return
        mesh.bindVertexAttribs(prog)
        buf.clear()
        buf.put(data, 0, count * FLOATS_PER_INST)
        buf.flip()
        glBindBuffer(GL_ARRAY_BUFFER, vbo)
        glBufferSubData(GL_ARRAY_BUFFER, 0, count * FLOATS_PER_INST * 4, buf)

        val stride = FLOATS_PER_INST * 4
        for (col in 0 until 4) {
            val loc = 4 + col
            glEnableVertexAttribArray(loc)
            glVertexAttribPointer(loc, 4, GL_FLOAT, false, stride, col * 16)
            glVertexAttribDivisor(loc, 1)
        }
        glEnableVertexAttribArray(8)
        glVertexAttribPointer(8, 4, GL_FLOAT, false, stride, 64)
        glVertexAttribDivisor(8, 1)
        glEnableVertexAttribArray(9)
        glVertexAttribPointer(9, 4, GL_FLOAT, false, stride, 80)
        glVertexAttribDivisor(9, 1)

        glDrawElementsInstanced(GL_TRIANGLES, mesh.cpu.indexCount, GL_UNSIGNED_SHORT, 0, count)

        for (loc in 4..9) {
            glVertexAttribDivisor(loc, 0)
            glDisableVertexAttribArray(loc)
        }
        glBindBuffer(GL_ARRAY_BUFFER, 0)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, 0)
        count = 0
    }

    fun release() {
        glDeleteBuffers(1, intArrayOf(vbo), 0)
    }

    companion object {
        const val FLOATS_PER_INST = 24
    }
}

/**
 * Live Performance, Memory & 10-Step Optimization Telemetry reported on-screen inside VR!
 */
class PerfStats {
    @Volatile var fps: Int = 60
    @Volatile var frameMs: Float = 16.6f
    @Volatile var apkDownloadMb: Float = 35.7f
    @Volatile var drawCalls: Int = 0
    @Volatile var instancedCalls: Int = 0
    @Volatile var totalInstances: Int = 0
    @Volatile var culledCount: Int = 0
    @Volatile var shadowCacheHits: Int = 0
    @Volatile var shadowCacheRebakes: Int = 0
    @Volatile var lod0Draws: Int = 0
    @Volatile var lod1Draws: Int = 0
    @Volatile var lod2Draws: Int = 0

    // Mesh pipeline before/after metrics (Steps 6, 8, 9)
    var totalRawVertices: Int = 0
    var totalIndexedVertices: Int = 0
    var totalRawMeshBytes: Int = 0
    var totalQuantizedBytes: Int = 0
    var totalCompressedBytes: Int = 0
    var totalMeshDecodeUs: Long = 0L

    // Interactive Optimization Toggles (all 10 ON by default!)
    var optInstancing: Boolean = true
    var optShadowCache: Boolean = true
    var optLod: Boolean = true
    var optHalfResFogBloom: Boolean = true
    var optFrustumCull: Boolean = true
    var showPerfHud: Boolean = true

    fun beginFrame() {
        drawCalls = 0
        instancedCalls = 0
        totalInstances = 0
        culledCount = 0
        lod0Draws = 0
        lod1Draws = 0
        lod2Draws = 0
    }
}
