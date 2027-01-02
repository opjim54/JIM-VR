package com.jimvr.xr

import android.opengl.GLES30.*
import android.opengl.Matrix
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class VrGameMode {
    NONE,
    KOPA_KATANA,
    SPACE_BLASTER,
    SKY_FLIGHT,
    NEON_ARCHERY
}

/**
 * Genuine Stereo 3D OpenGL ES 3.0 VR Games Engine rendered directly inside the 360° VR world!
 * - Kopa Katana 3D: Real hand-tracked 3D gleaming metallic Katana slicing flying 3D glowing cubes
 *   into spinning halves + 3D spark bursts + 28 floating 3D sunset sky lanterns + combo x8!
 * - Space Blaster 3D: Hand-aimed 3D plasma cannon blasting incoming 3D asteroids & fighters in Deep Space!
 * - Sky Ring Flight 3D: High-speed 3D flight threading glowing golden 3D octagonal rings!
 * - Neon Archery 3D: Hand-drawn 3D bow launching parabolic 3D energy arrows into moving bullseyes!
 */
class VrGames3D(private val audio: GameAudio) {
    private val prog = Program(Shaders.MESH_V, Shaders.MESH_F, bindNormal = true)
    private val cubeVbo: Int
    private val cubeVerts: Int
    private val octVbo: Int
    private val octVerts: Int
    private val prismVbo: Int
    private val prismVerts: Int

    var mode: VrGameMode = VrGameMode.NONE
        private set
    var score = 0
        private set
    var combo = 1
        private set
    var lives = 3
        private set
    var gameOver = false
        private set
    var statusBanner = ""
        private set

    // Live 3D hand / controller weapon pose in world space
    private val weaponPos = floatArrayOf(0.22f, -0.18f, -1.15f)
    private val weaponPrev = floatArrayOf(0.22f, -0.18f, -1.15f)
    private val weaponTip = floatArrayOf(0.22f, 0.45f, -1.55f)
    private val weaponVel = FloatArray(3)
    private var swingAngleZ = -18f
    private var swingPitchX = -22f
    private var fireCooldown = 0f
    private var drawCharge = 0f
    private var wasPinched = false
    private var spawnTimer = 0f
    private var gameTime = 0f

    // Reusable 3D matrices (zero per-frame allocations!)
    private val mModel = FloatArray(16)
    private val mTmp = FloatArray(16)

    // 3D Entities
    private class SliceTarget(
        var x: Float, var y: Float, var z: Float,
        var vx: Float, var vy: Float, var vz: Float,
        var rx: Float, var ry: Float, var vrx: Float, var vry: Float,
        var radius: Float,
        val isBomb: Boolean,
        val r: Float, val g: Float, val b: Float,
        var hp: Int = 1,
    )

    private class SlicedHalf(
        var x: Float, var y: Float, var z: Float,
        var vx: Float, var vy: Float, var vz: Float,
        var rx: Float, var ry: Float,
        var scale: Float, var life: Float,
        val r: Float, val g: Float, val b: Float,
    )

    private class Spark3D(
        var x: Float, var y: Float, var z: Float,
        var vx: Float, var vy: Float, var vz: Float,
        var life: Float, var size: Float,
        val r: Float, val g: Float, val b: Float,
    )

    private class SkyLantern(
        var x: Float, var y: Float, var z: Float,
        var speedY: Float, var phase: Float, var scale: Float,
    )

    private class Projectile3D(
        var x: Float, var y: Float, var z: Float,
        var vx: Float, var vy: Float, var vz: Float,
        var life: Float, val gravity: Float,
        val r: Float, val g: Float, val b: Float,
    )

    private class TrailPoint(var x: Float, var y: Float, var z: Float, var life: Float)

    private val targets = ArrayList<SliceTarget>(24)
    private val halves = ArrayList<SlicedHalf>(32)
    private val sparks = ArrayList<Spark3D>(128)
    private val lanterns = ArrayList<SkyLantern>(28)
    private val projectiles = ArrayList<Projectile3D>(32)
    private val slashTrail = ArrayList<TrailPoint>(24)

    init {
        val cData = buildUnitCube()
        cubeVbo = Gl.buffer(cData)
        cubeVerts = cData.size / 6

        val oData = buildOctahedron()
        octVbo = Gl.buffer(oData)
        octVerts = oData.size / 6

        val pData = buildWedge()
        prismVbo = Gl.buffer(pData)
        prismVerts = pData.size / 6

        initLanterns()
    }

    private fun initLanterns() {
        lanterns.clear()
        for (i in 0 until 28) {
            val ang = (i / 28f) * 2f * PI.toFloat() + Random.nextFloat() * 0.25f
            val dist = 4.2f + Random.nextFloat() * 7.5f
            lanterns.add(
                SkyLantern(
                    x = sin(ang) * dist,
                    y = -1.2f + Random.nextFloat() * 6.5f,
                    z = -cos(ang) * dist,
                    speedY = 0.22f + Random.nextFloat() * 0.28f,
                    phase = Random.nextFloat() * 6.28f,
                    scale = 0.14f + Random.nextFloat() * 0.14f,
                )
            )
        }
    }

