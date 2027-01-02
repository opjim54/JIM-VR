package com.jimvr.xr

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A flat convex surface (wall, floor, ceiling or a raised surface such as a table top) as 3D polygon corners in a
 * gravity-aligned world (y up, metres). [kind] says which of those it is (see the KIND_ constants); it is worked out
 * from the geometry only (vertical, height above the floor) - Loomis has no object recognition.
 * [e1], [e2] span the plane and [uv] holds the corners as 2D coordinates in that plane, relative to [centroid].
 */
class RoomPlane(val corners: FloatArray, val vertical: Boolean, val kind: Int = if (vertical) KIND_WALL else KIND_SURFACE) {
    val count = corners.size / 3
    val centroid = FloatArray(3)
    val normal = FloatArray(3)
    val e1 = FloatArray(3)
    val e2 = FloatArray(3)
    val uv = FloatArray(count * 2)
    val area: Float

    init {
        for (i in 0 until count) for (k in 0..2) centroid[k] += corners[i * 3 + k]
        for (k in 0..2) centroid[k] /= count
        // Newell's method relative to the centroid: stable even when the room is far from the world origin.
        var nx = 0f
        var ny = 0f
        var nz = 0f
        for (i in 0 until count) {
            val j = (i + 1) % count
            val ax = corners[i * 3] - centroid[0]
            val ay = corners[i * 3 + 1] - centroid[1]
            val az = corners[i * 3 + 2] - centroid[2]
            val bx = corners[j * 3] - centroid[0]
            val by = corners[j * 3 + 1] - centroid[1]
            val bz = corners[j * 3 + 2] - centroid[2]
            nx += ay * bz - az * by
            ny += az * bx - ax * bz
            nz += ax * by - ay * bx
        }
        area = 0.5f * sqrt(nx * nx + ny * ny + nz * nz)
        // ARCore's world is gravity aligned: walls are vertical, so drop any measured tilt from their normal.
        if (vertical) ny = 0f
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-9f) {
            normal[0] = nx / len
            normal[1] = ny / len
            normal[2] = nz / len
        }
        // In-plane axes: e1 horizontal along the surface, e2 perpendicular to it.
        if (vertical) {
            e1[0] = -normal[2]; e1[1] = 0f; e1[2] = normal[0]
        } else if (abs(normal[0]) < 0.9f) {
            e1[0] = 1f - normal[0] * normal[0]; e1[1] = -normal[0] * normal[1]; e1[2] = -normal[0] * normal[2]
        } else {
            e1[0] = -normal[2] * normal[0]; e1[1] = -normal[2] * normal[1]; e1[2] = 1f - normal[2] * normal[2]
        }
        var l = sqrt(e1[0] * e1[0] + e1[1] * e1[1] + e1[2] * e1[2])
        if (l < 1e-6f) { e1[0] = 1f; e1[1] = 0f; e1[2] = 0f; l = 1f }
        for (k in 0..2) e1[k] /= l
        e2[0] = normal[1] * e1[2] - normal[2] * e1[1]
        e2[1] = normal[2] * e1[0] - normal[0] * e1[2]
        e2[2] = normal[0] * e1[1] - normal[1] * e1[0]
        for (i in 0 until count) {
            val dx = corners[i * 3] - centroid[0]
            val dy = corners[i * 3 + 1] - centroid[1]
            val dz = corners[i * 3 + 2] - centroid[2]
            uv[i * 2] = dx * e1[0] + dy * e1[1] + dz * e1[2]
            uv[i * 2 + 1] = dx * e2[0] + dy * e2[1] + dz * e2[2]
        }
    }

    companion object {
        /** Upright surface. */
        const val KIND_WALL = 0
        /** Lowest horizontal surface. */
        const val KIND_FLOOR = 1
        /** Highest horizontal surface, when the room is tall enough for it to be a ceiling. */
        const val KIND_CEILING = 2
        /** Any other horizontal surface: table, desk, shelf, furniture top. */
        const val KIND_SURFACE = 3
    }
}

/** One 3D point of the environment (metres, room frame), from ARCore's motion-tracking point cloud. */
class RoomPoint(val x: Float, val y: Float, val z: Float)

/**
 * The saved room: the flat surfaces found during a scan plus a sparse 3D point cloud of everything the camera saw
 * (walls, floor, ceiling, furniture, objects), in the ARCore world frame of the first scan. Stored as a text file
 * in the app's private storage:
 *
 *     loomis-room 2
 *     W <vertical 0|1> <kind> <corner count> x y z x y z ...
 *     P x y z
 *
 * Version 1 maps (W lines without a kind) are still read. Points are rounded to millimetres.
 */
class RoomMap(val walls: List<RoomPlane>, val points: List<RoomPoint> = emptyList()) {
    /**
     * True if the map has at least one upright wall big enough for [RoomAlign]'s plane matching. A map without one
     * (for example a thin scan that only caught a floor and a table top) can still be tried with the 3D points
     * alone, but planes will never lock it; Loomis learns a better map silently instead.
     */
    fun canMatch(): Boolean = walls.any { it.vertical && it.area >= MIN_MATCH_WALL }

    fun format(): String {
        val sb = StringBuilder("JIM-VR-room $VERSION\n")
        for (w in walls) {
            sb.append("W ").append(if (w.vertical) 1 else 0).append(' ').append(w.kind).append(' ').append(w.count)
            for (v in w.corners) sb.append(' ').append(v)
            sb.append('\n')
        }
        for (p in points) {
            sb.append("P ").append(mm(p.x)).append(' ').append(mm(p.y)).append(' ').append(mm(p.z)).append('\n')
        }
        return sb.toString()
    }

    companion object {
        const val VERSION = 2
        const val LEGACY_VERSION = 1
        /** Smallest saved wall (m²) that plane matching can work with (same as RoomAlign.MIN_AREA). */
        const val MIN_MATCH_WALL = 0.04f

        private fun mm(v: Float): String = (Math.round(v * 1000f) / 1000f).toString()

        /** null if the text isn't a room map this version understands. */
        fun parse(text: String): RoomMap? {
            val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            if (lines.isEmpty()) return null
            val header = lines[0]
            if (header != "JIM-VR-room $VERSION" && header != "JIM-VR-room $LEGACY_VERSION") return null
            val legacy = header == "JIM-VR-room $LEGACY_VERSION"
            val walls = ArrayList<RoomPlane>()
            val points = ArrayList<RoomPoint>()
            for (line in lines.drop(1)) {
                val p = line.split(' ').filter { it.isNotEmpty() }
                if (p[0] == "P") {
                    if (legacy || p.size != 4) return null
                    val x = p[1].toFloatOrNull() ?: return null
                    val y = p[2].toFloatOrNull() ?: return null
                    val z = p[3].toFloatOrNull() ?: return null
                    if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return null
                    points += RoomPoint(x, y, z)
                    continue
                }
                if (p[0] != "W") return null
                // v2: W vertical kind n ...  /  v1: W vertical n ...
                var at = if (legacy) 2 else 3
                val vertical = when (p.getOrNull(1)) { "1" -> true; "0" -> false; else -> return null }
                val kind = if (legacy) {
                    if (vertical) RoomPlane.KIND_WALL else RoomPlane.KIND_SURFACE
                } else {
                    (p.getOrNull(2)?.toIntOrNull() ?: return null)
                }
                val n = p.getOrNull(at)?.toIntOrNull() ?: return null
                at++
                if (n < 3 || p.size != at + n * 3) return null
                val c = FloatArray(n * 3)
                for (i in c.indices) {
                    val v = p[at + i].toFloatOrNull() ?: return null
                    if (!v.isFinite()) return null
                    c[i] = v
                }
                walls += RoomPlane(c, vertical, if (vertical) RoomPlane.KIND_WALL else kind)
            }
            return if (walls.isEmpty()) null else RoomMap(walls, points)
        }
    }
}