    fun start(newMode: VrGameMode) {
        mode = newMode
        score = 0
        combo = 1
        lives = if (newMode == VrGameMode.NEON_ARCHERY) 12 else 3
        gameOver = false
        spawnTimer = 0.35f
        gameTime = 0f
        drawCharge = 0f
        wasPinched = false
        targets.clear()
        halves.clear()
        sparks.clear()
        projectiles.clear()
        slashTrail.clear()
        statusBanner = when (newMode) {
            VrGameMode.KOPA_KATANA -> "Swing your hand to slice 3D cubes! Dodge red bombs"
            VrGameMode.SPACE_BLASTER -> "Aim with hand & pinch/hold to blast 3D asteroids!"
            VrGameMode.SKY_FLIGHT -> "Steer with hand or head through golden 3D rings!"
            VrGameMode.NEON_ARCHERY -> "Aim, hold pinch to draw 3D bow, release to fire!"
            VrGameMode.NONE -> ""
        }
        if (newMode == VrGameMode.SKY_FLIGHT) {
            for (i in 0 until 5) {
                targets.add(
                    SliceTarget(
                        x = (Random.nextFloat() - 0.5f) * 1.9f,
                        y = (Random.nextFloat() - 0.45f) * 1.2f,
                        z = -7f - i * 4.2f,
                        vx = 0f, vy = 0f, vz = 4.6f,
                        rx = 0f, ry = 0f, vrx = 0f, vry = 40f,
                        radius = 0.62f, isBomb = false, r = 1f, g = 0.78f, b = 0.18f,
                    )
                )
            }
        } else if (newMode == VrGameMode.NEON_ARCHERY) {
            spawnArcheryTarget()
        }
    }

    fun stop() {
        mode = VrGameMode.NONE
        targets.clear()
        halves.clear()
        sparks.clear()
        projectiles.clear()
        slashTrail.clear()
    }

    /**
     * Updates 3D physics, real MediaPipe hand-tracked weapon pose, collisions, slicing & scoring.
     * [handTracked]: true when MediaPipe sees the user's real hand; [rayDir]: normalized 3D world aim ray
     * (follows tracked hand index/palm when hand is visible, or pointer/head ray in Single-Screen mode).
     */
    fun update(
        dt: Float,
        eye: FloatArray,
        headM: FloatArray,
        rayDir: FloatArray,
        handTracked: Boolean,
        handDepth: Float,
        pinchActive: Boolean,
        onFinished: (VrGameMode, Int) -> Unit,
    ) {
        if (mode == VrGameMode.NONE) return
        gameTime += dt

        // Update 3D weapon position cleanly from tracked hand (or pointer ray fallback)
        weaponPos.copyInto(weaponPrev)
        val reach = if (handTracked) (handDepth * 1.45f).coerceIn(0.65f, 1.55f) else 1.18f
        val targetX = eye[0] + rayDir[0] * reach
        val targetY = eye[1] + rayDir[1] * reach - 0.16f
        val targetZ = eye[2] + rayDir[2] * reach
        val smooth = 1f - kotlin.math.exp(-dt * (if (handTracked) 22f else 18f))
        weaponPos[0] += (targetX - weaponPos[0]) * smooth
        weaponPos[1] += (targetY - weaponPos[1]) * smooth
        weaponPos[2] += (targetZ - weaponPos[2]) * smooth

        val invDt = 1f / dt.coerceAtLeast(0.004f)
        weaponVel[0] = (weaponPos[0] - weaponPrev[0]) * invDt
        weaponVel[1] = (weaponPos[1] - weaponPrev[1]) * invDt
        weaponVel[2] = (weaponPos[2] - weaponPrev[2]) * invDt

        // Dynamic Katana tilt following swing direction
        val targetZRot = (-weaponVel[0] * 14f - 12f).coerceIn(-68f, 68f)
        val targetXPitch = (weaponVel[1] * 10f - 26f).coerceIn(-65f, 35f)
        swingAngleZ += (targetZRot - swingAngleZ) * (1f - kotlin.math.exp(-dt * 16f))
        swingPitchX += (targetXPitch - swingPitchX) * (1f - kotlin.math.exp(-dt * 16f))

        // Compute Katana blade tip in world space (0.95m blade extending forward-up from hilt)
        val radZ = Math.toRadians(swingAngleZ.toDouble())
        val radX = Math.toRadians(swingPitchX.toDouble())
        val bladeLen = 1.05f
        val bx = -sin(radZ).toFloat() * bladeLen
        val by = cos(radZ).toFloat() * cos(radX).toFloat() * bladeLen
        val bz = -cos(radZ).toFloat() * sin(-radX).toFloat() * bladeLen - 0.35f
        weaponTip[0] = weaponPos[0] + bx
        weaponTip[1] = weaponPos[1] + by
        weaponTip[2] = weaponPos[2] + bz

        // Update floating 3D sky lanterns in Kopa world
        if (mode == VrGameMode.KOPA_KATANA) {
            for (l in lanterns) {
                l.y += l.speedY * dt
                l.x += sin(gameTime * 0.6f + l.phase) * 0.08f * dt
                if (l.y > 5.8f) l.y = -1.6f
            }
        }

        // Update katana slash trail
        val speed = sqrt(weaponVel[0] * weaponVel[0] + weaponVel[1] * weaponVel[1] + weaponVel[2] * weaponVel[2])
        if (mode == VrGameMode.KOPA_KATANA && speed > 0.35f) {
            slashTrail.add(TrailPoint(weaponTip[0], weaponTip[1], weaponTip[2], 0.22f))
            if (slashTrail.size > 20) slashTrail.removeAt(0)
        }
        val trIt = slashTrail.iterator()
        while (trIt.hasNext()) {
            val tp = trIt.next()
            tp.life -= dt
            if (tp.life <= 0f) trIt.remove()
        }

        // Update sliced halves & sparks
        val hIt = halves.iterator()
        while (hIt.hasNext()) {
            val h = hIt.next()
            h.x += h.vx * dt; h.y += h.vy * dt; h.z += h.vz * dt
            h.vy -= 4.2f * dt
            h.rx += 260f * dt; h.ry += 210f * dt
            h.life -= dt
            if (h.life <= 0f) hIt.remove()
        }
        val sIt = sparks.iterator()
        while (sIt.hasNext()) {
            val sp = sIt.next()
            sp.x += sp.vx * dt; sp.y += sp.vy * dt; sp.z += sp.vz * dt
            sp.vy -= 2.8f * dt
            sp.life -= dt
            if (sp.life <= 0f) sIt.remove()
        }

        if (gameOver) return

        when (mode) {
            VrGameMode.KOPA_KATANA -> updateKopa(dt, eye, onFinished)
            VrGameMode.SPACE_BLASTER -> updateBlaster(dt, eye, rayDir, pinchActive, onFinished)
            VrGameMode.SKY_FLIGHT -> updateFlight(dt, eye, rayDir, onFinished)
            VrGameMode.NEON_ARCHERY -> updateArchery(dt, eye, rayDir, pinchActive, onFinished)
            VrGameMode.NONE -> Unit
        }
    }