/**
 * Finds where a saved room sits in a live ARCore session. Both worlds are gravity-aligned (y up) but ARCore
 * gives every session its own origin and heading, so only a rotation [Result.yaw] about the vertical axis and
 * a translation are unknown. Live planes are matched to saved surfaces: every candidate placement is scored by
 * the detected area that lands on saved surfaces. A placement is accepted only if
 *
 *  - at least two walls in clearly different directions fit onto two different saved walls,
 *  - the matched area is large enough,
 *  - the phone ends up inside the saved room, and
 *  - no clearly different placement scores nearly as well (protects against symmetric rooms).
 */
object RoomAlign {
    /** Maps live-world points into the saved room: x' = cos(yaw)·x + sin(yaw)·z + tx, y' = y + ty, z' = -sin(yaw)·x + cos(yaw)·z + tz. */
    class Result(val yaw: Float, val tx: Float, val ty: Float, val tz: Float, val overlap: Float) {
        private val c = cos(yaw)
        private val s = sin(yaw)

        /** Writes the live-world position of the saved point (x, y, z) into [out]. */
        fun toLive(x: Float, y: Float, z: Float, out: FloatArray) {
            val dx = x - tx
            val dz = z - tz
            out[0] = c * dx - s * dz
            out[1] = y - ty
            out[2] = s * dx + c * dz
        }

        /** Writes the saved-room position of the live-world point (x, y, z) into [out]. */
        fun toSaved(x: Float, y: Float, z: Float, out: FloatArray) {
            out[0] = c * x + s * z + tx
            out[1] = y + ty
            out[2] = -s * x + c * z + tz
        }
    }

    /**
     * Primitive open-addressing 3D voxel hash set (zero boxing). Keys are 63-bit packed signed grid coordinates
     * (21 bits per axis, bit 63 always 0), so -1L marks an empty slot.
     */
    class VoxelSet(points: List<RoomPoint>, val cell: Float) {
        private val inv = 1f / cell
        private val mask: Int
        private val keys: LongArray
        val size: Int

        init {
            var cap = 16
            while (cap < points.size * 2) cap = cap shl 1
            mask = cap - 1
            keys = LongArray(cap) { EMPTY }
            var count = 0
            for (p in points) {
                val k = pack(floorIdx(p.x * inv), floorIdx(p.y * inv), floorIdx(p.z * inv))
                var i = mix(k) and mask
                while (true) {
                    val cur = keys[i]
                    if (cur == EMPTY) {
                        keys[i] = k
                        count++
                        break
                    }
                    if (cur == k) break
                    i = (i + 1) and mask
                }
            }
            size = count
        }

        private fun contains(k: Long): Boolean {
            var i = mix(k) and mask
            while (true) {
                val cur = keys[i]
                if (cur == k) return true
                if (cur == EMPTY) return false
                i = (i + 1) and mask
            }
        }

        /** True if any stored point falls in the 2×2×2 nearest voxels around (x, y, z). */
        fun near(x: Float, y: Float, z: Float): Boolean {
            val ix = floorIdx(x * inv - 0.5f)
            val iy = floorIdx(y * inv - 0.5f)
            val iz = floorIdx(z * inv - 0.5f)
            for (dx in 0..1) for (dy in 0..1) for (dz in 0..1) {
                if (contains(pack(ix + dx, iy + dy, iz + dz))) return true
            }
            return false
        }

        private companion object {
            const val EMPTY = -1L
            const val MASK21 = 0x1FFFFFL
            fun floorIdx(v: Float): Int = kotlin.math.floor(v.toDouble()).toInt()
            fun pack(ix: Int, iy: Int, iz: Int): Long =
                ((ix.toLong() and MASK21) shl 42) or ((iy.toLong() and MASK21) shl 21) or (iz.toLong() and MASK21)
            fun mix(k: Long): Int {
                var h = k xor (k ushr 33)
                h *= -0xae502812aa7333L
                h = h xor (h ushr 33)
                return h.toInt()
            }
        }
    }

    /**
     * Precomputed two-scale spatial index of the saved room's 3D point cloud. Built once when locating starts
     * so repeated alignment attempts stay fast on the GL thread.
     *
     *  - [tight] (`0.14 m` cell): guaranteed match within ±7 cm.
     *  - [loose] (`0.22 m` cell): guaranteed match within ±11 cm; filters out points that only "fail" a
     *    competing symmetric pose because of small wall-plane jitter.
     */
    class PointIndex(val points: List<RoomPoint>) {
        val tight = VoxelSet(points, TIGHT_CELL)
        val loose = VoxelSet(points, LOOSE_CELL)
        /** Wide voxels for the coarse first pass of the point-only search. */
        val coarse = VoxelSet(points, COARSE_CELL)
    }

    private const val MIN_AREA = 0.04f       // ignore tiny fragments (m²) - lowered to catch more ARCore pieces
    private const val OFFSET_TOL = 0.20f     // m: allowed distance between matched surfaces - increased from 14cm to 20cm
    private const val MIN_OVERLAP = 0.06f    // m²: smallest overlap for a live plane to count as matched - lowered
    /**
     * Share of a surface that must be matched. It is measured against the smaller of the live plane and the
     * saved surfaces it lies on, so a wall ARCore now sees larger than during the scan (or a saved wall split
     * into pieces) still counts.
     */
    private const val COVER = 0.40f          // lowered from 55% to 40% - ARCore often splits walls
    private const val MIN_SCORE = 0.5f       // m²: total matched area needed for a lock - lowered from 0.8
    private const val MARGIN = 1.15f         // the best placement must beat any clearly different one by this factor - lowered from 1.3
    private const val COS_TOL = 0.9848f      // cos(10°): allowed angle between matched surfaces - relaxed from 9°
    private const val MAX_PLANES = 16        // increased from 12 to handle more fragmented planes
    private const val MAX_TYS = 16
    private const val MAX_CLUSTERS = 16
    private const val FLOOR_STEP = 0.20f     // m: saved horizontal surfaces this close to the lowest one are floor pieces - relaxed
    private const val FLOOR_REACH = 2.0f     // m: standing this far outside the detected floor patch still counts - increased
    private const val BUDGET = 2000          // score evaluations per attempt, to keep the frame time bounded - increased

    // 3D point-cloud disambiguation constants (for symmetric rectangular/square rooms).
    private const val TIGHT_CELL = 0.14f
    private const val LOOSE_CELL = 0.22f
    private const val MIN_LIVE_POINTS = 30   // lowered from 40
    private const val MIN_SAVED_POINTS = 60  // lowered from 80
    private const val MAX_EVAL_POINTS = 500  // increased from 400
    private const val MIN_POINT_HITS = 15    // lowered from 25
    private const val MIN_POINT_FRAC = 0.30f // lowered from 0.45
    private const val MIN_UNIQUE_POINTS = 10 // lowered from 15
    private const val POINT_Z_MIN = 2.5f     // McNemar paired z-score (~p < 0.01) - relaxed from 4.0
    private const val POINT_RATIO_MIN = 1.4f // unique matches for winner must exceed loser by this factor - relaxed from 1.8
    private const val SANITY_LIVE_POINTS = 60  // lowered from 80
    private const val SANITY_SAVED_POINTS = 150 // lowered from 200
    private const val SANITY_MIN_FRAC = 0.10f  // lowered from 0.15

    // Point-only fallback (saved room without walls, or no wall detected yet). It searches heading and position
    // around the phone on a coarse grid first, refines the best peaks tightly, and accepts a placement only when
    // it is clearly better than every different placement, so a plain dense cloud cannot produce a false lock.
    private const val COARSE_CELL = 0.36f    // m: coarse voxel, must cover the coarse grid error
    private const val ONLY_RADIUS = 2.5f     // m: search range around the phone
    private const val ONLY_STEP = 0.25f      // m: coarse translation grid step
    private const val ONLY_YAWS = 60         // coarse heading steps of 6 degrees
    private const val ONLY_RAW = 36          // coarse peaks kept before thinning out
    private const val ONLY_SEEDS = 10        // distinct coarse peaks refined
    private const val ONLY_EVAL_POINTS = 320 // live points used for refinement and verification
    private const val ONLY_COARSE_POINTS = 72 // live points used for the coarse pass
    private const val ONLY_MIN_LIVE = 40
    private const val ONLY_MIN_SAVED = 60
    private const val ONLY_MIN_HITS = 18     // tight matches needed to lock
    private const val ONLY_MIN_FRAC = 0.35f  // share of the evaluated live points that must match tightly
    private const val ONLY_MARGIN_HITS = 8   // the best placement must beat any different one by this many hits
    private const val ONLY_MARGIN_RATIO = 1.5f

    /** Short diagnostic from the most recent [solve] call (safe to read on the same thread for logging). */
    @Volatile var lastReason: String = ""
        private set
    
    /** Detailed diagnostic info from the most recent [solve] call. */
    @Volatile var lastDiagnostic: String = ""
        private set