    private fun updateKopa(dt: Float, eye: FloatArray, onFinished: (VrGameMode, Int) -> Unit) {
        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnTimer = (1.05f - (score / 12000f)).coerceIn(0.42f, 1.05f)
            val isBomb = Random.nextFloat() < 0.18f && score >= 150
            val sideX = (Random.nextFloat() - 0.5f) * 1.45f
            val palette = arrayOf(
                floatArrayOf(0.18f, 0.78f, 1.0f),  // Glowing Cyan Cube
                floatArrayOf(0.96f, 0.30f, 0.58f), // Luminous Crimson/Magenta Cube
                floatArrayOf(1.0f, 0.75f, 0.16f),  // Lantern Gold Cube
                floatArrayOf(0.18f, 0.92f, 0.56f), // Emerald Cube
            )
            val c = if (isBomb) floatArrayOf(0.88f, 0.12f, 0.12f) else palette[Random.nextInt(palette.size)]
            targets.add(
                SliceTarget(
                    x = eye[0] + sideX,
                    y = eye[1] - 1.35f,
                    z = eye[2] - (1.45f + Random.nextFloat() * 0.55f),
                    vx = -sideX * 0.42f + (Random.nextFloat() - 0.5f) * 0.25f,
                    vy = 3.15f + Random.nextFloat() * 0.55f,
                    vz = 0.08f,
                    rx = Random.nextFloat() * 360f,
                    ry = Random.nextFloat() * 360f,
                    vrx = 95f + Random.nextFloat() * 90f,
                    vry = 110f + Random.nextFloat() * 80f,
                    radius = if (isBomb) 0.18f else 0.22f,
                    isBomb = isBomb,
                    r = c[0], g = c[1], b = c[2],
                )
            )
        }