    /**
     * [live]: planes detected in the current session (ARCore world, camera started at [camera]).
     * [saved]: surfaces of the saved room. When two placements fit the walls nearly as well (e.g. a
     * rectangular room rotated 180°), [livePoints] and [savedPoints] (or a prebuilt [savedIndex]) break the tie
     * using paired 3D point-cloud agreement (McNemar's test with a two-scale voxel guard against wall jitter).
     * Returns null while there isn't enough information to be sure.
     */
    fun solve(
        live: List<RoomPlane>,
        saved: List<RoomPlane>,
        camera: FloatArray = FloatArray(3),
        livePoints: List<RoomPoint> = emptyList(),
        savedPoints: List<RoomPoint> = emptyList(),
        savedIndex: PointIndex? = null,
    ): Result? {
        val lv = live.filter { it.vertical && it.area >= MIN_AREA }.sortedByDescending { it.area }.take(MAX_PLANES)
        val lh = live.filter { !it.vertical && it.area >= MIN_AREA }.sortedByDescending { it.area }.take(MAX_PLANES)
        val sv = saved.filter { it.vertical && it.area >= MIN_AREA }.sortedByDescending { it.area }.take(MAX_PLANES)
        val sh = saved.filter { !it.vertical && it.area >= MIN_AREA }.sortedByDescending { it.area }.take(MAX_PLANES)
        val diag = StringBuilder()
        diag.append("live: v=${lv.size} h=${lh.size} saved: v=${sv.size} h=${sh.size} ")
        diag.append("livePts=${livePoints.size} savedPts=${savedPoints.size} ")
        if (lv.isEmpty() || sv.isEmpty()) {
            // No walls on one side: ARCore's planes cannot place the room, so try the 3D points alone (a saved map
            // without walls, or a moment before any wall has been detected). The reason explains why not yet.
            val res = pointsOnly(lv, lh, sv, sh, camera, livePoints, savedPoints, savedIndex, diag)
            diag.append("points-only: ").append(lastReason)
            lastDiagnostic = diag.toString()
            return res
        }

        class Candidate(val yaw: Float, val tx: Float, val ty: Float, val tz: Float, val score: Float)

        val floorY = sh.minOfOrNull { it.centroid[1] }
        var meanWallY = 0f
        for (q in sv) meanWallY += q.centroid[1]
        meanWallY /= sv.size

        fun heightOk(dy: Float): Boolean {
            val py = camera[1] + dy
            return if (floorY != null) py - floorY in 0.2f..2.7f else abs(py - meanWallY) <= 2.0f
        }

        // Height offsets: prioritize floor-to-floor, then horizontal pairs, then wall centres; reject any that
        // would place the camera underground or above the ceiling before spending score budget on them.
        val tys = FloatArray(MAX_TYS)
        var tn = 0
        fun addTy(v: Float) {
            if (abs(v) > 3f || !heightOk(v)) return
            for (k in 0 until tn) if (abs(tys[k] - v) < 0.02f) return
            if (tn < tys.size) tys[tn++] = v
        }
        if (lh.isNotEmpty() && floorY != null) {
            addTy(floorY - lh.minOf { it.centroid[1] })
        }
        for (i in lh) for (j in sh) {
            val dy = j.centroid[1] - i.centroid[1]
            if (abs(dy) < 2.2f) addTy(dy)
        }
        for (p in lv) for (q in sv) addTy(q.centroid[1] - p.centroid[1])
        if (tn == 0) {
            lastReason = "no-tys"
            lastDiagnostic = diag.toString() + "no valid height offsets"
            return null
        }

        val accepted = ArrayList<Candidate>()
        var budget = BUDGET
        var totalShifts = 0
        // Scratch buffers reused by every candidate: scoring runs hundreds of times per attempt, so it must not
        // allocate (the solver runs on the GL thread and garbage there shows up as frame hitches while locating).
        val sc = Scratch()
        // Computed once: yawCandidates() builds its own vote lists.
        val yaws = yawCandidates(lv, sv)

        // 1. Yaw candidates: rotations that make detected walls parallel to saved walls.
        for (yaw in yaws) {
            if (budget <= 0) break
            val c = cos(yaw)
            val s = sin(yaw)
            // 2. Wall pairs that are parallel at this yaw each demand one linear constraint on (tx, tz):
            //    n_j · t = d_j - sign · d_i
            val cons = ArrayList<FloatArray>()   // ux, uz, b, live index, saved index
            for (i in lv.indices) {
                val p = lv[i]
                val nx = c * p.normal[0] + s * p.normal[2]
                val nz = -s * p.normal[0] + c * p.normal[2]
                val di = p.normal[0] * p.centroid[0] + p.normal[2] * p.centroid[2]
                for (j in sv.indices) {
                    val q = sv[j]
                    val dot = nx * q.normal[0] + nz * q.normal[2]
                    if (abs(dot) < COS_TOL) continue
                    val sign = if (dot > 0f) 1f else -1f
                    val dj = q.normal[0] * q.centroid[0] + q.normal[2] * q.centroid[2]
                    cons += floatArrayOf(q.normal[0], q.normal[2], dj - sign * di, i.toFloat(), j.toFloat())
                }
            }
            if (cons.size < 2) continue

            // 3. Translating along two non-parallel wall constraints fixes (tx, tz).
            val shifts = ArrayList<FloatArray>()  // tx, tz
            for (a in 0 until cons.size) for (b in a + 1 until cons.size) {
                val ca = cons[a]
                val cb = cons[b]
                if (ca[3] == cb[3] || ca[4] == cb[4]) continue
                val det = ca[0] * cb[1] - ca[1] * cb[0]
                if (abs(det) < 0.21f) continue   // < ~12° apart: nearly parallel, imprecise
                val tx = (ca[2] * cb[1] - cb[2] * ca[1]) / det
                val tz = (ca[0] * cb[2] - cb[0] * ca[2]) / det
                if (abs(tx) > 30f || abs(tz) > 30f) continue
                var seen = false
                for (q in shifts) if (abs(q[0] - tx) < 0.015f && abs(q[1] - tz) < 0.015f) { seen = true; break }
                if (!seen) shifts += floatArrayOf(tx, tz)
            }
            if (shifts.isEmpty()) continue
            totalShifts += shifts.size

            // 4. Filter by insideRoom before spending score budget.
            loop@ for (t in shifts) for (k in 0 until tn) {
                if (budget <= 0) break@loop
                val tx = t[0]
                val tz = t[1]
                val ty = tys[k]
                if (!insideRoom(sv, sh, c, s, tx, ty, tz, camera, sc)) continue
                budget--
                val total = score(lv, lh, sv, sh, c, s, tx, ty, tz, sc)
                if (total < MIN_SCORE) continue
                if (!hasWallCorner(lv, sv, c, s, tx, ty, tz, sc)) continue
                accepted += Candidate(yaw, tx, ty, tz, total)
            }
        }
        if (accepted.isEmpty()) {
            lastReason = if (totalShifts == 0) "no-shifts(lv=${lv.size},sv=${sv.size})" else "no-candidates(shifts=$totalShifts)"
            lastDiagnostic = diag.toString() + "yaws=${yaws.size} shifts=$totalShifts accepted=0"
            return null
        }

        // Deduplicate into distinct pose clusters (keep best plane score per cluster).
        accepted.sortByDescending { it.score }
        val clusters = ArrayList<Candidate>(MAX_CLUSTERS)
        for (cand in accepted) {
            var dup = false
            for (cl in clusters) {
                val yawDiff = abs(wrap(cand.yaw - cl.yaw))
                val dist = sqrt((cand.tx - cl.tx) * (cand.tx - cl.tx) + (cand.tz - cl.tz) * (cand.tz - cl.tz))
                if (yawDiff < 0.26f && dist < 0.35f && abs(cand.ty - cl.ty) < 0.3f) { dup = true; break }
            }
            if (!dup) {
                clusters += cand
                if (clusters.size >= MAX_CLUSTERS) break
            }
        }

        val best = clusters[0]
        val points = savedIndex?.points ?: savedPoints
        // Built at most once per call even when only raw saved points were passed.
        var builtIndex: PointIndex? = savedIndex
        fun index(): PointIndex {
            val ready = builtIndex
            if (ready != null) return ready
            return PointIndex(points).also { builtIndex = it }
        }

        // 5. Unambiguous on planes alone.
        if (clusters.size == 1 || best.score >= MARGIN * clusters[1].score) {
            if (livePoints.size >= SANITY_LIVE_POINTS && points.size >= SANITY_SAVED_POINTS) {
                val samp = samplePoints(livePoints)
                val idx = index()
                val hits = countMatches(samp, idx.tight, cos(best.yaw), sin(best.yaw), best.tx, best.ty, best.tz)
                val frac = hits.toFloat() / samp.size
                if (frac < SANITY_MIN_FRAC) {
                    lastReason = "pt-sanity-fail(${"%.2f".format(frac)})"
                    lastDiagnostic = diag.toString() + "clusters=${clusters.size} bestScore=${"%.1f".format(best.score)} sanityFrac=${"%.2f".format(frac)}"
                    return null
                }
            }
            lastReason = "plane-lock(${"%.1f".format(best.score)})"
            lastDiagnostic = diag.toString() + "clusters=${clusters.size} bestScore=${"%.1f".format(best.score)} 2ndScore=${if (clusters.size > 1) "%.1f".format(clusters[1].score) else "none"}"
            return Result(best.yaw, best.tx, best.ty, best.tz, best.score)
        }

        // 6. Plane-ambiguous (e.g. rectangular or square room): break the tie with 3D point-cloud agreement.
        val near = clusters.filter { it.score * MARGIN >= best.score }
        if (livePoints.size < MIN_LIVE_POINTS || points.size < MIN_SAVED_POINTS) {
            lastReason = "ambiguous-no-pts(n=${near.size},lp=${livePoints.size},sp=${points.size})"
            lastDiagnostic = diag.toString() + "clusters=${clusters.size} near=${near.size} bestScore=${"%.1f".format(best.score)} MARGIN=$MARGIN"
            return null
        }

        val samp = samplePoints(livePoints)
        val idx = index()
        val nSamp = samp.size
        class PtScore(val cand: Candidate, val hits: Int, val tight: BooleanArray, val loose: BooleanArray)

        val ptScores = ArrayList<PtScore>(near.size)
        for (cl in near) {
            val c = cos(cl.yaw)
            val s = sin(cl.yaw)
            val tm = BooleanArray(nSamp)
            val lm = BooleanArray(nSamp)
            var hits = 0
            for (k in 0 until nSamp) {
                val p = samp[k]
                val px = c * p.x + s * p.z + cl.tx
                val py = p.y + cl.ty
                val pz = -s * p.x + c * p.z + cl.tz
                if (idx.tight.near(px, py, pz)) {
                    tm[k] = true
                    lm[k] = true
                    hits++
                } else if (idx.loose.near(px, py, pz)) {
                    lm[k] = true
                }
            }
            ptScores += PtScore(cl, hits, tm, lm)
        }
        ptScores.sortWith(compareByDescending<PtScore> { it.hits }.thenByDescending { it.cand.score })
        val top = ptScores[0]
        val topFrac = top.hits.toFloat() / nSamp
        if (top.hits < MIN_POINT_HITS || topFrac < MIN_POINT_FRAC) {
            lastReason = "ambiguous-low-pts(f=${"%.2f".format(topFrac)},n=${near.size})"
            lastDiagnostic = diag.toString() + "clusters=${clusters.size} near=${near.size} topHits=${top.hits} topFrac=${"%.2f".format(topFrac)} MIN_HITS=$MIN_POINT_HITS MIN_FRAC=$MIN_POINT_FRAC"
            return null
        }
        // Winner must beat every competing symmetric pose on points that match it tightly and miss the other loosely.
        var worstZ = Float.MAX_VALUE
        for (k in 1 until ptScores.size) {
            val oth = ptScores[k]
            var onlyTop = 0
            var onlyOth = 0
            for (i in 0 until nSamp) {
                if (top.tight[i] && !oth.loose[i]) onlyTop++
                if (oth.tight[i] && !top.loose[i]) onlyOth++
            }
            val z = (onlyTop - onlyOth) / sqrt(max(onlyTop + onlyOth, 1).toFloat())
            val ratio = onlyTop.toFloat() / max(onlyOth, 1)
            worstZ = min(worstZ, z)
            if (onlyTop < MIN_UNIQUE_POINTS || z < POINT_Z_MIN || ratio < POINT_RATIO_MIN) {
                lastReason = "ambiguous-pts(f=${"%.2f".format(topFrac)},${onlyTop}v${onlyOth},z=${"%.1f".format(z)})"
                lastDiagnostic = diag.toString() + "clusters=${clusters.size} near=${near.size} onlyTop=$onlyTop onlyOth=$onlyOth z=${"%.1f".format(z)} ratio=${"%.2f".format(ratio)} MIN_UNIQUE=$MIN_UNIQUE_POINTS Z_MIN=$POINT_Z_MIN RATIO_MIN=$POINT_RATIO_MIN"
                return null
            }
        }
        lastReason = "pt-lock(f=${"%.2f".format(topFrac)},z=${"%.1f".format(worstZ)})"
        lastDiagnostic = diag.toString() + "clusters=${clusters.size} near=${near.size} topHits=${top.hits} topFrac=${"%.2f".format(topFrac)} worstZ=${"%.1f".format(worstZ)}"
        return Result(top.cand.yaw, top.cand.tx, top.cand.ty, top.cand.tz, top.cand.score)
    }

    /**
     * Buffers reused across every scoring call of one [solve]: mapped corners, projected corners, clip polygons
     * and the clip-area ping-pong buffers are written into these instead of being allocated. A full search used
     * to create hundreds of thousands of tiny FloatArrays, and that garbage on the GL thread showed up as frame
     * hitches while the saved room was being looked for.
     */
    private class Scratch {
        private var mapBuf = FloatArray(0)
        private var subBuf = FloatArray(0)
        private var clipBufs: Array<FloatArray> = emptyArray()
        private var aBuf = FloatArray(0)
        private var bBuf = FloatArray(0)
        private var polyBuf = FloatArray(0)
        private var hitBuf = FloatArray(0)

        fun map(n: Int): FloatArray {
            if (mapBuf.size < n) mapBuf = FloatArray(n)
            return mapBuf
        }

        fun sub(n: Int): FloatArray {
            if (subBuf.size < n) subBuf = FloatArray(n)
            return subBuf
        }

        /** The [i]-th clip polygon, with room for [n] floats. */
        fun clip(i: Int, n: Int): FloatArray {
            if (i >= clipBufs.size) {
                val old = clipBufs
                val cap = maxOf(i + 1, old.size * 2)
                clipBufs = Array(cap) { k -> if (k < old.size) old[k] else FloatArray(0) }
            }
            var c = clipBufs[i]
            if (c.size < n) {
                c = FloatArray(n)
                clipBufs[i] = c
            }
            return c
        }

        /** First of the two ping-pong buffers used by [clipArea]; both are grown together. */
        fun clipA(cap: Int): FloatArray {
            if (aBuf.size < cap) {
                aBuf = FloatArray(cap)
                bBuf = FloatArray(cap)
            }
            return aBuf
        }

        fun clipB(): FloatArray = bBuf

        fun poly(n: Int): FloatArray {
            if (polyBuf.size < n) polyBuf = FloatArray(n)
            return polyBuf
        }

        fun hits(n: Int): FloatArray {
            if (hitBuf.size < n) hitBuf = FloatArray(n)
            return hitBuf
        }
    }