        val it = targets.iterator()
        while (it.hasNext()) {
            val t = it.next()
            t.x += t.vx * dt; t.y += t.vy * dt; t.z += t.vz * dt
            t.vy -= 2.45f * dt // smooth river arc gravity
            t.rx += t.vrx * dt; t.ry += t.vry * dt

            // Real 3D distance from Katana blade segment [weaponPos -> weaponTip] to cube center
            val dist = pointToSegmentDist(t.x, t.y, t.z, weaponPos[0], weaponPos[1], weaponPos[2], weaponTip[0], weaponTip[1], weaponTip[2])
            if (dist < t.radius + 0.18f) {
                it.remove()
                if (t.isBomb) {
                    lives--
                    combo = 1
                    spawnSparks(t.x, t.y, t.z, 26, 1.0f, 0.28f, 0.10f)
                    audio.play(GameAudio.Sfx.BOMB)
                    if (lives <= 0) {
                        gameOver = true
                        onFinished(mode, score)
                    }
                } else {
                    score += 100 * combo
                    combo = (combo + 1).coerceAtMost(8)
                    // Spawn TWO real 3D sliced cube halves flying apart!
                    halves.add(SlicedHalf(t.x - 0.06f, t.y, t.z, t.vx - 0.85f, t.vy + 0.45f, t.vz - 0.3f, t.rx, t.ry, t.radius * 1.15f, 0.95f, t.r, t.g, t.b))
                    halves.add(SlicedHalf(t.x + 0.06f, t.y, t.z, t.vx + 0.85f, t.vy + 0.35f, t.vz + 0.2f, t.rx + 40f, t.ry, t.radius * 1.15f, 0.95f, t.r, t.g, t.b))
                    spawnSparks(t.x, t.y, t.z, 18, t.r, t.g, t.b)
                    audio.play(if (combo >= 4) GameAudio.Sfx.COMBO else GameAudio.Sfx.SLICE, 0.92f + combo * 0.07f)
                }
                continue
            }
            if (t.y < eye[1] - 2.1f && t.vy < 0f) {
                it.remove()
                if (!t.isBomb) combo = 1
            }
        }
    }

    private fun updateBlaster(dt: Float, eye: FloatArray, rayDir: FloatArray, pinchActive: Boolean, onFinished: (VrGameMode, Int) -> Unit) {
        fireCooldown -= dt
        if ((pinchActive || fireCooldown <= -0.18f) && fireCooldown <= 0f) {
            fireCooldown = if (pinchActive) 0.16f else 0.36f
            projectiles.add(
                Projectile3D(
                    x = weaponPos[0], y = weaponPos[1] + 0.05f, z = weaponPos[2] - 0.1f,
                    vx = rayDir[0] * 18f, vy = rayDir[1] * 18f, vz = rayDir[2] * 18f,
                    life = 1.6f, gravity = 0f, r = 0.22f, g = 0.90f, b = 1.0f,
                )
            )
            audio.play(GameAudio.Sfx.LASER, 0.95f + Random.nextFloat() * 0.2f)
        }
        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnTimer = (1.15f - score / 15000f).coerceIn(0.45f, 1.15f)
            val ang = (Random.nextFloat() - 0.5f) * 1.1f
            val dist = 11.5f
            val isElite = Random.nextFloat() < 0.28f
            targets.add(
                SliceTarget(
                    x = eye[0] + sin(ang) * dist,
                    y = eye[1] + (Random.nextFloat() - 0.35f) * 3.2f,
                    z = eye[2] - cos(ang) * dist,
                    vx = -sin(ang) * 2.5f,
                    vy = 0f,
                    vz = cos(ang) * (2.6f + Random.nextFloat() * 1.1f),
                    rx = 0f, ry = 0f, vrx = 70f, vry = 110f,
                    radius = if (isElite) 0.45f else 0.36f,
                    isBomb = false,
                    r = if (isElite) 1f else 0.62f,
                    g = if (isElite) 0.52f else 0.45f,
                    b = if (isElite) 0.18f else 1f,
                    hp = if (isElite) 2 else 1,
                )
            )
        }
        val pIt = projectiles.iterator()
        while (pIt.hasNext()) {
            val pr = pIt.next()
            pr.x += pr.vx * dt; pr.y += pr.vy * dt; pr.z += pr.vz * dt; pr.life -= dt
            var hitAny = false
            val tIt = targets.iterator()
            while (tIt.hasNext()) {
                val t = tIt.next()
                val d = sqrt((pr.x - t.x) * (pr.x - t.x) + (pr.y - t.y) * (pr.y - t.y) + (pr.z - t.z) * (pr.z - t.z))
                if (d < t.radius + 0.22f) {
                    hitAny = true
                    t.hp--
                    spawnSparks(t.x, t.y, t.z, 16, t.r, t.g, t.b)
                    if (t.hp <= 0) {
                        tIt.remove()
                        score += 120 * combo
                        combo = (combo + 1).coerceAtMost(8)
                        audio.play(GameAudio.Sfx.COMBO, 0.9f + combo * 0.06f)
                    } else {
                        audio.play(GameAudio.Sfx.SLICE)
                    }
                    break
                }
            }
            if (hitAny || pr.life <= 0f) pIt.remove()
        }
        val tIt = targets.iterator()
        while (tIt.hasNext()) {
            val t = tIt.next()
            t.x += t.vx * dt; t.y += t.vy * dt; t.z += t.vz * dt
            t.rx += t.vrx * dt; t.ry += t.vry * dt
            if (t.z > eye[2] - 0.7f) {
                tIt.remove(); lives--; combo = 1; audio.play(GameAudio.Sfx.BOMB)
                if (lives <= 0) { gameOver = true; onFinished(mode, score) }
            }
        }
    }

    private fun updateFlight(dt: Float, eye: FloatArray, rayDir: FloatArray, onFinished: (VrGameMode, Int) -> Unit) {
        val steerX = eye[0] + rayDir[0] * 1.4f
        val steerY = eye[1] + rayDir[1] * 1.4f
        for (t in targets) {
            t.z += (t.vz + score * 0.0005f) * dt
            t.ry += t.vry * dt
            if (t.z >= eye[2] - 0.55f) {
                val dist = hypot(t.x - steerX, t.y - steerY)
                if (dist < t.radius + 0.35f) {
                    score += 150 * combo
                    combo = (combo + 1).coerceAtMost(8)
                    spawnSparks(t.x, t.y, eye[2] - 1.2f, 20, 1.0f, 0.85f, 0.2f)
                    audio.play(GameAudio.Sfx.RING, 0.9f + combo * 0.08f)
                } else {
                    lives--; combo = 1
                    audio.play(GameAudio.Sfx.BOMB)
                    if (lives <= 0) { gameOver = true; onFinished(mode, score) }
                }
                t.x = eye[0] + (Random.nextFloat() - 0.5f) * 2.1f
                t.y = eye[1] + (Random.nextFloat() - 0.45f) * 1.3f
                t.z = eye[2] - 18.5f
            }
        }
    }

    private fun spawnArcheryTarget() {
        targets.clear()
        val depth = 4.2f + Random.nextFloat() * 3.2f
        targets.add(
            SliceTarget(
                x = (Random.nextFloat() - 0.5f) * 2.2f,
                y = 0.2f + (Random.nextFloat() - 0.5f) * 1.1f,
                z = -depth,
                vx = (if (Random.nextBoolean()) 1f else -1f) * (0.65f + Random.nextFloat() * 0.7f),
                vy = 0f, vz = 0f, rx = 0f, ry = 0f, vrx = 0f, vry = 0f,
                radius = 0.55f, isBomb = false, r = 0.95f, g = 0.24f, b = 0.24f,
            )
        )
    }

    private fun updateArchery(dt: Float, eye: FloatArray, rayDir: FloatArray, pinchActive: Boolean, onFinished: (VrGameMode, Int) -> Unit) {
        if (pinchActive) {
            drawCharge = (drawCharge + dt * 1.4f).coerceAtMost(1f)
            wasPinched = true
        } else if (wasPinched) {
            wasPinched = false
            val spd = 12f + drawCharge * 14f
            projectiles.add(
                Projectile3D(
                    x = weaponPos[0], y = weaponPos[1], z = weaponPos[2],
                    vx = rayDir[0] * spd, vy = rayDir[1] * spd + 0.6f, vz = rayDir[2] * spd,
                    life = 2.4f, gravity = 3.2f, r = 0.25f, g = 0.95f, b = 1.0f,
                )
            )
            drawCharge = 0f
            lives--
            audio.play(GameAudio.Sfx.ARROW)
        }
        for (t in targets) {
            t.x += t.vx * dt
            if (abs(t.x) > 2.4f) t.vx = -t.vx
        }
        val pIt = projectiles.iterator()
        while (pIt.hasNext()) {
            val pr = pIt.next()
            pr.x += pr.vx * dt; pr.y += pr.vy * dt; pr.z += pr.vz * dt
            pr.vy -= pr.gravity * dt; pr.life -= dt
            val target = targets.firstOrNull()
            if (target != null && abs(pr.z - target.z) < 0.45f) {
                val d = hypot(pr.x - target.x, pr.y - target.y)
                if (d < target.radius + 0.16f) {
                    val pts = when {
                        d < target.radius * 0.30f -> 300
                        d < target.radius * 0.65f -> 150
                        else -> 75
                    }
                    score += pts
                    spawnSparks(target.x, target.y, target.z, 24, 1.0f, 0.86f, 0.15f)
                    audio.play(GameAudio.Sfx.COMBO, if (pts == 300) 1.4f else 1.0f)
                    pIt.remove()
                    spawnArcheryTarget()
                    continue
                }
            }
            if (pr.life <= 0f) pIt.remove()
        }
        if (lives <= 0 && projectiles.isEmpty()) {
            gameOver = true
            onFinished(mode, score)
        }
    }

    private fun spawnSparks(x: Float, y: Float, z: Float, count: Int, r: Float, g: Float, b: Float) {
        for (i in 0 until count) {
            if (sparks.size >= 120) sparks.removeAt(0)
            sparks.add(
                Spark3D(
                    x, y, z,
                    vx = (Random.nextFloat() - 0.5f) * 3.8f,
                    vy = (Random.nextFloat() - 0.2f) * 3.4f,
                    vz = (Random.nextFloat() - 0.5f) * 3.2f,
                    life = 0.45f + Random.nextFloat() * 0.45f,
                    size = 0.025f + Random.nextFloat() * 0.03f,
                    r = r, g = g, b = b,
                )
            )
        }
    }

    /** Renders all active 3D game geometry with real stereo perspective, 16-bit depth testing & metallic lighting! */
    fun draw(viewProj: FloatArray, eye: FloatArray) {
        if (mode == VrGameMode.NONE) return
        glEnable(GL_DEPTH_TEST)
        glClear(GL_DEPTH_BUFFER_BIT)
        glEnable(GL_BLEND)
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)

        prog.use()
        glUniformMatrix4fv(prog["uViewProj"], 1, false, viewProj, 0)
        glUniform3fv(prog["uEye"], 1, eye, 0)

        // 1. Kopa 3D Floating Glowing Sky Lanterns
        if (mode == VrGameMode.KOPA_KATANA) {
            bindMesh(cubeVbo)
            for (l in lanterns) {
                val glow = 0.82f + 0.18f * sin(gameTime * 3.2f + l.phase)
                Matrix.setIdentityM(mModel, 0)
                Matrix.translateM(mModel, 0, l.x, l.y, l.z)
                Matrix.rotateM(mModel, 0, (gameTime * 15f + l.phase * 57f), 0f, 1f, 0f)
                Matrix.scaleM(mModel, 0, l.scale * 0.85f, l.scale * 1.35f, l.scale * 0.85f)
                drawBound(cubeVerts, 1.0f, 0.68f * glow, 0.22f, 0.92f, 0f, 0.90f)
            }
        }

        // 2. Active 3D Targets (Cubes, Bombs, Asteroids, Flight Rings, Bullseyes)
        when (mode) {
            VrGameMode.KOPA_KATANA -> {
                for (t in targets) {
                    Matrix.setIdentityM(mModel, 0)
                    Matrix.translateM(mModel, 0, t.x, t.y, t.z)
                    Matrix.rotateM(mModel, 0, t.rx, 1f, 0f, 0f)
                    Matrix.rotateM(mModel, 0, t.ry, 0f, 1f, 0f)
                    if (t.isBomb) {
                        bindMesh(octVbo)
                        Matrix.scaleM(mModel, 0, t.radius * 1.45f, t.radius * 1.45f, t.radius * 1.45f)
                        drawBound(octVerts, 0.92f, 0.12f, 0.14f, 1f, 0.6f, 0.45f)
                    } else {
                        bindMesh(cubeVbo)
                        Matrix.scaleM(mModel, 0, t.radius * 1.55f, t.radius * 1.55f, t.radius * 1.55f)
                        drawBound(cubeVerts, t.r, t.g, t.b, 1f, 0.35f, 0.25f)
                    }
                }
            }
            VrGameMode.SPACE_BLASTER -> {
                bindMesh(octVbo)
                for (t in targets) {
                    Matrix.setIdentityM(mModel, 0)
                    Matrix.translateM(mModel, 0, t.x, t.y, t.z)
                    Matrix.rotateM(mModel, 0, t.rx, 1f, 0f, 0f)
                    Matrix.rotateM(mModel, 0, t.ry, 0f, 1f, 0f)
                    Matrix.scaleM(mModel, 0, t.radius * 1.5f, t.radius * 1.5f, t.radius * 1.5f)
                    drawBound(octVerts, t.r, t.g, t.b, 1f, 0.65f, 0.22f)
                }
            }
            VrGameMode.SKY_FLIGHT -> {
                bindMesh(cubeVbo)
                for (t in targets) {
                    // Draw 8 golden 3D ring segments forming an octagonal aerial gate!
                    for (seg in 0 until 8) {
                        val a = seg * (PI.toFloat() / 4f) + Math.toRadians(t.ry.toDouble()).toFloat()
                        Matrix.setIdentityM(mModel, 0)
                        Matrix.translateM(mModel, 0, t.x + cos(a) * t.radius, t.y + sin(a) * t.radius, t.z)
                        Matrix.rotateM(mModel, 0, Math.toDegrees(a.toDouble()).toFloat(), 0f, 0f, 1f)
                        Matrix.scaleM(mModel, 0, 0.08f, t.radius * 0.84f, 0.12f)
                        drawBound(cubeVerts, 1.0f, 0.78f, 0.16f, 1f, 0.85f, 0.55f)
                    }
                }
            }
            VrGameMode.NEON_ARCHERY -> {
                bindMesh(cubeVbo)
                for (t in targets) {
                    // Concentric 3D bullseye target plates
                    val layers = arrayOf(
                        floatArrayOf(1.15f, 0.95f, 0.95f, 0.98f, 0f),
                        floatArrayOf(0.80f, 0.15f, 0.62f, 0.98f, 0.03f),
                        floatArrayOf(0.48f, 0.95f, 0.18f, 0.22f, 0.06f),
                        floatArrayOf(0.22f, 1.0f, 0.84f, 0.12f, 0.09f),
                    )
                    for (ly in layers) {
                        Matrix.setIdentityM(mModel, 0)
                        Matrix.translateM(mModel, 0, t.x, t.y, t.z + ly[4])
                        Matrix.scaleM(mModel, 0, t.radius * 2f * ly[0], t.radius * 2f * ly[0], 0.04f)
                        drawBound(cubeVerts, ly[1], ly[2], ly[3], 1f, 0.3f, 0.35f)
                    }
                }
            }
            VrGameMode.NONE -> Unit
        }

        // 3. Sliced Spinning 3D Halves & Glowing 3D Sparks
        bindMesh(prismVbo)
        for (h in halves) {
            Matrix.setIdentityM(mModel, 0)
            Matrix.translateM(mModel, 0, h.x, h.y, h.z)
            Matrix.rotateM(mModel, 0, h.rx, 1f, 0f, 0f)
            Matrix.rotateM(mModel, 0, h.ry, 0f, 1f, 0f)
            Matrix.scaleM(mModel, 0, h.scale, h.scale * 0.55f, h.scale)
            drawBound(prismVerts, h.r, h.g, h.b, h.life.coerceIn(0f, 1f), 0.4f, 0.35f)
        }
        bindMesh(cubeVbo)
        for (sp in sparks) {
            Matrix.setIdentityM(mModel, 0)
            Matrix.translateM(mModel, 0, sp.x, sp.y, sp.z)
            Matrix.scaleM(mModel, 0, sp.size, sp.size, sp.size)
            drawBound(cubeVerts, sp.r, sp.g, sp.b, (sp.life * 1.6f).coerceIn(0f, 1f), 0.2f, 0.95f)
        }

        // 4. Projectiles (3D Lasers / 3D Arrows)
        for (pr in projectiles) {
            Matrix.setIdentityM(mModel, 0)
            Matrix.translateM(mModel, 0, pr.x, pr.y, pr.z)
            Matrix.scaleM(mModel, 0, 0.035f, 0.035f, 0.42f)
            drawBound(cubeVerts, pr.r, pr.g, pr.b, 1f, 0.5f, 0.95f)
        }

        // 5. Katana Glowing Slash Trail
        for (tp in slashTrail) {
            Matrix.setIdentityM(mModel, 0)
            Matrix.translateM(mModel, 0, tp.x, tp.y, tp.z)
            val s = 0.045f * (tp.life / 0.22f)
            Matrix.scaleM(mModel, 0, s, s * 2.2f, s)
            drawBound(cubeVerts, 0.55f, 0.92f, 1.0f, (tp.life / 0.22f) * 0.72f, 0.2f, 0.95f)
        }

        // 6. Hand-Tracked 3D Weapon Model!
        drawHandWeapon()

        glDisable(GL_DEPTH_TEST)
        glDisableVertexAttribArray(1)
    }

    private fun drawHandWeapon() {
        when (mode) {
            VrGameMode.KOPA_KATANA -> {
                // REAL 3D Katana: Dark wrapped hilt + Gold Tsuba guard + gleaming curved forged steel blade!
                Matrix.setIdentityM(mTmp, 0)
                Matrix.translateM(mTmp, 0, weaponPos[0], weaponPos[1], weaponPos[2])
                Matrix.rotateM(mTmp, 0, swingAngleZ, 0f, 0f, 1f)
                Matrix.rotateM(mTmp, 0, swingPitchX, 1f, 0f, 0f)

                bindMesh(cubeVbo)
                // Wrapped dark Tsuka hilt
                Matrix.translateM(mModel, 0, mTmp, 0, 0f, -0.14f, 0f)
                Matrix.scaleM(mModel, 0, 0.042f, 0.28f, 0.048f)
                drawBound(cubeVerts, 0.14f, 0.12f, 0.16f, 1f, 0.2f, 0.05f)

                // Golden Tsuba circular handguard
                Matrix.translateM(mModel, 0, mTmp, 0, 0f, 0.01f, 0f)
                Matrix.scaleM(mModel, 0, 0.13f, 0.025f, 0.13f)
                drawBound(cubeVerts, 0.96f, 0.76f, 0.22f, 1f, 0.95f, 0.18f)

                // Lower Forged Steel Blade (gleaming chrome)
                Matrix.translateM(mModel, 0, mTmp, 0, 0f, 0.30f, -0.02f)
                Matrix.scaleM(mModel, 0, 0.036f, 0.56f, 0.068f)
                drawBound(cubeVerts, 0.90f, 0.95f, 1.0f, 1f, 0.98f, 0.28f)

                // Upper Tapered Curved Tip (Kissaki)
                bindMesh(prismVbo)
                Matrix.translateM(mModel, 0, mTmp, 0, 0f, 0.74f, -0.07f)
                Matrix.rotateM(mModel, 0, 8f, 1f, 0f, 0f)
                Matrix.scaleM(mModel, 0, 0.030f, 0.38f, 0.058f)
                drawBound(prismVerts, 0.96f, 0.98f, 1.0f, 1f, 1.0f, 0.42f)
            }
            VrGameMode.SPACE_BLASTER -> {
                bindMesh(cubeVbo)
                Matrix.setIdentityM(mModel, 0)
                Matrix.translateM(mModel, 0, weaponPos[0], weaponPos[1], weaponPos[2])
                Matrix.scaleM(mModel, 0, 0.11f, 0.09f, 0.38f)
                drawBound(cubeVerts, 0.20f, 0.35f, 0.62f, 1f, 0.85f, 0.20f)
                Matrix.setIdentityM(mModel, 0)
                Matrix.translateM(mModel, 0, weaponPos[0], weaponPos[1] + 0.04f, weaponPos[2] - 0.18f)
                Matrix.scaleM(mModel, 0, 0.045f, 0.045f, 0.22f)
                drawBound(cubeVerts, 0.22f, 0.92f, 1.0f, 1f, 0.5f, 0.92f)
            }
            VrGameMode.NEON_ARCHERY -> {
                bindMesh(cubeVbo)
                Matrix.setIdentityM(mModel, 0)
                Matrix.translateM(mModel, 0, weaponPos[0], weaponPos[1], weaponPos[2])
                Matrix.scaleM(mModel, 0, 0.04f, 0.68f, 0.05f)
                drawBound(cubeVerts, 0.96f, 0.72f, 0.24f, 1f, 0.7f, 0.35f)
                if (drawCharge > 0.05f) {
                    Matrix.setIdentityM(mModel, 0)
                    Matrix.translateM(mModel, 0, weaponPos[0], weaponPos[1], weaponPos[2] + drawCharge * 0.22f)
                    Matrix.scaleM(mModel, 0, 0.025f, 0.025f, 0.55f)
                    drawBound(cubeVerts, 0.28f, 0.96f, 1.0f, 1f, 0.4f, 0.95f)
                }
            }
            else -> Unit
        }
    }

    private fun bindMesh(vbo: Int) {
        glBindBuffer(GL_ARRAY_BUFFER, vbo)
        glEnableVertexAttribArray(0)
        glEnableVertexAttribArray(1)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 24, 0)
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 24, 12)
    }

    private fun drawBound(verts: Int, r: Float, g: Float, b: Float, a: Float, metallic: Float, emissive: Float) {
        glUniformMatrix4fv(prog["uModel"], 1, false, mModel, 0)
        glUniform4f(prog["uColor"], r, g, b, a)
        glUniform1f(prog["uMetallic"], metallic)
        glUniform1f(prog["uEmissive"], emissive)
        glDrawArrays(GL_TRIANGLES, 0, verts)
    }

    private fun pointToSegmentDist(px: Float, py: Float, pz: Float, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float): Float {
        val abx = bx - ax; val aby = by - ay; val abz = bz - az
        val apx = px - ax; val apy = py - ay; val apz = pz - az
        val len2 = (abx * abx + aby * aby + abz * abz).coerceAtLeast(1e-5f)
        val t = ((apx * abx + apy * aby + apz * abz) / len2).coerceIn(0f, 1f)
        val cx = ax + abx * t - px
        val cy = ay + aby * t - py
        val cz = az + abz * t - pz
        return sqrt(cx * cx + cy * cy + cz * cz)
    }

    // ---- Procedural 3D Lit Geometry (pos xyz + normal xyz per vertex) ----

    private fun buildUnitCube(): FloatArray {
        val out = ArrayList<Float>(36 * 6)
        fun quad(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, nx: Float, ny: Float, nz: Float) {
            fun v(x: Float, y: Float, z: Float) { out.add(x); out.add(y); out.add(z); out.add(nx); out.add(ny); out.add(nz) }
            v(ax, ay, az); v(bx, by, bz); v(cx, cy, cz); v(ax, ay, az); v(cx, cy, cz); v(dx, dy, dz)
        }
        val h = 0.5f
        quad(-h, -h, h, h, -h, h, h, h, h, -h, h, h, 0f, 0f, 1f)
        quad(h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0f, 0f, -1f)
        quad(-h, h, h, h, h, h, h, h, -h, -h, h, -h, 0f, 1f, 0f)
        quad(-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0f, -1f, 0f)
        quad(h, -h, h, h, -h, -h, h, h, -h, h, h, h, 1f, 0f, 0f)
        quad(-h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, -1f, 0f, 0f)
        return out.toFloatArray()
    }

    private fun buildOctahedron(): FloatArray {
        val out = ArrayList<Float>(24 * 6)
        fun tri(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float) {
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            nx /= l; ny /= l; nz /= l
            fun v(x: Float, y: Float, z: Float) { out.add(x); out.add(y); out.add(z); out.add(nx); out.add(ny); out.add(nz) }
            v(ax, ay, az); v(bx, by, bz); v(cx, cy, cz)
        }
        val r = 0.55f
        tri(0f, r, 0f, -r, 0f, 0f, 0f, 0f, r); tri(0f, r, 0f, 0f, 0f, r, r, 0f, 0f)
        tri(0f, r, 0f, r, 0f, 0f, 0f, 0f, -r); tri(0f, r, 0f, 0f, 0f, -r, -r, 0f, 0f)
        tri(0f, -r, 0f, 0f, 0f, r, -r, 0f, 0f); tri(0f, -r, 0f, r, 0f, 0f, 0f, 0f, r)
        tri(0f, -r, 0f, 0f, 0f, -r, r, 0f, 0f); tri(0f, -r, 0f, -r, 0f, 0f, 0f, 0f, -r)
        return out.toFloatArray()
    }

    private fun buildWedge(): FloatArray {
        val out = ArrayList<Float>(18 * 6)
        fun tri(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float) {
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            nx /= l; ny /= l; nz /= l
            fun v(x: Float, y: Float, z: Float) { out.add(x); out.add(y); out.add(z); out.add(nx); out.add(ny); out.add(nz) }
            v(ax, ay, az); v(bx, by, bz); v(cx, cy, cz)
        }
        val h = 0.5f
        tri(0f, h, 0f, -h, -h, h, h, -h, h)
        tri(0f, h, 0f, h, -h, h, h, -h, -h)
        tri(0f, h, 0f, h, -h, -h, -h, -h, -h)
        tri(0f, h, 0f, -h, -h, -h, -h, -h, h)
        tri(-h, -h, -h, h, -h, -h, h, -h, h)
        tri(-h, -h, -h, h, -h, h, -h, -h, h)
        return out.toFloatArray()
    }
}