    /**
     * Point-only placement, used when the saved room has no wall (or none was detected yet). The phone lies on a
     * saved floor and the live floor, which fixes the height offset; heading and position are searched around the
     * phone on a coarse grid with wide voxels, the best distinct peaks are refined against the tight (0.14 m) and
     * loose (0.22 m) indices, and the winner is accepted only if most sampled live points land tightly on saved
     * points AND no clearly different placement comes close. Returns null (with [lastReason]) otherwise.
     */
    private fun pointsOnly(
        lv: List<RoomPlane>, lh: List<RoomPlane>, sv: List<RoomPlane>, sh: List<RoomPlane>,
        camera: FloatArray, livePoints: List<RoomPoint>, savedPoints: List<RoomPoint>, savedIndex: PointIndex?,
        diag: StringBuilder,
    ): Result? {
        val points = savedIndex?.points ?: savedPoints
        if (livePoints.size < ONLY_MIN_LIVE || points.size < ONLY_MIN_SAVED) {
            lastReason = "pts-only-need-points(lp=${livePoints.size},sp=${points.size})"
            lastDiagnostic = diag.toString()
            return null
        }
        val floorLive = lh.minOfOrNull { it.centroid[1] }
        val floorSaved = sh.minOfOrNull { it.centroid[1] }
        if (floorLive == null || floorSaved == null) {
            lastReason = "pts-only-no-floor(lh=${lh.size},sh=${sh.size})"
            lastDiagnostic = diag.toString()
            return null
        }
        val ty = floorSaved - floorLive
        val height = camera[1] + ty - floorSaved
        if (abs(ty) > 3f || height < 0.2f || height > 2.7f) {
            lastReason = "pts-only-height(ty=${"%.2f".format(ty)},h=${"%.2f".format(height)})"
            lastDiagnostic = diag.toString()
            return null
        }
        val idx = savedIndex ?: PointIndex(points)

        // Bounded, evenly spread samples: more points do not help the coarse pass and cost time on the phone.
        val all = samplePoints(livePoints)
        val pts = stride(all, ONLY_EVAL_POINTS)
        val n = pts.size
        val coarsePts = stride(pts, ONLY_COARSE_POINTS)
        val nC = coarsePts.size

        // 1. Coarse pass: heading x translation on a grid around the phone, in wide voxels. Only the best peaks of
        //    a small insertion-sorted table are kept; poses that can no longer reach it stop early.
        val steps = (2f * ONLY_RADIUS / ONLY_STEP + 0.5f).toInt()
        val yawStep = TWO_PI / ONLY_YAWS
        val topHits = IntArray(ONLY_RAW)
        val topYaw = FloatArray(ONLY_RAW)
        val topTx = FloatArray(ONLY_RAW)
        val topTz = FloatArray(ONLY_RAW)
        var topN = 0
        val qx = FloatArray(nC)
        val qy = FloatArray(nC)
        val qz = FloatArray(nC)
        for (yi in 0 until ONLY_YAWS) {
            val yaw = -PI_F + yi * yawStep
            val c = cos(yaw)
            val s = sin(yaw)
            for (k in 0 until nC) {
                val p = coarsePts[k]
                qx[k] = c * p.x + s * p.z
                qy[k] = p.y + ty
                qz[k] = -s * p.x + c * p.z
            }
            for (ix in 0..steps) {
                val tx = camera[0] - ONLY_RADIUS + ix * ONLY_STEP
                for (iz in 0..steps) {
                    val tz = camera[2] - ONLY_RADIUS + iz * ONLY_STEP
                    val floor = if (topN >= ONLY_RAW) topHits[topN - 1] + 1 else 0
                    var hits = 0
                    for (k in 0 until nC) {
                        if (idx.coarse.near(qx[k] + tx, qy[k], qz[k] + tz)) hits++
                        if (hits + (nC - 1 - k) < floor) break
                    }
                    if (hits > 0 && hits >= floor) {
                        var at = if (topN < ONLY_RAW) topN else ONLY_RAW - 1
                        if (topN < ONLY_RAW) topN++
                        while (at > 0 && topHits[at - 1] < hits) {
                            topHits[at] = topHits[at - 1]
                            topYaw[at] = topYaw[at - 1]
                            topTx[at] = topTx[at - 1]
                            topTz[at] = topTz[at - 1]
                            at--
                        }
                        topHits[at] = hits
                        topYaw[at] = yaw
                        topTx[at] = tx
                        topTz[at] = tz
                    }
                }
            }
        }
        val coarseBest = if (topN > 0) topHits[0] else 0

        // 2. Thin the coarse peaks out to clearly different headings/positions so one basin cannot fill the list.
        val seeds = ArrayList<FloatArray>(ONLY_SEEDS)
        for (i in 0 until topN) {
            var dup = false
            for (sd in seeds) {
                val dx = topTx[i] - sd[1]
                val dz = topTz[i] - sd[2]
                if (abs(wrap(topYaw[i] - sd[0])) < 0.14f && sqrt(dx * dx + dz * dz) < 0.45f) { dup = true; break }
            }
            if (!dup) {
                seeds += floatArrayOf(topYaw[i], topTx[i], topTz[i])
                if (seeds.size >= ONLY_SEEDS) break
            }
        }
        if (seeds.isEmpty()) {
            lastReason = "pts-only-no-candidates"
            lastDiagnostic = diag.toString() + "seeds=0"
            return null
        }

        // 3. Refine each peak locally: heading in 1.5 degree steps, position in 10 cm steps, against tight/loose.
        val fx = FloatArray(n)
        val fy = FloatArray(n)
        val fz = FloatArray(n)
        val refined = ArrayList<FloatArray>(seeds.size)   // yaw, tx, tz, tight hits, loose-only hits
        for (sd in seeds) {
            val yaw0 = sd[0]
            val tx0 = sd[1]
            val tz0 = sd[2]
            var bestTight = -1
            var bestLoose = -1
            var bestYaw = yaw0
            var bestX = tx0
            var bestZ = tz0
            for (dy in -2..2) {
                val yaw = yaw0 + dy * 0.0262f
                val c = cos(yaw)
                val s = sin(yaw)
                for (k in 0 until n) {
                    val p = pts[k]
                    fx[k] = c * p.x + s * p.z
                    fy[k] = p.y + ty
                    fz[k] = -s * p.x + c * p.z
                }
                for (dx in -2..2) for (dz in -2..2) {
                    val tx = tx0 + dx * 0.1f
                    val tz = tz0 + dz * 0.1f
                    var ht = 0
                    var hl = 0
                    for (k in 0 until n) {
                        val px = fx[k] + tx
                        val py = fy[k]
                        val pz = fz[k] + tz
                        if (idx.tight.near(px, py, pz)) ht++
                        else if (idx.loose.near(px, py, pz)) hl++
                    }
                    if (ht > bestTight || (ht == bestTight && hl > bestLoose)) {
                        bestTight = ht
                        bestLoose = hl
                        bestYaw = yaw
                        bestX = tx
                        bestZ = tz
                    }
                }
            }
            if (bestTight > 0) refined += floatArrayOf(bestYaw, bestX, bestZ, bestTight.toFloat(), bestLoose.toFloat())
        }
        if (refined.isEmpty()) {
            lastReason = "pts-only-low(f=0.00,hits=0,n=0)"
            lastDiagnostic = diag.toString() + "coarseBest=$coarseBest refined=0"
            return null
        }

        // 4. Clearly different placements (a different heading and position) compete; near duplicates merge.
        refined.sortWith(compareByDescending<FloatArray> { it[3] }.thenByDescending { it[4] })
        val distinct = ArrayList<FloatArray>(refined.size)
        for (cl in refined) {
            var dup = false
            for (d in distinct) {
                val dx = cl[1] - d[1]
                val dz = cl[2] - d[2]
                if (abs(wrap(cl[0] - d[0])) < 0.14f && sqrt(dx * dx + dz * dz) < 0.4f) { dup = true; break }
            }
            if (!dup) distinct += cl
        }
        val best = distinct[0]
        val bh = best[3].toInt()
        val bl = best[4].toInt()
        val second = if (distinct.size > 1) distinct[1][3].toInt() else 0
        val frac = bh.toFloat() / n
        diag.append("ptsOnly: n=").append(n).append(" seeds=").append(seeds.size).append(" coarseBest=").append(coarseBest)
            .append(" clusters=").append(distinct.size).append(" best=").append(bh).append('/').append(n)
            .append("(${"%.2f".format(frac)}) loose=").append(bl).append(" 2nd=").append(second).append(' ')
        if (bh < ONLY_MIN_HITS || frac < ONLY_MIN_FRAC) {
            lastReason = "pts-only-low(f=${"%.2f".format(frac)},hits=$bh,n=${distinct.size})"
            lastDiagnostic = diag.toString()
            return null
        }
        // The winner has to stand out from every different placement: a plain dense cloud matches everywhere.
        if (bh - second < ONLY_MARGIN_HITS || bh < ONLY_MARGIN_RATIO * max(second, 1)) {
            lastReason = "pts-only-ambiguous(${bh}v$second,n=${distinct.size})"
            lastDiagnostic = diag.toString()
            return null
        }
        lastReason = "pts-lock-only(f=${"%.2f".format(frac)},hits=$bh,2nd=$second)"
        lastDiagnostic = diag.toString()
        return Result(best[0], best[1], ty, best[2], bh.toFloat())
    }

    private fun stride(points: List<RoomPoint>, n: Int): List<RoomPoint> {
        if (points.size <= n) return points
        val out = ArrayList<RoomPoint>(n)
        for (i in 0 until n) out += points[(i.toLong() * points.size / n).toInt()]
        return out
    }

    private fun samplePoints(points: List<RoomPoint>): List<RoomPoint> {
        if (points.size <= MAX_EVAL_POINTS) return points
        val out = ArrayList<RoomPoint>(MAX_EVAL_POINTS)
        val step = points.size.toFloat() / MAX_EVAL_POINTS
        for (i in 0 until MAX_EVAL_POINTS) out += points[(i * step).toInt()]
        return out
    }

    private fun countMatches(
        points: List<RoomPoint>, grid: VoxelSet, c: Float, s: Float, tx: Float, ty: Float, tz: Float,
    ): Int {
        var hits = 0
        for (p in points) {
            val px = c * p.x + s * p.z + tx
            val py = p.y + ty
            val pz = -s * p.x + c * p.z + tz
            if (grid.near(px, py, pz)) hits++
        }
        return hits
    }

    /**
     * Rotations (radians, about +y) that make a live wall parallel to a saved wall. A wall pair votes for
     * yaw modulo pi (parallel has no direction); weights are summed around each angle so fragmented walls
     * still produce a dominant peak, and each peak is returned with and without +pi.
     */
    private fun yawCandidates(lv: List<RoomPlane>, sv: List<RoomPlane>): FloatArray {
        // Doubling the angle turns "mod pi" into a plain circular average.
        val votes = ArrayList<FloatArray>()   // yaw mod pi, weight
        for (p in lv) {
            val a = atan2(p.normal[0], p.normal[2])
            for (q in sv) {
                val b = atan2(q.normal[0], q.normal[2])
                var d = (b - a) % PI_F
                if (d < 0f) d += PI_F
                votes += floatArrayOf(d, min(p.area, q.area))
            }
        }
        val summed = ArrayList<FloatArray>(votes.size)
        for (v in votes) {
            var total = 0f
            for (u in votes) if (angleDistance(v[0], u[0]) < 0.14f) total += u[1]
            summed += floatArrayOf(v[0], total)
        }
        summed.sortByDescending { it[1] }
        val peaks = ArrayList<Float>()
        for (v in summed) {
            if (peaks.size >= 5) break
            var close = false
            for (u in peaks) if (angleDistance(v[0], u) < 0.14f) { close = true; break }
            if (!close) peaks += v[0]
        }
        val out = FloatArray(peaks.size * 2)
        var n = 0
        for (peak in peaks) {
            var sx = 0f
            var sy = 0f
            for (v in votes) {
                if (angleDistance(peak, v[0]) >= 0.14f) continue
                sx += cos(2f * v[0]) * v[1]
                sy += sin(2f * v[0]) * v[1]
            }
            var yaw = 0.5f * atan2(sy, sx)
            if (yaw < 0f) yaw += PI_F
            out[n++] = yaw
            out[n++] = wrap(yaw + PI_F)
        }
        return out
    }

    /** Convex polygon overlap area in m²: mapped live corners [mapped] against saved plane [q]. */
    private fun overlap(mapped: FloatArray, n: Int, q: RoomPlane, sc: Scratch): Float {
        val sub = sc.sub(n * 2)
        for (k in 0 until n) {
            val dx = mapped[k * 3] - q.centroid[0]
            val dy = mapped[k * 3 + 1] - q.centroid[1]
            val dz = mapped[k * 3 + 2] - q.centroid[2]
            sub[k * 2] = dx * q.e1[0] + dy * q.e1[1] + dz * q.e1[2]
            sub[k * 2 + 1] = dx * q.e2[0] + dy * q.e2[1] + dz * q.e2[2]
        }
        return clipArea(sub, n, q.uv, q.count, sc)
    }

    private fun mapCorners(p: RoomPlane, c: Float, s: Float, tx: Float, ty: Float, tz: Float, out: FloatArray) {
        for (k in 0 until p.count) {
            val x = p.corners[k * 3]
            val y = p.corners[k * 3 + 1]
            val z = p.corners[k * 3 + 2]
            out[k * 3] = c * x + s * z + tx
            out[k * 3 + 1] = y + ty
            out[k * 3 + 2] = -s * x + c * z + tz
        }
    }

    /**
     * How well the detected surfaces fit saved ones under this placement. A detected plane counts with the
     * part of it that lies on saved surfaces: saved wall pieces that are coplanar all count together, so a
     * wall ARCore saved in fragments (or now sees larger than during the scan) still matches. A plane that
     * only partly lies on saved surfaces scores less than one that is fully covered.
     */
    private fun score(
        lv: List<RoomPlane>, lh: List<RoomPlane>, sv: List<RoomPlane>, sh: List<RoomPlane>,
        c: Float, s: Float, tx: Float, ty: Float, tz: Float, sc: Scratch,
    ): Float {
        var total = 0f
        for (p in lv) {
            val nx = c * p.normal[0] + s * p.normal[2]
            val nz = -s * p.normal[0] + c * p.normal[2]
            val cx = c * p.centroid[0] + s * p.centroid[2] + tx
            val cz = -s * p.centroid[0] + c * p.centroid[2] + tz
            var covered = 0f
            var span = 0f
            var mapped = false
            val m = sc.map(p.corners.size)
            for (q in sv) {
                if (abs(nx * q.normal[0] + nz * q.normal[2]) < COS_TOL) continue
                if (abs(q.normal[0] * (cx - q.centroid[0]) + q.normal[2] * (cz - q.centroid[2])) > OFFSET_TOL) continue
                if (!mapped) {
                    mapCorners(p, c, s, tx, ty, tz, m)
                    mapped = true
                }
                val o = overlap(m, p.count, q, sc)
                if (o > 0f) {
                    covered += o
                    span += q.area
                }
            }
            if (span > 0f) total += matchScore(p.area, covered, span)
        }
        if (lh.isEmpty() || sh.isEmpty()) return total
        // Horizontal planes: same height and overlapping footprint in plan view (x, z). The buffers are
        // allocated once per call, not once per plane pair: score() runs up to BUDGET times on the GL thread.
        for (qi in sh.indices) {
            val q = sh[qi]
            val cl = sc.clip(qi, q.count * 2)
            for (k in 0 until q.count) {
                cl[k * 2] = q.corners[k * 3] - q.centroid[0]
                cl[k * 2 + 1] = q.corners[k * 3 + 2] - q.centroid[2]
            }
        }
        val m = sc.map(lh.maxOf { it.corners.size })
        val sub = sc.sub(lh.maxOf { it.count } * 2)
        for (p in lh) {
            val py = p.centroid[1] + ty
            var covered = 0f
            var span = 0f
            var mapped = false
            for (qi in sh.indices) {
                val q = sh[qi]
                if (abs(py - q.centroid[1]) > OFFSET_TOL) continue
                if (!mapped) {
                    mapCorners(p, c, s, tx, ty, tz, m)
                    mapped = true
                }
                for (k in 0 until p.count) {
                    sub[k * 2] = m[k * 3] - q.centroid[0]
                    sub[k * 2 + 1] = m[k * 3 + 2] - q.centroid[2]
                }
                val o = clipArea(sub, p.count, sc.clip(qi, q.count * 2), q.count, sc)
                if (o > 0f) {
                    covered += o
                    span += q.area
                }
            }
            if (span > 0f) total += matchScore(p.area, covered, span)
        }
        return total
    }

    /**
     * Score of one detected plane ([area]) against the saved surfaces it lies on ([covered] = overlapping area,
     * [span] = their total area). Zero when too little of it is matched; otherwise the covered part squared over
     * the plane's area, so a fully covered plane contributes its whole area and a half covered one about half.
     */
    private fun matchScore(area: Float, covered: Float, span: Float): Float {
        if (span <= 0f) return 0f
        val cov = min(covered, area)
        if (cov < max(MIN_OVERLAP, COVER * min(area, span))) return 0f
        return cov * cov / area
    }

    /** True if two detected walls in clearly different directions both fit onto different saved walls. */
    private fun hasWallCorner(
        lv: List<RoomPlane>, sv: List<RoomPlane>, c: Float, s: Float, tx: Float, ty: Float, tz: Float, sc: Scratch,
    ): Boolean {
        if (lv.isEmpty()) return false
        // Flat scratch buffer instead of a list of small arrays: 4 floats per hit (live index, saved index, nx, nz).
        val hits = sc.hits(lv.size * 4)
        var hn = 0
        val m = sc.map(lv.maxOf { it.corners.size })
        for (i in lv.indices) {
            val p = lv[i]
            val nx = c * p.normal[0] + s * p.normal[2]
            val nz = -s * p.normal[0] + c * p.normal[2]
            val cx = c * p.centroid[0] + s * p.centroid[2] + tx
            val cz = -s * p.centroid[0] + c * p.centroid[2] + tz
            var mapped = false
            var covered = 0f
            var span = 0f
            var best = 0f
            var dominant = -1
            for (j in sv.indices) {
                val q = sv[j]
                if (abs(nx * q.normal[0] + nz * q.normal[2]) < COS_TOL) continue
                if (abs(q.normal[0] * (cx - q.centroid[0]) + q.normal[2] * (cz - q.centroid[2])) > OFFSET_TOL) continue
                if (!mapped) {
                    mapCorners(p, c, s, tx, ty, tz, m)
                    mapped = true
                }
                val o = overlap(m, p.count, q, sc)
                if (o > 0f) {
                    covered += o
                    span += q.area
                    if (o > best) { best = o; dominant = j }
                }
            }
            // A wall only counts as fitted if it really matches (matchScore is 0 when too little of it is covered).
            if (dominant >= 0 && matchScore(p.area, covered, span) > 0f) {
                val o = hn * 4
                hits[o] = i.toFloat(); hits[o + 1] = dominant.toFloat(); hits[o + 2] = nx; hits[o + 3] = nz
                hn++
            }
        }
        for (a in 0 until hn) for (b in a + 1 until hn) {
            val oa = a * 4
            val ob = b * 4
            if (hits[oa] == hits[ob] || hits[oa + 1] == hits[ob + 1]) continue
            if (abs(hits[oa + 2] * hits[ob + 3] - hits[oa + 3] * hits[ob + 2]) > 0.2f) return true   // ≥ ~11.5° apart - relaxed from 14.5°
        }
        return false
    }

    /** The phone (live-world [camera]) must end up inside the saved room. */
    private fun insideRoom(
        sv: List<RoomPlane>, sh: List<RoomPlane>,
        c: Float, s: Float, tx: Float, ty: Float, tz: Float, camera: FloatArray, sc: Scratch,
    ): Boolean {
        val px = c * camera[0] + s * camera[2] + tx
        val py = camera[1] + ty
        val pz = -s * camera[0] + c * camera[2] + tz
        if (sh.isNotEmpty()) {
            val floor = sh.minOf { it.centroid[1] }
            val height = py - floor
            if (height < 0.2f || height > 2.7f) return false
            // ARCore's floor is often only a patch of the real floor, so standing beside it is fine: the patch
            // counts as enlarged by FLOOR_REACH metres.
            for (q in sh) if (q.centroid[1] <= floor + FLOOR_STEP && insideXZ(q, px, pz, -FLOOR_REACH, sc)) return true
            return false
        }
        // No floor saved: the phone should be at wall height and not far outside the walls.
        if (sv.isEmpty()) return true
        var meanY = 0f
        for (q in sv) meanY += q.centroid[1]
        meanY /= sv.size
        if (abs(py - meanY) > 2.0f) return false
        var nearest = Float.MAX_VALUE
        for (q in sv) {
            for (i in 0 until q.count) {
                val j = (i + 1) % q.count
                nearest = min(nearest, segDist(px, pz, q.corners[i * 3], q.corners[i * 3 + 2], q.corners[j * 3], q.corners[j * 3 + 2]))
            }
        }
        return nearest <= 6f
    }

    /** Point in the (x, z) footprint of [q]; [margin] is how far outside the polygon still counts (negative: shrink). */
    private fun insideXZ(q: RoomPlane, x: Float, z: Float, margin: Float, sc: Scratch): Boolean {
        val poly = sc.poly(q.count * 2)
        for (k in 0 until q.count) { poly[k * 2] = q.corners[k * 3]; poly[k * 2 + 1] = q.corners[k * 3 + 2] }
        val sgn = if (area2(poly, q.count) >= 0f) 1f else -1f
        for (i in 0 until q.count) {
            val j = (i + 1) % q.count
            val ex = poly[j * 2] - poly[i * 2]
            val ez = poly[j * 2 + 1] - poly[i * 2 + 1]
            val len = sqrt(ex * ex + ez * ez)
            if (len < 1e-6f) continue
            val d = (ex * (z - poly[i * 2 + 1]) - ez * (x - poly[i * 2])) / len * sgn
            if (d < margin) return false
        }
        return true
    }

    private fun segDist(px: Float, pz: Float, ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = bx - ax
        val dz = bz - az
        val l2 = dx * dx + dz * dz
        val t = if (l2 < 1e-9f) 0f else (((px - ax) * dx + (pz - az) * dz) / l2).coerceIn(0f, 1f)
        val qx = ax + dx * t
        val qz = az + dz * t
        return sqrt((px - qx) * (px - qx) + (pz - qz) * (pz - qz))
    }

    private fun wrap(a: Float): Float {
        var v = a % TWO_PI
        if (v > PI_F) v -= TWO_PI
        if (v <= -PI_F) v += TWO_PI
        return v
    }

    /** Distance between two angles modulo pi (parallelism). */
    private fun angleDistance(a: Float, b: Float): Float {
        var d = abs(a - b) % PI_F
        if (d > PI_F / 2f) d = PI_F - d
        return d
    }

    private fun area2(p: FloatArray, n: Int): Float {
        var s = 0f
        var j = n - 1
        for (i in 0 until n) {
            s += p[j * 2] * p[i * 2 + 1] - p[i * 2] * p[j * 2 + 1]
            j = i
        }
        return s
    }

    /** Area of the intersection of convex polygon [subject] (sn points, uv pairs) and [clip] (cn points). */
    private fun clipArea(subject: FloatArray, sn: Int, clip: FloatArray, cn: Int, sc: Scratch): Float {
        if (sn < 3 || cn < 3) return 0f
        val cap = (sn + cn + 2) * 2
        var a = sc.clipA(cap)
        var b = sc.clipB()
        subject.copyInto(a, 0, 0, sn * 2)
        var an = sn
        val winding = if (area2(clip, cn) >= 0f) 1f else -1f
        for (i in 0 until cn) {
            if (an == 0) return 0f
            val ax = clip[i * 2]
            val ay = clip[i * 2 + 1]
            val bx = clip[((i + 1) % cn) * 2]
            val by = clip[((i + 1) % cn) * 2 + 1]
            val ex = bx - ax
            val ey = by - ay
            var bn = 0
            var px = a[(an - 1) * 2]
            var py = a[(an - 1) * 2 + 1]
            var pd = (ex * (py - ay) - ey * (px - ax)) * winding
            for (k in 0 until an) {
                val qx = a[k * 2]
                val qy = a[k * 2 + 1]
                val qd = (ex * (qy - ay) - ey * (qx - ax)) * winding
                if (qd >= 0f) {
                    if (pd < 0f) {
                        val t = pd / (pd - qd)
                        b[bn * 2] = px + (qx - px) * t
                        b[bn * 2 + 1] = py + (qy - py) * t
                        bn++
                    }
                    b[bn * 2] = qx
                    b[bn * 2 + 1] = qy
                    bn++
                } else if (pd >= 0f) {
                    val t = pd / (pd - qd)
                    b[bn * 2] = px + (qx - px) * t
                    b[bn * 2 + 1] = py + (qy - py) * t
                    bn++
                }
                px = qx
                py = qy
                pd = qd
            }
            val tmp = a
            a = b
            b = tmp
            an = bn
        }
        return abs(area2(a, an)) * 0.5f
    }

    private const val PI_F = 3.14159265f
    private const val TWO_PI = 6.2831853f
}
