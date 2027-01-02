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

enum class VrGameMode {
    NONE,
    KOPA_KATANA,
    BOWLING_3D,
    ROLLER_COASTER,
    HORROR_ASYLUM,
    HORROR_MANSION,
    HORROR_FOREST,
    SPACE_BLASTER,
    SKY_FLIGHT,
    NEON_ARCHERY
}

/**
 * 8 distinct themed first-person Roller Coaster VR worlds with unique track geometry,
 * lighting/fog atmosphere, rail colors, props, and skybox environment!
 */
enum class CoasterWorld(
    val index: Int,
    val nameEn: String,
    val nameBn: String,
    val envId: String,
    val fogR: Float, val fogG: Float, val fogB: Float,
    val railR: Float, val railG: Float, val railB: Float,
    val lightR: Float, val lightG: Float, val lightB: Float,
    val heightAmp: Float,
    val dropFreq: Float,
    val propKind: Int, // 0=tree, 1=pillar/tower
) {
    MOUNTAIN(0, "Mountain Adventure", "পাহাড়ি অ্যাডভেঞ্চার", "mountain_valley", 0.45f, 0.62f, 0.85f, 0.92f, 0.22f, 0.18f, 1.0f, 0.96f, 0.90f, 14.5f, 3f, 0),
    SNOW(1, "Snow & Ice", "বরফ ও তুষার", "snow_forest", 0.72f, 0.82f, 0.94f, 0.18f, 0.68f, 0.96f, 0.92f, 0.96f, 1.0f, 16.0f, 3f, 0),
    JUNGLE(2, "Jungle Adventure", "জঙ্গল অ্যাডভেঞ্চার", "waterfall", 0.26f, 0.46f, 0.34f, 0.76f, 0.48f, 0.18f, 1.0f, 0.94f, 0.78f, 12.5f, 4f, 0),
    NEON_CITY(3, "Neon City", "নিয়ন শহর", "cyberpunk_city", 0.10f, 0.08f, 0.24f, 0.08f, 0.92f, 1.0f, 0.72f, 0.85f, 1.0f, 15.0f, 4f, 1),
    SPACE(4, "Space Coaster", "মহাকাশ কোস্টার", "deep_space", 0.02f, 0.03f, 0.10f, 0.62f, 0.42f, 1.0f, 0.82f, 0.88f, 1.0f, 18.5f, 5f, 1),
    OCEAN(5, "Ocean & Island", "সমুদ্র ও দ্বীপ", "tropical_island", 0.36f, 0.68f, 0.88f, 1.0f, 0.56f, 0.18f, 1.0f, 0.96f, 0.86f, 11.5f, 3f, 0),
    VOLCANO(6, "Volcano Adventure", "আগ্নেয়গিরি", "thunderstorm", 0.28f, 0.10f, 0.06f, 1.0f, 0.28f, 0.08f, 1.0f, 0.58f, 0.34f, 17.0f, 4f, 1),
    FANTASY(7, "Fantasy World", "ফ্যান্টাসি জগৎ", "aurora_borealis", 0.16f, 0.14f, 0.34f, 0.98f, 0.78f, 0.22f, 0.88f, 0.94f, 1.0f, 15.5f, 3f, 0);

    companion object {
        fun fromIndex(idx: Int): CoasterWorld = entries.getOrElse(idx) { MOUNTAIN }
    }
}

/**
 * JIM-VR v4.0 Next-Gen Stereo 3D OpenGL ES 3.0 Engine!
 * Implements ALL 10 GPU Optimizations + ALL 12 PBR/Lighting/Post-FX Shading Stages:
 * - Step 1: GPU Instancing (`glDrawElementsInstanced`) grouped by spatial sectors
 * - Step 2: Cached Directional Shadow Map FBO + cheap moving-object contact blob shadows
 * - Step 3: 3-Tier Level of Detail (`LOD0` full / `LOD1` ~25% / `LOD2` far proxy)
 * - Step 4: Half-Resolution Depth-Aware Volumetric Fog & Emissive Bloom (driven in VrActivity)
 * - Step 5: 6-Plane Bounding-Sphere Frustum Culling (objects + instanced sectors)
 * - Step 6: Hard-Edge-Safe Vertex Indexing & Deduplication
 * - Step 7: Shared-Shape PBR Material Variants
 * - Step 8: 16-bit GL_SHORT Position & 8-bit GL_BYTE Normal/Color Quantization with Chunking
 * - Step 9: Compact Delta+ZigZag Mesh Compression Codec (decode time & byte stats measured live)
 * - Step 10: Seeded Deterministic World Generation (`SeededRng` SplitMix64)
 */
class VrGames3D(private val audio: GameAudio, val perf: PerfStats) {
    private val pbrProg = Program(Shaders.PBR_MESH_V, Shaders.PBR_MESH_F, bindPbrInstanced = true)
    private val shadowProg = Program(Shaders.SHADOW_V, Shaders.SHADOW_F, bindPbrInstanced = true)
    private val shadowTarget = runCatching { ShadowTarget(512) }.getOrNull()
    private val culler = FrustumCuller()
    private val batcher = InstanceBatcher(256)

    // Indexed, Quantized, Codec-Compressed 3-LOD Shared GPU Mesh Library
    private val cubeMesh: GpuMesh
    private val wedgeMesh: GpuMesh
    private val octaMesh: GpuMesh
    private val pinLods: LodMeshSet
    private val sphereLods: LodMeshSet
    private val lanternLods: LodMeshSet
    private val treeLods: LodMeshSet
    private val pillarLods: LodMeshSet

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

    /** Live 3D camera ride offset (e.g. Roller Coaster cart riding along the 3D spline track!). */
    val cameraOffset = FloatArray(3)
    var speedLinesStrength = 0f
        private set

    // Live 3D hand / controller weapon pose in world space
    private val weaponPos = floatArrayOf(0.22f, -0.18f, -1.15f)
    private val weaponPrev = floatArrayOf(0.22f, -0.18f, -1.15f)
    private val weaponTip = floatArrayOf(0.22f, 0.45f, -1.55f)
    private val weaponVel = FloatArray(3)
    private var swingAngleZ = -12f
    private var swingPitchX = -22f
    private var fireCooldown = 0f
    private var drawCharge = 0f
    private var wasPinched = false
    private var spawnTimer = 0f
    private var gameTime = 0f

    // Player-facing horizontal arena basis locked on game start so EVERYTHING spawns directly ahead!
    private var arenaLocked = false
    private var arenaYawDeg = 0f
    private var fwdX = 0f
    private var fwdZ = -1f
    private var rightX = 1f
    private var rightZ = 0f
    private var rng = SeededRng(WORLD_SEED)

    // Cached shadow map state (Step 2)
    private var shadowDirty = true
    private val lastShadowCam = floatArrayOf(999f, 999f, 999f)
    private val lightVP = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val lightView = FloatArray(16)
    private val lightProj = FloatArray(16)
    private val dynShadows = FloatArray(16) // 4x vec4(cx, cz, radius, strength)

    // Reusable 3D matrices (zero per-frame allocations!)
    private val mModel = FloatArray(16)
    private val mTmp = FloatArray(16)
    private val lightDir = floatArrayOf(0.45f, 0.85f, 0.35f)
    private val flashDir = floatArrayOf(0f, 0f, -1f)

    // Static Instanced Spatial Sector Props (Step 1 + Step 3 + Step 5 + Step 10)
    private class StaticProp(
        val x: Float, val y: Float, val z: Float,
        val sx: Float, val sy: Float, val sz: Float,
        val rotY: Float,
        val kind: Int, // 0=tree, 1=pillar/lamp, 2=fence/rail, 3=lantern
        val mat: MaterialVariant,
    )

    private class PropSector(
        val cx: Float, val cy: Float, val cz: Float, val radius: Float,
        val props: ArrayList<StaticProp> = ArrayList(),
    )

    private val sectors = ArrayList<PropSector>(16)

    // Dynamic 3D Entities
    private class SliceTarget(
        var x: Float, var y: Float, var z: Float,
        var vx: Float, var vy: Float, var vz: Float,
        var rx: Float, var ry: Float, var vrx: Float, var vry: Float,
        var radius: Float,
        val isBomb: Boolean,
        val mat: MaterialVariant,
        var hp: Int = 1,
    )

    private class SlicedHalf(
        var x: Float, var y: Float, var z: Float,
        var vx: Float, var vy: Float, var vz: Float,
        var rx: Float, var ry: Float,
        var scale: Float, var life: Float,
        val mat: MaterialVariant,
    )

    private class Spark3D(
        var x: Float, var y: Float, var z: Float,
        var vx: Float, var vy: Float, var vz: Float,
        var life: Float, var size: Float,
        val mat: MaterialVariant,
    )

    private class SkyLantern(
        var x: Float, var y: Float, var z: Float,
        var speedY: Float, var phase: Float, var scale: Float,
    )

    private class Projectile3D(
        var x: Float, var y: Float, var z: Float,
        var vx: Float, var vy: Float, var vz: Float,
        var life: Float, val gravity: Float,
        val mat: MaterialVariant,
    )

    // 3D Bowling Pin & Ball Physics State
    private class BowlingPin(
        var x: Float, var y: Float, var z: Float,
        var vx: Float = 0f, var vy: Float = 0f, var vz: Float = 0f,
        var tiltX: Float = 0f, var tiltZ: Float = 0f,
        var vtX: Float = 0f, var vtZ: Float = 0f,
        var knocked: Boolean = false,
    )

    private val bowlingPins = ArrayList<BowlingPin>(10)
    private var ballThrown = false
    private val ballPos = FloatArray(3)
    private val ballVel = FloatArray(3)
    private var ballSpin = 0f
    private var ballResetTimer = 0f
    private var bowlingFrame = 1
    private var ballAimHold = false

    // 3D Roller Coaster Spline & Ride Controls State
    var coasterWorld: CoasterWorld = CoasterWorld.MOUNTAIN
    var coasterPaused: Boolean = false
    var coasterSpeedScale: Float = 1.0f
    private var coasterS = 0f
    private var coasterSpeed = 7.5f
    private var lastClackS = 0f
    private var lastWindTime = 0f
    private val coasterPts = ArrayList<FloatArray>(128) // (x, y, z, bankDeg)

    // 3D VR Horror Entity State
    private var horrorAngle = 2.6f
    private var horrorDist = 6.5f
    private var horrorHeartTimer = 0f
    private var horrorFlashTime = 0f
    private var horrorLookedAt = 0f

    private class TrailPoint(var x: Float, var y: Float, var z: Float, var life: Float)

    private val targets = ArrayList<SliceTarget>(24)
    private val halves = ArrayList<SlicedHalf>(32)
    private val sparks = ArrayList<Spark3D>(128)
    private val lanterns = ArrayList<SkyLantern>(36)
    private val projectiles = ArrayList<Projectile3D>(32)
    private val slashTrail = ArrayList<TrailPoint>(24)

    init {
        val meshes = ArrayList<GpuMesh>()
        fun reg(m: IndexedQuantizedMesh): GpuMesh = GpuMesh(m).also { g ->
            meshes.add(g)
            perf.totalRawVertices += m.rawVertexCount
            perf.totalIndexedVertices += m.indexedVertexCount
            perf.totalRawMeshBytes += m.rawUnquantizedBytes
            perf.totalQuantizedBytes += m.quantizedBytes
            perf.totalCompressedBytes += g.compressedBytes
            perf.totalMeshDecodeUs += g.decodeMicros
        }
        cubeMesh = reg(ProceduralMeshCatalog.buildCube())
        wedgeMesh = reg(ProceduralMeshCatalog.buildWedge())
        octaMesh = reg(ProceduralMeshCatalog.buildOctahedron())
        pinLods = LodMeshSet(
            reg(ProceduralMeshCatalog.buildBowlingPinLod(0)),
            reg(ProceduralMeshCatalog.buildBowlingPinLod(1)),
            reg(ProceduralMeshCatalog.buildBowlingPinLod(2)),
        )
        sphereLods = LodMeshSet(
            reg(ProceduralMeshCatalog.buildSphereLod(0)),
            reg(ProceduralMeshCatalog.buildSphereLod(1)),
            reg(ProceduralMeshCatalog.buildSphereLod(2)),
        )
        lanternLods = LodMeshSet(
            reg(ProceduralMeshCatalog.buildLanternLod(0)),
            reg(ProceduralMeshCatalog.buildLanternLod(1)),
            reg(ProceduralMeshCatalog.buildLanternLod(2)),
        )
        treeLods = LodMeshSet(
            reg(ProceduralMeshCatalog.buildTreeLod(0)),
            reg(ProceduralMeshCatalog.buildTreeLod(1)),
            reg(ProceduralMeshCatalog.buildTreeLod(2)),
        )
        pillarLods = LodMeshSet(
            reg(ProceduralMeshCatalog.buildPillarLod(0)),
            reg(ProceduralMeshCatalog.buildPillarLod(1)),
            reg(ProceduralMeshCatalog.buildPillarLod(2)),
        )
    }

    val isHorrorMode: Boolean
        get() = mode == VrGameMode.HORROR_ASYLUM || mode == VrGameMode.HORROR_MANSION || mode == VrGameMode.HORROR_FOREST

    fun currentFogColor(): FloatArray = when (mode) {
        VrGameMode.KOPA_KATANA -> floatArrayOf(0.14f, 0.08f, 0.22f)
        VrGameMode.BOWLING_3D -> floatArrayOf(0.08f, 0.07f, 0.16f)
        VrGameMode.ROLLER_COASTER -> floatArrayOf(coasterWorld.fogR, coasterWorld.fogG, coasterWorld.fogB)
        VrGameMode.HORROR_ASYLUM -> floatArrayOf(0.03f, 0.06f, 0.05f)
        VrGameMode.HORROR_MANSION -> floatArrayOf(0.05f, 0.05f, 0.09f)
        VrGameMode.HORROR_FOREST -> floatArrayOf(0.04f, 0.07f, 0.11f)
        VrGameMode.SPACE_BLASTER -> floatArrayOf(0.02f, 0.03f, 0.08f)
        else -> floatArrayOf(0.18f, 0.26f, 0.38f)
    }

    fun toggleCoasterPause(): Boolean {
        coasterPaused = !coasterPaused
        statusBanner = if (coasterPaused) "Coaster Paused — Look around 360°!" else "${coasterWorld.nameEn} Coaster — Riding!"
        return coasterPaused
    }

    fun restartCoaster() {
        coasterS = 0f
        coasterSpeed = 7.5f
        coasterPaused = false
        lastClackS = 0f
        statusBanner = "${coasterWorld.nameEn} Coaster — Restarted!"
    }

    fun currentFogStrength(): Float = when {
        isHorrorMode -> 0.85f
        mode == VrGameMode.ROLLER_COASTER -> 0.42f
        mode == VrGameMode.KOPA_KATANA -> 0.52f
        else -> 0.32f
    }

    fun start(newMode: VrGameMode) {
        mode = newMode
        score = 0
        combo = 1
        lives = if (newMode == VrGameMode.NEON_ARCHERY) 12 else if (newMode == VrGameMode.BOWLING_3D) 10 else 3
        gameOver = false
        spawnTimer = 0.05f
        gameTime = 0f
        drawCharge = 0f
        wasPinched = false
        arenaLocked = false
        shadowDirty = true
        cameraOffset[0] = 0f; cameraOffset[1] = 0f; cameraOffset[2] = 0f
        speedLinesStrength = 0f
        rng = SeededRng(WORLD_SEED xor (newMode.ordinal.toLong() * -0x61c8864680b583ebL))

        targets.clear()
        halves.clear()
        sparks.clear()
        projectiles.clear()
        slashTrail.clear()
        sectors.clear()
        lanterns.clear()
        bowlingPins.clear()
        coasterPts.clear()
        ballThrown = false
        ballAimHold = false
        bowlingFrame = 1
        coasterS = 0f
        coasterSpeed = 7.5f
        coasterPaused = false
        lastClackS = 0f
        lastWindTime = 0f
        horrorDist = 6.2f
        horrorAngle = 2.4f
        horrorLookedAt = 0f

        statusBanner = when (newMode) {
            VrGameMode.KOPA_KATANA -> "Beat-Cubes rush toward you! Swing your hand Katana to slice!"
            VrGameMode.BOWLING_3D -> "Aim & swipe / throw hand forward to bowl a 3D Strike!"
            VrGameMode.ROLLER_COASTER -> "${coasterWorld.nameEn} Coaster! Look around 360° while riding!"
            VrGameMode.HORROR_ASYLUM -> "Haunted Asylum — Shine your flashlight to spot what lurks behind you!"
            VrGameMode.HORROR_MANSION -> "Haunted Mansion — Lightning & shadows surround you 360°!"
            VrGameMode.HORROR_FOREST -> "Cursed Forest — Don't let the shadow figure reach you!"
            VrGameMode.SPACE_BLASTER -> "Aim with hand & pinch/hold to blast incoming 3D asteroids!"
            VrGameMode.SKY_FLIGHT -> "Steer through golden 3D octagonal rings!"
            VrGameMode.NEON_ARCHERY -> "Hold pinch to draw 3D bow, release to shoot bullseyes!"
            VrGameMode.NONE -> ""
        }
    }

    fun stop() {
        mode = VrGameMode.NONE
        cameraOffset[0] = 0f; cameraOffset[1] = 0f; cameraOffset[2] = 0f
        speedLinesStrength = 0f
        targets.clear(); halves.clear(); sparks.clear(); projectiles.clear(); slashTrail.clear()
        sectors.clear(); lanterns.clear(); bowlingPins.clear(); coasterPts.clear()
    }

    /** Seeded Deterministic 3D Arena Construction (Step 10 + Step 1 Sectors + Step 7 Material Variants). */
    private fun buildDeterministicArena(eye: FloatArray) {
        sectors.clear()
        lanterns.clear()

        fun addPropToSector(p: StaticProp) {
            val sx = kotlin.math.floor(p.x / 6f) * 6f + 3f
            val sz = kotlin.math.floor(p.z / 6f) * 6f + 3f
            var sec = sectors.firstOrNull { abs(it.cx - sx) < 0.5f && abs(it.cz - sz) < 0.5f }
            if (sec == null) {
                sec = PropSector(sx, eye[1], sz, 7.5f)
                sectors.add(sec)
            }
            sec.props.add(p)
        }

        when (mode) {
            VrGameMode.KOPA_KATANA -> {
                // 24 Neon Dojo Torii Pillars & Lamps lining the forward-rush Beat-Cube runway!
                val cyanMat = MaterialVariant(0.12f, 0.85f, 1.0f, 1f, 0.65f, 0.25f, 0.72f, 0.1f)
                val crimMat = MaterialVariant(1.0f, 0.18f, 0.42f, 1f, 0.65f, 0.25f, 0.72f, 0.1f)
                for (i in 0 until 12) {
                    val d = 2.4f + i * 2.2f
                    val m = if (i % 2 == 0) cyanMat else crimMat
                    for (side in floatArrayOf(-1.65f, 1.65f)) {
                        val wx = eye[0] + rightX * side + fwdX * d
                        val wz = eye[2] + rightZ * side + fwdZ * d
                        addPropToSector(StaticProp(wx, eye[1] - 1.35f, wz, 0.42f, 2.8f, 0.42f, arenaYawDeg, 1, m))
                    }
                }
                // 36 Seeded 3D Floating Fanush Sky Lanterns!
                for (i in 0 until 36) {
                    val ang = (i / 36f) * 2f * PI.toFloat() + rng.nextRange(-0.18f, 0.18f)
                    val dist = rng.nextRange(4.0f, 12.5f)
                    lanterns.add(
                        SkyLantern(
                            x = eye[0] + sin(ang) * dist,
                            y = eye[1] + rng.nextRange(-0.8f, 6.2f),
                            z = eye[2] - cos(ang) * dist,
                            speedY = rng.nextRange(0.20f, 0.46f),
                            phase = rng.nextRange(0f, 6.28f),
                            scale = rng.nextRange(0.22f, 0.40f),
                        )
                    )
                }
            }
            VrGameMode.BOWLING_3D -> {
                // Neon Cosmic Lane Side Lamps & Rail Posts (GPU instanced)
                val cyanLamp = MaterialVariant(0.15f, 0.88f, 1.0f, 1f, 0.5f, 0.22f, 0.85f, 0.2f)
                val magLamp = MaterialVariant(0.96f, 0.22f, 0.82f, 1f, 0.5f, 0.22f, 0.85f, 0.2f)
                for (i in 0 until 10) {
                    val d = 1.6f + i * 1.45f
                    val mat = if (i % 2 == 0) cyanLamp else magLamp
                    for (side in floatArrayOf(-1.12f, 1.12f)) {
                        val wx = eye[0] + rightX * side + fwdX * d
                        val wz = eye[2] + rightZ * side + fwdZ * d
                        addPropToSector(StaticProp(wx, eye[1] - 1.18f, wz, 0.18f, 0.95f, 0.18f, arenaYawDeg, 1, mat))
                    }
                }
                resetBowlingPins(eye)
            }
            VrGameMode.ROLLER_COASTER -> {
                // Build closed 3D Procedural Roller Coaster Spline tailored to the selected CoasterWorld!
                coasterPts.clear()
                val cw = coasterWorld
                val n = 120
                for (i in 0 until n) {
                    val u = (i.toFloat() / n) * 2f * PI.toFloat()
                    val lx = sin(u) * 26f + sin(2f * u) * 7.5f
                    val lz = (cos(u) - 1f) * 32f
                    val ly = 3.2f + (sin(u - 0.5f) * 0.5f + 0.5f) * cw.heightAmp + sin(cw.dropFreq * u) * 3.8f
                    val bank = (cos(u) * 22f + sin(2f * u) * 16f).coerceIn(-34f, 34f)
                    val wx = eye[0] + rightX * lx - fwdX * lz
                    val wz = eye[2] + rightZ * lx - fwdZ * lz
                    coasterPts.add(floatArrayOf(wx, eye[1] + ly, wz, bank))
                }
                // Instanced Steel Support Towers along coaster spline + 72 Seeded 3-LOD themed world props!
                val steelMat = if (cw == CoasterWorld.NEON_CITY || cw == CoasterWorld.SPACE) {
                    MaterialVariant(cw.railR * 0.8f, cw.railG * 0.8f, cw.railB * 0.9f, 1f, 0.85f, 0.22f, 0.45f, 0f)
                } else {
                    MaterialVariant(0.68f, 0.72f, 0.78f, 1f, 0.85f, 0.28f, 0.05f, 0f)
                }
                for (i in 0 until n step 4) {
                    val p = coasterPts[i]
                    val h = (p[1] - (eye[1] - 1.8f)).coerceAtLeast(1.5f)
                    addPropToSector(StaticProp(p[0], eye[1] - 1.8f, p[2], 0.45f, h, 0.45f, 0f, 1, steelMat))
                }
                val propVariants = when (cw) {
                    CoasterWorld.SNOW -> arrayOf(
                        MaterialVariant(0.88f, 0.95f, 1.0f, 1f, 0.05f, 0.75f, 0.06f, 0.4f),
                        MaterialVariant(0.76f, 0.88f, 0.98f, 1f, 0.1f, 0.70f, 0.04f, 0.35f),
                        MaterialVariant(0.95f, 0.98f, 1.0f, 1f, 0.05f, 0.82f, 0.08f, 0.45f),
                    )
                    CoasterWorld.NEON_CITY -> arrayOf(
                        MaterialVariant(0.12f, 0.88f, 1.0f, 1f, 0.75f, 0.22f, 0.72f, 0.1f),
                        MaterialVariant(0.96f, 0.20f, 0.72f, 1f, 0.75f, 0.22f, 0.72f, 0.1f),
                        MaterialVariant(0.55f, 0.30f, 1.0f, 1f, 0.75f, 0.25f, 0.65f, 0.1f),
                    )
                    CoasterWorld.SPACE -> arrayOf(
                        MaterialVariant(0.35f, 0.52f, 0.98f, 1f, 0.9f, 0.2f, 0.68f, 0.1f),
                        MaterialVariant(0.72f, 0.36f, 1.0f, 1f, 0.9f, 0.2f, 0.68f, 0.1f),
                        MaterialVariant(0.92f, 0.94f, 1.0f, 1f, 0.85f, 0.25f, 0.55f, 0.1f),
                    )
                    CoasterWorld.VOLCANO -> arrayOf(
                        MaterialVariant(0.26f, 0.18f, 0.16f, 1f, 0.15f, 0.92f, 0.12f, 0.1f),
                        MaterialVariant(0.98f, 0.32f, 0.08f, 1f, 0.3f, 0.45f, 0.82f, 0.35f),
                        MaterialVariant(0.45f, 0.18f, 0.12f, 1f, 0.2f, 0.80f, 0.38f, 0.2f),
                    )
                    CoasterWorld.FANTASY -> arrayOf(
                        MaterialVariant(0.22f, 0.92f, 0.74f, 1f, 0.1f, 0.65f, 0.35f, 0.55f),
                        MaterialVariant(0.88f, 0.48f, 1.0f, 1f, 0.1f, 0.65f, 0.38f, 0.55f),
                        MaterialVariant(1.0f, 0.82f, 0.28f, 1f, 0.2f, 0.55f, 0.42f, 0.55f),
                    )
                    else -> arrayOf(
                        MaterialVariant(0.85f, 1.0f, 0.85f, 1f, 0.05f, 0.82f, 0f, 0.45f),
                        MaterialVariant(0.70f, 0.92f, 0.72f, 1f, 0.05f, 0.85f, 0f, 0.40f),
                        MaterialVariant(0.95f, 0.98f, 0.82f, 1f, 0.05f, 0.80f, 0f, 0.50f),
                    )
                }
                val lampMat = MaterialVariant(1.0f, 0.82f, 0.40f, 1f, 0.7f, 0.3f, 0.65f, 0f)
                for (i in 0 until 72) {
                    val ang = rng.nextRange(0f, 6.283f)
                    val rad = rng.nextRange(12f, 52f)
                    val tx = eye[0] + cos(ang) * rad
                    val tz = eye[2] + fwdZ * 28f + sin(ang) * rad
                    val sc = rng.nextRange(1.6f, 3.4f)
                    val hMult = if (cw.propKind == 1) 3.4f else 1.4f
                    addPropToSector(StaticProp(tx, eye[1] - 1.8f, tz, sc * (if (cw.propKind == 1) 0.42f else 1f), sc * hMult, sc * (if (cw.propKind == 1) 0.42f else 1f), rng.nextRange(0f, 360f), cw.propKind, propVariants[i % 3]))
                    if (i % 4 == 0) {
                        addPropToSector(StaticProp(tx + 1.8f, eye[1] - 1.8f, tz, 0.25f, 2.2f, 0.25f, 0f, 1, lampMat))
                    }
                }
            }
            VrGameMode.HORROR_ASYLUM, VrGameMode.HORROR_MANSION, VrGameMode.HORROR_FOREST -> {
                // Seeded Spooky 3D Corridor Pillars / Dead Trees surrounding you 360°!
                val darkMat = if (mode == VrGameMode.HORROR_FOREST) {
                    MaterialVariant(0.32f, 0.36f, 0.34f, 1f, 0.05f, 0.92f, 0f, 0.08f)
                } else {
                    MaterialVariant(0.45f, 0.48f, 0.46f, 1f, 0.15f, 0.88f, 0f, 0f)
                }
                val kind = if (mode == VrGameMode.HORROR_FOREST) 0 else 1
                for (i in 0 until 24) {
                    val ang = (i / 24f) * 6.283f + rng.nextRange(-0.12f, 0.12f)
                    val dist = rng.nextRange(4.8f, 13.5f)
                    val sc = if (kind == 0) rng.nextRange(1.6f, 2.9f) else 0.55f
                    addPropToSector(
                        StaticProp(
                            eye[0] + cos(ang) * dist, eye[1] - 1.5f, eye[2] + sin(ang) * dist,
                            sc, if (kind == 0) sc * 1.7f else 3.8f, sc, rng.nextRange(0f, 360f), kind, darkMat
                        )
                    )
                }
            }
            VrGameMode.SKY_FLIGHT -> {
                for (i in 0 until 5) {
                    val sx = rng.nextRange(-0.9f, 0.9f)
                    val sy = rng.nextRange(-0.45f, 0.55f)
                    val d = 6.5f + i * 4.2f
                    targets.add(
                        SliceTarget(
                            x = eye[0] + rightX * sx + fwdX * d,
                            y = eye[1] + sy,
                            z = eye[2] + rightZ * sx + fwdZ * d,
                            vx = -fwdX * 4.8f, vy = 0f, vz = -fwdZ * 4.8f,
                            rx = 0f, ry = 0f, vrx = 0f, vry = 45f,
                            radius = 0.64f, isBomb = false,
                            mat = MaterialVariant(1f, 0.78f, 0.18f, 1f, 0.9f, 0.2f, 0.6f, 0f),
                        )
                    )
                }
            }
            VrGameMode.NEON_ARCHERY -> spawnArcheryTarget(eye)
            else -> Unit
        }
        shadowDirty = true
    }

    private fun resetBowlingPins(eye: FloatArray) {
        bowlingPins.clear()
        // Authentic 10-pin equilateral triangle rack at 10.5m down the glossy maple bowling lane!
        val rackDist = 10.2f
        val rowSpace = 0.36f
        val colSpace = 0.36f
        val laneY = eye[1] - 1.15f
        for (row in 0 until 4) {
            val d = rackDist + row * rowSpace
            for (c in 0..row) {
                val lat = (c - row * 0.5f) * colSpace
                bowlingPins.add(
                    BowlingPin(
                        x = eye[0] + rightX * lat + fwdX * d,
                        y = laneY,
                        z = eye[2] + rightZ * lat + fwdZ * d,
                    )
                )
            }
        }
        resetBowlingBall(eye)
    }

    private fun resetBowlingBall(eye: FloatArray) {
        ballThrown = false
        ballResetTimer = 0f
        ballPos[0] = eye[0] + fwdX * 1.15f
        ballPos[1] = eye[1] - 0.96f
        ballPos[2] = eye[2] + fwdZ * 1.15f
        ballVel[0] = 0f; ballVel[1] = 0f; ballVel[2] = 0f
    }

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

        // Update flashlight direction (follows tracked hand or head look ray cleanly!)
        flashDir[0] = rayDir[0]; flashDir[1] = rayDir[1]; flashDir[2] = rayDir[2]

        if (!arenaLocked) {
            arenaLocked = true
            val fx = -headM[8]
            val fz = -headM[10]
            val flen = hypot(fx, fz)
            if (flen > 1e-4f) {
                fwdX = fx / flen; fwdZ = fz / flen
            } else {
                fwdX = 0f; fwdZ = -1f
            }
            rightX = -fwdZ
            rightZ = fwdX
            arenaYawDeg = Math.toDegrees(atan2(-fwdX.toDouble(), -fwdZ.toDouble())).toFloat()
            buildDeterministicArena(eye)
        }

        // Update 3D hand-tracked weapon pose smoothly
        weaponPos.copyInto(weaponPrev)
        val reach = if (handTracked) (handDepth * 1.45f).coerceIn(0.65f, 1.45f) else 1.15f
        val targetX = eye[0] + rayDir[0] * reach
        val targetY = eye[1] + rayDir[1] * reach - 0.18f
        val targetZ = eye[2] + rayDir[2] * reach
        val smooth = 1f - kotlin.math.exp(-dt * (if (handTracked) 25f else 22f))
        weaponPos[0] += (targetX - weaponPos[0]) * smooth
        weaponPos[1] += (targetY - weaponPos[1]) * smooth
        weaponPos[2] += (targetZ - weaponPos[2]) * smooth

        val invDt = 1f / dt.coerceAtLeast(0.004f)
        weaponVel[0] = (weaponPos[0] - weaponPrev[0]) * invDt
        weaponVel[1] = (weaponPos[1] - weaponPrev[1]) * invDt
        weaponVel[2] = (weaponPos[2] - weaponPrev[2]) * invDt

        val lateralVel = weaponVel[0] * rightX + weaponVel[2] * rightZ
        val targetZRot = (-lateralVel * 19f - 8f).coerceIn(-75f, 75f)
        val targetXPitch = (weaponVel[1] * 12f - 22f).coerceIn(-65f, 35f)
        swingAngleZ += (targetZRot - swingAngleZ) * (1f - kotlin.math.exp(-dt * 18f))
        swingPitchX += (targetXPitch - swingPitchX) * (1f - kotlin.math.exp(-dt * 18f))

        val radZ = Math.toRadians(swingAngleZ.toDouble())
        val radX = Math.toRadians(swingPitchX.toDouble())
        val bladeLen = 1.12f
        val localX = -sin(radZ).toFloat() * bladeLen
        val localY = cos(radZ).toFloat() * cos(radX).toFloat() * bladeLen
        val localFwd = cos(radZ).toFloat() * sin(-radX).toFloat() * bladeLen + 0.35f
        weaponTip[0] = weaponPos[0] + rightX * localX + fwdX * localFwd
        weaponTip[1] = weaponPos[1] + localY
        weaponTip[2] = weaponPos[2] + rightZ * localX + fwdZ * localFwd

        // Animate Kopa sky lanterns & katana slash ribbon
        if (mode == VrGameMode.KOPA_KATANA) {
            for (l in lanterns) {
                l.y += l.speedY * dt
                l.x += sin(gameTime * 0.65f + l.phase) * 0.12f * dt
                if (l.y > eye[1] + 6.5f) l.y = eye[1] - 1.4f
            }
            val speed = sqrt(weaponVel[0] * weaponVel[0] + weaponVel[1] * weaponVel[1] + weaponVel[2] * weaponVel[2])
            if (speed > 0.32f) {
                slashTrail.add(TrailPoint(weaponTip[0], weaponTip[1], weaponTip[2], 0.24f))
                if (slashTrail.size > 22) slashTrail.removeAt(0)
            }
        }
        val trIt = slashTrail.iterator()
        while (trIt.hasNext()) { val tp = trIt.next(); tp.life -= dt; if (tp.life <= 0f) trIt.remove() }

        val hIt = halves.iterator()
        while (hIt.hasNext()) {
            val h = hIt.next()
            h.x += h.vx * dt; h.y += h.vy * dt; h.z += h.vz * dt
            h.vy -= 4.4f * dt; h.rx += 260f * dt; h.ry += 220f * dt; h.life -= dt
            if (h.life <= 0f) hIt.remove()
        }
        val sIt = sparks.iterator()
        while (sIt.hasNext()) {
            val sp = sIt.next()
            sp.x += sp.vx * dt; sp.y += sp.vy * dt; sp.z += sp.vz * dt
            sp.vy -= 2.8f * dt; sp.life -= dt
            if (sp.life <= 0f) sIt.remove()
        }

        if (gameOver) return

        when (mode) {
            VrGameMode.KOPA_KATANA -> updateKopaForwardRush(dt, eye, onFinished)
            VrGameMode.BOWLING_3D -> updateBowling(dt, eye, rayDir, pinchActive, onFinished)
            VrGameMode.ROLLER_COASTER -> updateCoaster(dt, eye)
            VrGameMode.HORROR_ASYLUM, VrGameMode.HORROR_MANSION, VrGameMode.HORROR_FOREST -> updateHorror(dt, eye, headM)
            VrGameMode.SPACE_BLASTER -> updateBlaster(dt, eye, rayDir, pinchActive, onFinished)
            VrGameMode.SKY_FLIGHT -> updateFlight(dt, eye, rayDir, onFinished)
            VrGameMode.NEON_ARCHERY -> updateArchery(dt, eye, rayDir, pinchActive, onFinished)
            VrGameMode.NONE -> Unit
        }
    }

    /**
     * UPGRADED KOPA KATANA 3D (Beat-Saber Forward-Rush Style!):
     * Vibrant glowing 3D Beat-Cubes rush straight TOWARD YOU down the neon dojo corridor from 13m -> 0.8m
     * so you see them approaching in deep 3D perspective and slice them cleanly with your hand Katana!
     */
    private fun updateKopaForwardRush(dt: Float, eye: FloatArray, onFinished: (VrGameMode, Int) -> Unit) {
        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnTimer = (0.85f - (score / 18000f)).coerceIn(0.38f, 0.85f)
            val isBomb = rng.nextFloat() < 0.14f && score >= 300
            val laneX = rng.nextRange(-0.78f, 0.78f)
            val laneY = rng.nextRange(-0.22f, 0.42f)
            val startDist = 12.8f
            val rushSpeed = (5.4f + score / 4500f).coerceIn(5.4f, 9.2f)
            val variants = arrayOf(
                MaterialVariant(0.12f, 0.82f, 1.0f, 1f, 0.55f, 0.20f, 0.65f, 0.35f), // Neon Cyan
                MaterialVariant(1.0f, 0.22f, 0.44f, 1f, 0.55f, 0.20f, 0.65f, 0.35f),  // Neon Crimson
                MaterialVariant(1.0f, 0.76f, 0.14f, 1f, 0.60f, 0.22f, 0.65f, 0.35f),  // Lantern Gold
                MaterialVariant(0.16f, 0.94f, 0.58f, 1f, 0.55f, 0.20f, 0.65f, 0.35f), // Neon Emerald
            )
            val mat = if (isBomb) MaterialVariant(0.95f, 0.08f, 0.10f, 1f, 0.8f, 0.25f, 0.85f, 0f)
            else variants[rng.nextInt(variants.size)]
            targets.add(
                SliceTarget(
                    x = eye[0] + rightX * laneX + fwdX * startDist,
                    y = eye[1] + laneY,
                    z = eye[2] + rightZ * laneX + fwdZ * startDist,
                    vx = -fwdX * rushSpeed,
                    vy = 0f,
                    vz = -fwdZ * rushSpeed,
                    rx = 0f, ry = arenaYawDeg, vrx = 42f, vry = 58f,
                    radius = if (isBomb) 0.20f else 0.25f,
                    isBomb = isBomb,
                    mat = mat,
                )
            )
        }

        // Update moving shadow slots (Step 2 cheap moving shadows!)
        for (i in 0 until 16) dynShadows[i] = 0f
        var shIdx = 0

        val it = targets.iterator()
        while (it.hasNext()) {
            val t = it.next()
            t.x += t.vx * dt; t.y += t.vy * dt; t.z += t.vz * dt
            t.rx += t.vrx * dt; t.ry += t.vry * dt
            if (shIdx < 4) {
                dynShadows[shIdx * 4] = t.x; dynShadows[shIdx * 4 + 1] = t.z
                dynShadows[shIdx * 4 + 2] = t.radius * 1.4f; dynShadows[shIdx * 4 + 3] = 0.55f
                shIdx++
            }
            val dist = pointToSegmentDist(t.x, t.y, t.z, weaponPos[0], weaponPos[1], weaponPos[2], weaponTip[0], weaponTip[1], weaponTip[2])
            if (dist < t.radius + 0.22f) {
                it.remove()
                if (t.isBomb) {
                    lives--; combo = 1
                    spawnSparks(t.x, t.y, t.z, 26, MaterialVariant(1f, 0.25f, 0.08f, 1f, 0.2f, 0.3f, 0.95f, 0f))
                    audio.play(GameAudio.Sfx.BOMB)
                    if (lives <= 0) { gameOver = true; onFinished(mode, score) }
                } else {
                    score += 100 * combo
                    combo = (combo + 1).coerceAtMost(8)
                    halves.add(SlicedHalf(t.x - rightX * 0.08f, t.y, t.z - rightZ * 0.08f, -rightX * 1.3f, 1.4f, -rightZ * 1.3f, t.rx, t.ry, t.radius * 1.15f, 0.95f, t.mat))
                    halves.add(SlicedHalf(t.x + rightX * 0.08f, t.y, t.z + rightZ * 0.08f, rightX * 1.3f, 1.2f, rightZ * 1.3f, t.rx + 45f, t.ry, t.radius * 1.15f, 0.95f, t.mat))
                    spawnSparks(t.x, t.y, t.z, 20, t.mat)
                    audio.play(if (combo >= 4) GameAudio.Sfx.COMBO else GameAudio.Sfx.SLICE, 0.92f + combo * 0.07f)
                }
                continue
            }
            val fwdDist = (t.x - eye[0]) * fwdX + (t.z - eye[2]) * fwdZ
            if (fwdDist < -0.6f) {
                it.remove()
                if (!t.isBomb) combo = 1
            }
        }
    }

    /**
     * REALISTIC 3D VR BOWLING ("Bowling Ball"!)
     * Hand-tracked aim & swing throw (or touch-drag & release in Single Screen!) down a reflective maple lane
     * into 10 real 3D pins with pin-to-pin knockdown chain physics & strike celebration sparks!
     */
    private fun updateBowling(dt: Float, eye: FloatArray, rayDir: FloatArray, pinchActive: Boolean, onFinished: (VrGameMode, Int) -> Unit) {
        for (i in 0 until 16) dynShadows[i] = 0f
        if (!ballThrown) {
            // Aim ball smoothly across the lane width using hand / touch ray
            val aimLat = ((rayDir[0] * rightX + rayDir[2] * rightZ) * 1.1f).coerceIn(-0.68f, 0.68f)
            ballPos[0] = eye[0] + rightX * aimLat + fwdX * 1.25f
            ballPos[1] = eye[1] - 0.96f
            ballPos[2] = eye[2] + rightZ * aimLat + fwdZ * 1.25f

            val forwardSwing = weaponVel[0] * fwdX + weaponVel[2] * fwdZ + weaponVel[1] * 0.55f
            if (pinchActive) {
                ballAimHold = true
            } else if (ballAimHold || forwardSwing > 1.85f) {
                ballAimHold = false
                ballThrown = true
                val spd = (8.8f + forwardSwing.coerceIn(0f, 5.5f)).coerceIn(8.8f, 14.5f)
                val latAim = (rayDir[0] * rightX + rayDir[2] * rightZ).coerceIn(-0.28f, 0.28f)
                ballVel[0] = fwdX * spd + rightX * latAim * 3.5f
                ballVel[1] = 0f
                ballVel[2] = fwdZ * spd + rightZ * latAim * 3.5f
                ballSpin = -latAim * 1.4f
                audio.play(GameAudio.Sfx.BOWLING_ROLL)
            }
        } else {
            // Roll ball with subtle hook curve down the oiled maple wood lane!
            ballVel[0] += rightX * ballSpin * dt
            ballVel[2] += rightZ * ballSpin * dt
            ballPos[0] += ballVel[0] * dt
            ballPos[2] += ballVel[2] * dt

            // Keep ball inside lane gutters
            val lat = (ballPos[0] - eye[0]) * rightX + (ballPos[2] - eye[2]) * rightZ
            if (abs(lat) > 0.92f) {
                ballSpin = 0f
                val clampLat = lat.coerceIn(-0.92f, 0.92f)
                val d = (ballPos[0] - eye[0]) * fwdX + (ballPos[2] - eye[2]) * fwdZ
                ballPos[0] = eye[0] + rightX * clampLat + fwdX * d
                ballPos[2] = eye[2] + rightZ * clampLat + fwdZ * d
            }

            // Ball -> Pin collision
            for (pin in bowlingPins) {
                val dx = pin.x - ballPos[0]; val dz = pin.z - ballPos[2]
                val dist = hypot(dx, dz)
                if (dist < 0.27f && !pin.knocked) {
                    pin.knocked = true
                    val nx = dx / dist.coerceAtLeast(0.01f); val nz = dz / dist.coerceAtLeast(0.01f)
                    pin.vx = nx * 4.2f + ballVel[0] * 0.45f
                    pin.vy = 1.6f
                    pin.vz = nz * 4.2f + ballVel[2] * 0.45f
                    pin.vtX = rng.nextRange(-320f, 320f)
                    pin.vtZ = rng.nextRange(-320f, 320f)
                    score += 100
                    audio.play(GameAudio.Sfx.PIN_STRIKE, rng.nextRange(0.92f, 1.15f))
                    spawnSparks(pin.x, pin.y + 0.25f, pin.z, 10, MaterialVariant(1f, 0.85f, 0.25f, 1f, 0.3f, 0.2f, 0.9f, 0f))
                }
            }

            // Pin -> Pin domino chain reaction!
            for (i in bowlingPins.indices) {
                val a = bowlingPins[i]
                if (!a.knocked) continue
                for (j in bowlingPins.indices) {
                    if (i == j) continue
                    val b = bowlingPins[j]
                    if (b.knocked) continue
                    val dx = b.x - a.x; val dz = b.z - a.z
                    val d = hypot(dx, dz)
                    if (d < 0.24f) {
                        b.knocked = true
                        b.vx = a.vx * 0.72f + (dx / d.coerceAtLeast(0.01f)) * 2.2f
                        b.vy = 1.1f
                        b.vz = a.vz * 0.72f + (dz / d.coerceAtLeast(0.01f)) * 2.2f
                        b.vtX = rng.nextRange(-260f, 260f)
                        b.vtZ = rng.nextRange(-260f, 260f)
                        score += 100
                        audio.play(GameAudio.Sfx.PIN_STRIKE, rng.nextRange(0.85f, 1.2f))
                    }
                }
            }

            val fwdDist = (ballPos[0] - eye[0]) * fwdX + (ballPos[2] - eye[2]) * fwdZ
            if (fwdDist > 12.8f) {
                ballResetTimer += dt
                if (ballResetTimer > 1.55f) {
                    val downCount = bowlingPins.count { it.knocked }
                    if (downCount == 10) {
                        score += 500 // STRIKE BONUS!
                        combo = (combo + 1).coerceAtMost(8)
                        statusBanner = "STRIKE!! +500 Bonus! Frame ${bowlingFrame + 1}"
                        audio.play(GameAudio.Sfx.COMBO, 1.25f)
                    } else {
                        combo = 1
                        statusBanner = "$downCount / 10 Pins! Swipe forward for next roll"
                    }
                    lives--
                    bowlingFrame++
                    if (lives <= 0) {
                        gameOver = true
                        onFinished(mode, score)
                    } else {
                        resetBowlingPins(eye)
                    }
                }
            }
        }

        // Update knocked pin rigid-body flight
        val laneY = eye[1] - 1.15f
        for (pin in bowlingPins) {
            if (!pin.knocked) continue
            pin.x += pin.vx * dt; pin.y += pin.vy * dt; pin.z += pin.vz * dt
            pin.vy -= 6.8f * dt
            if (pin.y < laneY) { pin.y = laneY; pin.vy *= -0.35f; pin.vx *= 0.88f; pin.vz *= 0.88f }
            pin.tiltX += pin.vtX * dt; pin.tiltZ += pin.vtZ * dt
        }

        // Ball dynamic contact shadow (Step 2!)
        dynShadows[0] = ballPos[0]; dynShadows[1] = ballPos[2]; dynShadows[2] = 0.28f; dynShadows[3] = 0.72f
    }

    /**
     * EXHILARATING 3D ALPINE ROLLER COASTER RIDE!
     * Physics gravity energy conservation: climbs steadily up towering lift hills, plunges down 68° drops
     * with soaring speed, aerodynamic wind lines & track clack audio while you look 360° freely!
     */
    private fun updateCoaster(dt: Float, eye: FloatArray) {
        if (coasterPts.size < 4) return
        val n = coasterPts.size
        val idx0 = ((coasterS.toInt() % n) + n) % n
        val idx1 = (idx0 + 1) % n
        val frac = coasterS - kotlin.math.floor(coasterS)
        val p0 = coasterPts[idx0]
        val p1 = coasterPts[idx1]
        val cx = p0[0] + (p1[0] - p0[0]) * frac
        val cy = p0[1] + (p1[1] - p0[1]) * frac
        val cz = p0[2] + (p1[2] - p0[2]) * frac

        // Conservation of mechanical energy: faster at bottom of drops, thrilling suspense on lift climb!
        val slope = (p1[1] - p0[1])
        val targetSpeed = ((10.5f - slope * 6.5f) * coasterSpeedScale.coerceIn(0.6f, 1.4f)).coerceIn(3.5f, 24.0f)
        if (!coasterPaused) {
            coasterSpeed += (targetSpeed - coasterSpeed) * (1f - kotlin.math.exp(-dt * 2.5f))
            coasterS += (coasterSpeed * dt) * 0.45f
        } else {
            coasterSpeed += (0f - coasterSpeed) * (1f - kotlin.math.exp(-dt * 5.0f))
        }

        cameraOffset[0] = cx - eye[0]
        cameraOffset[1] = (cy + 0.95f) - eye[1]
        cameraOffset[2] = cz - eye[2]
        speedLinesStrength = ((coasterSpeed - 9f) / 12f).coerceIn(0f, 1f)
        score = (coasterSpeed * 10f).toInt() // live km/h speedometer readout on HUD!
        combo = (coasterSpeed / 3f).toInt().coerceIn(1, 8)

        if (!coasterPaused && coasterS - lastClackS >= 2.2f) {
            lastClackS = coasterS
            audio.play(GameAudio.Sfx.COASTER_CLACK, 0.8f + speedLinesStrength * 0.55f)
        }
        if (!coasterPaused && speedLinesStrength > 0.25f && gameTime - lastWindTime > 0.48f) {
            lastWindTime = gameTime
            audio.play(GameAudio.Sfx.COASTER_WIND, 0.5f + speedLinesStrength * 0.8f)
        }
    }

    /**
     * SPINE-CHILLING 3D VR HORROR EXPERIENCE:
     * Move your phone 360° to shine your volumetric flashlight beam around the dark asylum/mansion/forest!
     * A dark shadowy apparition with glowing red eyes silently creeps closer behind you until you spot it!
     */
    private fun updateHorror(dt: Float, eye: FloatArray, headM: FloatArray) {
        horrorHeartTimer -= dt
        val interval = (horrorDist / 6.5f).coerceIn(0.42f, 1.35f)
        if (horrorHeartTimer <= 0f) {
            horrorHeartTimer = interval
            audio.play(GameAudio.Sfx.HORROR_HEART)
        }
        val ex = eye[0] + sin(horrorAngle) * horrorDist
        val ez = eye[2] - cos(horrorAngle) * horrorDist
        val lookX = -headM[8]; val lookZ = -headM[10]
        val toEx = sin(horrorAngle); val toEz = -cos(horrorAngle)
        val dotLook = lookX * toEx + lookZ * toEz

        if (dotLook > 0.82f) {
            // Player shined flashlight directly on the lurking 3D shadow figure!
            horrorLookedAt += dt
            if (horrorLookedAt > 0.45f) {
                score += 250
                combo = (combo + 1).coerceAtMost(8)
                audio.play(GameAudio.Sfx.HORROR_STING)
                spawnSparks(ex, eye[1] + 0.1f, ez, 22, MaterialVariant(0.95f, 0.12f, 0.12f, 1f, 0.2f, 0.3f, 1.0f, 0f))
                // Teleport behind player on the opposite side of the 360° room!
                horrorAngle += PI.toFloat() + rng.nextRange(-0.9f, 0.9f)
                horrorDist = rng.nextRange(6.0f, 9.5f)
                horrorLookedAt = 0f
                horrorFlashTime = 0.25f
            }
        } else {
            horrorLookedAt = 0f
            horrorDist = (horrorDist - dt * 0.52f).coerceAtLeast(1.8f)
            if (horrorDist <= 1.85f) {
                // Jump-scare sting when it reaches right behind you!
                audio.play(GameAudio.Sfx.HORROR_STING, 1.25f)
                horrorAngle += PI.toFloat()
                horrorDist = 7.5f
                combo = 1
            }
        }
        if (horrorFlashTime > 0f) horrorFlashTime -= dt
    }

    private fun updateBlaster(dt: Float, eye: FloatArray, rayDir: FloatArray, pinchActive: Boolean, onFinished: (VrGameMode, Int) -> Unit) {
        fireCooldown -= dt
        if ((pinchActive || fireCooldown <= -0.18f) && fireCooldown <= 0f) {
            fireCooldown = if (pinchActive) 0.16f else 0.36f
            projectiles.add(
                Projectile3D(
                    weaponPos[0], weaponPos[1] + 0.05f, weaponPos[2],
                    rayDir[0] * 18f, rayDir[1] * 18f, rayDir[2] * 18f,
                    1.6f, 0f, MaterialVariant(0.22f, 0.92f, 1.0f, 1f, 0.4f, 0.2f, 0.95f, 0f),
                )
            )
            audio.play(GameAudio.Sfx.LASER, rng.nextRange(0.95f, 1.15f))
        }
        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnTimer = (1.10f - score / 15000f).coerceIn(0.45f, 1.10f)
            val ang = rng.nextRange(-0.52f, 0.52f)
            val dist = 10.5f
            val isElite = rng.nextFloat() < 0.28f
            val lx = sin(ang) * dist; val lf = cos(ang) * dist
            val spd = rng.nextRange(2.6f, 3.8f)
            val mat = if (isElite) MaterialVariant(1f, 0.52f, 0.18f, 1f, 0.75f, 0.30f, 0.45f, 0f)
            else MaterialVariant(0.62f, 0.45f, 1f, 1f, 0.65f, 0.38f, 0.35f, 0f)
            targets.add(
                SliceTarget(
                    eye[0] + rightX * lx + fwdX * lf, eye[1] + rng.nextRange(-1.0f, 1.6f), eye[2] + rightZ * lx + fwdZ * lf,
                    (-rightX * sin(ang) - fwdX * cos(ang)) * spd, 0f, (-rightZ * sin(ang) - fwdZ * cos(ang)) * spd,
                    0f, 0f, 70f, 110f, if (isElite) 0.45f else 0.36f, false, mat, if (isElite) 2 else 1,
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
                if (d < t.radius + 0.24f) {
                    hitAny = true; t.hp--
                    spawnSparks(t.x, t.y, t.z, 16, t.mat)
                    if (t.hp <= 0) {
                        tIt.remove(); score += 120 * combo; combo = (combo + 1).coerceAtMost(8)
                        audio.play(GameAudio.Sfx.COMBO, 0.9f + combo * 0.06f)
                    } else audio.play(GameAudio.Sfx.SLICE)
                    break
                }
            }
            if (hitAny || pr.life <= 0f) pIt.remove()
        }
        val tIt = targets.iterator()
        while (tIt.hasNext()) {
            val t = tIt.next()
            t.x += t.vx * dt; t.y += t.vy * dt; t.z += t.vz * dt; t.rx += t.vrx * dt; t.ry += t.vry * dt
            val fwdDist = (t.x - eye[0]) * fwdX + (t.z - eye[2]) * fwdZ
            if (fwdDist < 0.7f) {
                tIt.remove(); lives--; combo = 1; audio.play(GameAudio.Sfx.BOMB)
                if (lives <= 0) { gameOver = true; onFinished(mode, score) }
            }
        }
    }

    private fun updateFlight(dt: Float, eye: FloatArray, rayDir: FloatArray, onFinished: (VrGameMode, Int) -> Unit) {
        val steerR = (rayDir[0] * rightX + rayDir[2] * rightZ) * 1.45f
        val steerY = eye[1] + rayDir[1] * 1.45f
        for (t in targets) {
            val spd = 4.6f + score * 0.0005f
            t.x -= fwdX * spd * dt; t.z -= fwdZ * spd * dt; t.ry += t.vry * dt
            val fwdDist = (t.x - eye[0]) * fwdX + (t.z - eye[2]) * fwdZ
            if (fwdDist <= 0.55f) {
                val ringR = (t.x - eye[0]) * rightX + (t.z - eye[2]) * rightZ
                if (hypot(ringR - steerR, t.y - steerY) < t.radius + 0.38f) {
                    score += 150 * combo; combo = (combo + 1).coerceAtMost(8)
                    spawnSparks(t.x, t.y, t.z, 18, t.mat); audio.play(GameAudio.Sfx.RING, 0.9f + combo * 0.08f)
                } else {
                    lives--; combo = 1; audio.play(GameAudio.Sfx.BOMB)
                    if (lives <= 0) { gameOver = true; onFinished(mode, score) }
                }
                val sx = rng.nextRange(-1.05f, 1.05f)
                t.x = eye[0] + rightX * sx + fwdX * 18.5f
                t.y = eye[1] + rng.nextRange(-0.55f, 0.65f)
                t.z = eye[2] + rightZ * sx + fwdZ * 18.5f
            }
        }
    }

    private fun spawnArcheryTarget(eye: FloatArray) {
        targets.clear()
        val depth = rng.nextRange(4.2f, 7.2f)
        val sx = rng.nextRange(-1.0f, 1.0f)
        val speed = (if (rng.nextFloat() < 0.5f) 1f else -1f) * rng.nextRange(0.65f, 1.35f)
        targets.add(
            SliceTarget(
                eye[0] + rightX * sx + fwdX * depth, eye[1] + rng.nextRange(-0.35f, 0.65f), eye[2] + rightZ * sx + fwdZ * depth,
                rightX * speed, 0f, rightZ * speed, 0f, 0f, 0f, 0f, 0.55f, false,
                MaterialVariant(0.95f, 0.24f, 0.24f, 1f, 0.2f, 0.4f, 0.35f, 0f),
            )
        )
    }

    private fun updateArchery(dt: Float, eye: FloatArray, rayDir: FloatArray, pinchActive: Boolean, onFinished: (VrGameMode, Int) -> Unit) {
        if (pinchActive) {
            drawCharge = (drawCharge + dt * 1.4f).coerceAtMost(1f); wasPinched = true
        } else if (wasPinched) {
            wasPinched = false
            val spd = 12f + drawCharge * 14f
            projectiles.add(
                Projectile3D(
                    weaponPos[0], weaponPos[1], weaponPos[2],
                    rayDir[0] * spd, rayDir[1] * spd + 0.6f, rayDir[2] * spd,
                    2.4f, 3.2f, MaterialVariant(0.25f, 0.96f, 1.0f, 1f, 0.3f, 0.2f, 0.95f, 0f),
                )
            )
            drawCharge = 0f; lives--; audio.play(GameAudio.Sfx.ARROW)
        }
        for (t in targets) {
            t.x += t.vx * dt; t.z += t.vz * dt
            val lat = (t.x - eye[0]) * rightX + (t.z - eye[2]) * rightZ
            if (abs(lat) > 2.4f) { t.vx = -t.vx; t.vz = -t.vz }
        }
        val pIt = projectiles.iterator()
        while (pIt.hasNext()) {
            val pr = pIt.next()
            pr.x += pr.vx * dt; pr.y += pr.vy * dt; pr.z += pr.vz * dt; pr.vy -= pr.gravity * dt; pr.life -= dt
            val target = targets.firstOrNull()
            if (target != null) {
                val d = sqrt((pr.x - target.x) * (pr.x - target.x) + (pr.y - target.y) * (pr.y - target.y) + (pr.z - target.z) * (pr.z - target.z))
                if (d < target.radius + 0.22f) {
                    val pts = when { d < target.radius * 0.35f -> 300; d < target.radius * 0.70f -> 150; else -> 75 }
                    score += pts; spawnSparks(target.x, target.y, target.z, 22, MaterialVariant(1f, 0.86f, 0.15f, 1f, 0.3f, 0.2f, 0.95f, 0f))
                    audio.play(GameAudio.Sfx.COMBO, if (pts == 300) 1.4f else 1.0f)
                    pIt.remove(); spawnArcheryTarget(eye); continue
                }
            }
            if (pr.life <= 0f) pIt.remove()
        }
        if (lives <= 0 && projectiles.isEmpty()) { gameOver = true; onFinished(mode, score) }
    }

    private fun spawnSparks(x: Float, y: Float, z: Float, count: Int, mat: MaterialVariant) {
        for (i in 0 until count) {
            if (sparks.size >= 120) sparks.removeAt(0)
            sparks.add(
                Spark3D(
                    x, y, z,
                    rng.nextRange(-2.2f, 2.2f), rng.nextRange(-0.4f, 2.8f), rng.nextRange(-2.2f, 2.2f),
                    rng.nextRange(0.40f, 0.85f), rng.nextRange(0.025f, 0.055f), mat,
                )
            )
        }
    }

    /**
     * Step 2 — Shadow Map Caching:
     * Renders static world props to the directional shadow map ONLY when camera moved > 1.8m (or on arena init)!
     * Notice shadow pass intentionally uses light frustum (NOT camera frustum) so shadows from off-screen objects stay!
     */
    fun updateCachedShadowMap(eye: FloatArray) {
        if (mode == VrGameMode.NONE || shadowTarget == null) return
        val cx = eye[0] + cameraOffset[0]; val cy = eye[1] + cameraOffset[1]; val cz = eye[2] + cameraOffset[2]
        val moveDist = sqrt((cx - lastShadowCam[0]).let { it * it } + (cy - lastShadowCam[1]).let { it * it } + (cz - lastShadowCam[2]).let { it * it })
        if (perf.optShadowCache && !shadowDirty && moveDist < 1.8f) {
            perf.shadowCacheHits++
            return
        }
        shadowDirty = false
        perf.shadowCacheRebakes++
        lastShadowCam[0] = cx; lastShadowCam[1] = cy; lastShadowCam[2] = cz

        Matrix.orthoM(lightProj, 0, -18f, 18f, -18f, 18f, 1f, 48f)
        Matrix.setLookAtM(
            lightView, 0,
            cx + lightDir[0] * 18f, cy + lightDir[1] * 18f, cz + lightDir[2] * 18f,
            cx, cy, cz, 0f, 1f, 0f,
        )
        Matrix.multiplyMM(lightVP, 0, lightProj, 0, lightView, 0)

        shadowTarget.bind()
        glEnable(GL_DEPTH_TEST)
        glClear(GL_DEPTH_BUFFER_BIT)
        shadowProg.use()
        glUniformMatrix4fv(shadowProg["uLightVP"], 1, false, lightVP, 0)
        glUniform1i(shadowProg["uInstanced"], 1)

        // Render all static instanced pillars & trees into cached shadow map (never culled by camera frustum!)
        batcher.clear()
        for (sec in sectors) {
            for (p in sec.props) {
                if (p.kind == 1) {
                    buildPropMatrix(p, mModel)
                    batcher.push(mModel, p.mat)
                }
            }
        }
        batcher.flush(pillarLods.lod1, shadowProg)

        batcher.clear()
        for (sec in sectors) {
            for (p in sec.props) {
                if (p.kind == 0) {
                    buildPropMatrix(p, mModel)
                    batcher.push(mModel, p.mat)
                }
            }
        }
        batcher.flush(treeLods.lod1, shadowProg)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }

    private fun buildPropMatrix(p: StaticProp, out: FloatArray) {
        Matrix.setIdentityM(out, 0)
        Matrix.translateM(out, 0, p.x, p.y, p.z)
        if (p.rotY != 0f) Matrix.rotateM(out, 0, p.rotY, 0f, 1f, 0f)
        Matrix.scaleM(out, 0, p.sx, p.sy, p.sz)
    }

    /**
     * Renders the complete 3D PBR world using ALL 10 optimizations + ALL 12 shading techniques!
     */
    fun draw(viewProj: FloatArray, eye: FloatArray) {
        if (mode == VrGameMode.NONE) return
        val camX = eye[0] + cameraOffset[0]; val camY = eye[1] + cameraOffset[1]; val camZ = eye[2] + cameraOffset[2]
        culler.extract(viewProj)

        glEnable(GL_DEPTH_TEST)
        glClear(GL_DEPTH_BUFFER_BIT)
        glEnable(GL_BLEND)
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)

        pbrProg.use()
        glUniformMatrix4fv(pbrProg["uViewProj"], 1, false, viewProj, 0)
        glUniformMatrix4fv(pbrProg["uLightVP"], 1, false, lightVP, 0)
        glUniform3f(pbrProg["uEye"], camX, camY, camZ)
        glUniform3fv(pbrProg["uLightDir"], 1, lightDir, 0)
        val lightCol = when {
            isHorrorMode -> floatArrayOf(0.32f, 0.38f, 0.55f)
            mode == VrGameMode.ROLLER_COASTER -> floatArrayOf(coasterWorld.lightR, coasterWorld.lightG, coasterWorld.lightB)
            else -> floatArrayOf(1.0f, 0.96f, 0.90f)
        }
        glUniform3fv(pbrProg["uLightCol"], 1, lightCol, 0)
        val fogCol = currentFogColor()
        glUniform3fv(pbrProg["uFogCol"], 1, fogCol, 0)
        glUniform1f(pbrProg["uFogDensity"], if (isHorrorMode) 0.085f else if (mode == VrGameMode.ROLLER_COASTER) 0.014f else 0.024f)
        glUniform1f(pbrProg["uTime"], gameTime)
        glUniform3fv(pbrProg["uFlashDir"], 1, flashDir, 0)
        glUniform1f(pbrProg["uFlashStrength"], if (isHorrorMode) 1.0f else 0f)
        glUniform4fv(pbrProg["uDynShadow"], 4, dynShadows, 0)
        if (shadowTarget != null) {
            Gl.bind(2, shadowTarget.depthTex)
            glUniform1i(pbrProg["uShadowMap"], 2)
            glUniform1i(pbrProg["uShadowEnabled"], 1)
            glUniform1f(pbrProg["uShadowTexelSize"], 1f / shadowTarget.size.toFloat())
        } else {
            glUniform1i(pbrProg["uShadowEnabled"], 0)
            glUniform1f(pbrProg["uShadowTexelSize"], 1f / 512f)
        }

        // 1. Reflective Ground / Wood Bowling Lane / Neon Dojo Wet Floor / Coaster Track (Chunked Step 8 + Planar Reflections + Caustics!)
        glUniform1i(pbrProg["uInstanced"], 0)
        drawArenaFloorAndTrack(eye)

        // 2. Step 1 + Step 3 + Step 5: GPU-Instanced Spatial Sectors (Trees, Lamps, Pillars, Towers) with 3-Tier LOD & Frustum Culling!
        glUniform1i(pbrProg["uSurfaceMode"], 0)
        drawInstancedSectors(camX, camY, camZ)

        // 3. Kopa 36 Floating Glowing 3D Fanush Sky Lanterns (Instanced + 3-LOD + SSS Backlit Glow!)
        if (mode == VrGameMode.KOPA_KATANA && lanterns.isNotEmpty()) {
            drawInstancedLanterns(camX, camY, camZ)
        }

        // 4. Mode-Specific 3D Gameplay Entities (Beat-Cubes, 10 Bowling Pins + Ball, Horror Shadow Figure, Asteroids, Rings, Bullseyes)
        glUniform1i(pbrProg["uInstanced"], 0)
        glUniform1i(pbrProg["uSurfaceMode"], 0)
        drawGameplayEntities(eye, camX, camY, camZ)

        // 5. Sliced 3D Halves, GPU-Instanced 3D Sparks, Projectiles & Katana Slash Trail
        drawFxAndParticles(camX, camY, camZ)

        // 6. Hand-Tracked 3D Forged Katana / Blaster / Bow / Coaster Cart Frame
        glUniform1i(pbrProg["uInstanced"], 0)
        glUniform1i(pbrProg["uSurfaceMode"], 0)
        drawHandWeapon(eye)

        for (loc in 0..3) glDisableVertexAttribArray(loc)
        glBindBuffer(GL_ARRAY_BUFFER, 0)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, 0)
        glDisable(GL_DEPTH_TEST)
    }

    private fun drawSingleMesh(mesh: GpuMesh, model: FloatArray, mat: MaterialVariant, cx: Float, cy: Float, cz: Float, rad: Float) {
        if (perf.optFrustumCull && !culler.isSphereVisible(cx, cy, cz, rad)) {
            perf.culledCount++
            return
        }
        mesh.bindVertexAttribs(pbrProg)
        glUniformMatrix4fv(pbrProg["uModel"], 1, false, model, 0)
        glUniform4f(pbrProg["uColor"], mat.r, mat.g, mat.b, mat.a)
        glUniform4f(pbrProg["uMat"], mat.metallic, mat.roughness, mat.emissive, mat.sss)
        glDrawElements(GL_TRIANGLES, mesh.cpu.indexCount, GL_UNSIGNED_SHORT, 0)
        perf.drawCalls++
    }

    private fun drawArenaFloorAndTrack(eye: FloatArray) {
        when (mode) {
            VrGameMode.KOPA_KATANA -> {
                // Chunked wet reflective neon dojo bridge with planar reflections + animated water caustics (4m chunks!)
                glUniform1i(pbrProg["uSurfaceMode"], 2)
                val deckMat = MaterialVariant(0.10f, 0.12f, 0.18f, 0.92f, 0.35f, 0.16f, 0.08f, 0f)
                for (c in 0 until 6) {
                    val d = 2.0f + c * 3.8f
                    val px = eye[0] + fwdX * d; val py = eye[1] - 1.38f; val pz = eye[2] + fwdZ * d
                    Matrix.setIdentityM(mModel, 0)
                    Matrix.translateM(mModel, 0, px, py, pz)
                    Matrix.rotateM(mModel, 0, arenaYawDeg, 0f, 1f, 0f)
                    Matrix.scaleM(mModel, 0, 3.0f, 0.08f, 3.75f)
                    drawSingleMesh(cubeMesh, mModel, deckMat, px, py, pz, 2.5f)
                }
                // Glowing neon runway edge rails
                glUniform1i(pbrProg["uSurfaceMode"], 0)
                val railMat = MaterialVariant(0.14f, 0.86f, 1.0f, 1f, 0.5f, 0.18f, 0.92f, 0f)
                for (side in floatArrayOf(-1.52f, 1.52f)) {
                    for (c in 0 until 6) {
                        val d = 2.0f + c * 3.8f
                        val px = eye[0] + rightX * side + fwdX * d; val py = eye[1] - 1.32f; val pz = eye[2] + rightZ * side + fwdZ * d
                        Matrix.setIdentityM(mModel, 0)
                        Matrix.translateM(mModel, 0, px, py, pz)
                        Matrix.rotateM(mModel, 0, arenaYawDeg, 0f, 1f, 0f)
                        Matrix.scaleM(mModel, 0, 0.07f, 0.07f, 3.75f)
                        drawSingleMesh(cubeMesh, mModel, railMat, px, py, pz, 2.1f)
                    }
                }
            }
            VrGameMode.BOWLING_3D -> {
                // Glossy Maple Wood Bowling Lane (planar reflections + procedural wood grain + roughness!)
                glUniform1i(pbrProg["uSurfaceMode"], 1)
                val mapleMat = MaterialVariant(0.82f, 0.62f, 0.36f, 1f, 0.12f, 0.14f, 0.04f, 0f)
                for (c in 0 until 5) {
                    val d = 1.6f + c * 2.8f
                    val px = eye[0] + fwdX * d; val py = eye[1] - 1.20f; val pz = eye[2] + fwdZ * d
                    Matrix.setIdentityM(mModel, 0)
                    Matrix.translateM(mModel, 0, px, py, pz)
                    Matrix.rotateM(mModel, 0, arenaYawDeg, 0f, 1f, 0f)
                    Matrix.scaleM(mModel, 0, 1.85f, 0.10f, 2.78f)
                    drawSingleMesh(cubeMesh, mModel, mapleMat, px, py, pz, 2.2f)
                }
                // Dark polished gutters
                glUniform1i(pbrProg["uSurfaceMode"], 0)
                val gutterMat = MaterialVariant(0.12f, 0.13f, 0.18f, 1f, 0.6f, 0.25f, 0.05f, 0f)
                for (side in floatArrayOf(-1.04f, 1.04f)) {
                    for (c in 0 until 5) {
                        val d = 1.6f + c * 2.8f
                        val px = eye[0] + rightX * side + fwdX * d; val py = eye[1] - 1.24f; val pz = eye[2] + rightZ * side + fwdZ * d
                        Matrix.setIdentityM(mModel, 0)
                        Matrix.translateM(mModel, 0, px, py, pz)
                        Matrix.rotateM(mModel, 0, arenaYawDeg, 0f, 1f, 0f)
                        Matrix.scaleM(mModel, 0, 0.22f, 0.06f, 2.78f)
                        drawSingleMesh(cubeMesh, mModel, gutterMat, px, py, pz, 1.8f)
                    }
                }
            }
            VrGameMode.ROLLER_COASTER -> {
                // Chunked 3D Steel Roller Coaster Twin Rails + Cross-Ties rendered via GPU Instancing!
                glUniform1i(pbrProg["uInstanced"], 1)
                glUniform1i(pbrProg["uSurfaceMode"], 0)
                val railMat = MaterialVariant(coasterWorld.railR, coasterWorld.railG, coasterWorld.railB, 1f, 0.88f, 0.20f, 0.16f, 0f)
                val tieMat = MaterialVariant(0.28f, 0.32f, 0.38f, 1f, 0.72f, 0.38f, 0.02f, 0f)
                batcher.clear()
                val n = coasterPts.size
                for (i in 0 until n) {
                    val p0 = coasterPts[i]
                    val p1 = coasterPts[(i + 1) % n]
                    val mx = (p0[0] + p1[0]) * 0.5f; val my = (p0[1] + p1[1]) * 0.5f; val mz = (p0[2] + p1[2]) * 0.5f
                    if (perf.optFrustumCull && !culler.isSphereVisible(mx, my, mz, 3.5f)) {
                        perf.culledCount++; continue
                    }
                    val dx = p1[0] - p0[0]; val dy = p1[1] - p0[1]; val dz = p1[2] - p0[2]
                    val segLen = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f)
                    val yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                    val pitch = -Math.toDegrees(atan2(dy.toDouble(), hypot(dx, dz).toDouble())).toFloat()
                    Matrix.setIdentityM(mTmp, 0)
                    Matrix.translateM(mTmp, 0, mx, my, mz)
                    Matrix.rotateM(mTmp, 0, yaw, 0f, 1f, 0f)
                    Matrix.rotateM(mTmp, 0, pitch, 1f, 0f, 0f)
                    // Left & Right steel rails + cross tie
                    Matrix.translateM(mModel, 0, mTmp, 0, -0.45f, 0f, 0f); Matrix.scaleM(mModel, 0, 0.09f, 0.09f, segLen * 1.05f)
                    batcher.push(mModel, railMat)
                    Matrix.translateM(mModel, 0, mTmp, 0, 0.45f, 0f, 0f); Matrix.scaleM(mModel, 0, 0.09f, 0.09f, segLen * 1.05f)
                    batcher.push(mModel, railMat)
                    if (i % 2 == 0) {
                        Matrix.translateM(mModel, 0, mTmp, 0, 0f, -0.06f, 0f); Matrix.scaleM(mModel, 0, 1.05f, 0.07f, 0.16f)
                        batcher.push(mModel, tieMat)
                    }
                    if (batcher.count >= 240) {
                        perf.totalInstances += batcher.count; perf.instancedCalls++; perf.drawCalls++
                        batcher.flush(cubeMesh, pbrProg)
                    }
                }
                if (batcher.count > 0) {
                    perf.totalInstances += batcher.count; perf.instancedCalls++; perf.drawCalls++
                    batcher.flush(cubeMesh, pbrProg)
                }
                glUniform1i(pbrProg["uInstanced"], 0)
            }
            else -> Unit
        }
    }

    private fun drawInstancedSectors(camX: Float, camY: Float, camZ: Float) {
        if (sectors.isEmpty()) return
        // Draw Pillars/Lamps (kind 1) and Trees (kind 0) split cleanly by 3-Tier LOD (LOD0/LOD1/LOD2) via GPU Instancing!
        for (kind in intArrayOf(1, 0)) {
            val lodSet = if (kind == 1) pillarLods else treeLods
            for (lodTier in 0..2) {
                batcher.clear()
                for (sec in sectors) {
                    if (perf.optFrustumCull && !culler.isSphereVisible(sec.cx, sec.cy, sec.cz, sec.radius)) {
                        perf.culledCount++
                        continue
                    }
                    for (p in sec.props) {
                        if (p.kind != kind) continue
                        val dist = sqrt((p.x - camX).let { it * it } + (p.y - camY).let { it * it } + (p.z - camZ).let { it * it })
                        val (_, chosen) = lodSet.pick(dist, perf.optLod)
                        if (chosen != lodTier) continue
                        buildPropMatrix(p, mModel)
                        if (perf.optInstancing) {
                            batcher.push(mModel, p.mat)
                            if (batcher.count >= 250) {
                                flushLodBatch(lodSet, lodTier)
                            }
                        } else {
                            glUniform1i(pbrProg["uInstanced"], 0)
                            val m = when (lodTier) { 0 -> lodSet.lod0; 1 -> lodSet.lod1; else -> lodSet.lod2 }
                            drawSingleMesh(m, mModel, p.mat, p.x, p.y, p.z, maxOf(p.sx, p.sy))
                        }
                    }
                }
                if (perf.optInstancing && batcher.count > 0) {
                    flushLodBatch(lodSet, lodTier)
                }
            }
        }
    }

    private fun flushLodBatch(lodSet: LodMeshSet, tier: Int) {
        val mesh = when (tier) { 0 -> lodSet.lod0; 1 -> lodSet.lod1; else -> lodSet.lod2 }
        glUniform1i(pbrProg["uInstanced"], 1)
        when (tier) { 0 -> perf.lod0Draws += batcher.count; 1 -> perf.lod1Draws += batcher.count; else -> perf.lod2Draws += batcher.count }
        perf.totalInstances += batcher.count
        perf.instancedCalls++
        perf.drawCalls++
        batcher.flush(mesh, pbrProg)
    }

    private fun drawInstancedLanterns(camX: Float, camY: Float, camZ: Float) {
        for (tier in 0..2) {
            batcher.clear()
            for (l in lanterns) {
                if (perf.optFrustumCull && !culler.isSphereVisible(l.x, l.y, l.z, l.scale * 1.5f)) {
                    perf.culledCount++; continue
                }
                val dist = sqrt((l.x - camX).let { it * it } + (l.y - camY).let { it * it } + (l.z - camZ).let { it * it })
                val (_, chosen) = lanternLods.pick(dist, perf.optLod)
                if (chosen != tier) continue
                val glow = 0.85f + 0.15f * sin(gameTime * 3.2f + l.phase)
                Matrix.setIdentityM(mModel, 0)
                Matrix.translateM(mModel, 0, l.x, l.y, l.z)
                Matrix.rotateM(mModel, 0, gameTime * 16f + l.phase * 57f, 0f, 1f, 0f)
                Matrix.scaleM(mModel, 0, l.scale, l.scale * 1.35f, l.scale)
                // SSS warm backlit lantern material!
                val mat = MaterialVariant(1.0f, 0.72f * glow, 0.30f, 0.94f, 0.05f, 0.65f, 0.78f, 0.95f)
                batcher.push(mModel, mat)
            }
            if (batcher.count > 0) flushLodBatch(lanternLods, tier)
        }
    }

    private fun drawGameplayEntities(eye: FloatArray, camX: Float, camY: Float, camZ: Float) {
        when (mode) {
            VrGameMode.KOPA_KATANA -> {
                val coreMat = MaterialVariant(1f, 0.98f, 0.92f, 0.95f, 0.1f, 0.15f, 0.95f, 0.5f)
                for (t in targets) {
                    Matrix.setIdentityM(mTmp, 0)
                    Matrix.translateM(mTmp, 0, t.x, t.y, t.z)
                    Matrix.rotateM(mTmp, 0, t.rx, 1f, 0f, 0f)
                    Matrix.rotateM(mTmp, 0, t.ry, 0f, 1f, 0f)
                    if (t.isBomb) {
                        Matrix.scaleM(mModel, 0, mTmp, 0, t.radius * 1.6f, t.radius * 1.6f, t.radius * 1.6f)
                        drawSingleMesh(octaMesh, mModel, t.mat, t.x, t.y, t.z, t.radius * 1.5f)
                    } else {
                        Matrix.scaleM(mModel, 0, mTmp, 0, t.radius * 1.7f, t.radius * 1.7f, t.radius * 1.7f)
                        drawSingleMesh(cubeMesh, mModel, t.mat, t.x, t.y, t.z, t.radius * 1.6f)
                        // Bright inner directional Beat-Cube chevron core!
                        Matrix.scaleM(mModel, 0, mTmp, 0, t.radius * 1.76f, t.radius * 0.58f, t.radius * 0.58f)
                        drawSingleMesh(cubeMesh, mModel, coreMat, t.x, t.y, t.z, t.radius * 1.6f)
                    }
                }
            }
            VrGameMode.BOWLING_3D -> {
                // Draw 10 Real 3D Lathed Bowling Pins via GPU Instancing (shared LOD0/LOD1 mesh)!
                val pinMat = MaterialVariant(1f, 1f, 1f, 1f, 0.12f, 0.18f, 0.08f, 0.15f)
                batcher.clear()
                for (pin in bowlingPins) {
                    Matrix.setIdentityM(mModel, 0)
                    Matrix.translateM(mModel, 0, pin.x, pin.y, pin.z)
                    if (pin.knocked) {
                        Matrix.rotateM(mModel, 0, pin.tiltX, 1f, 0f, 0f)
                        Matrix.rotateM(mModel, 0, pin.tiltZ, 0f, 0f, 1f)
                    }
                    Matrix.scaleM(mModel, 0, 1.35f, 1.35f, 1.35f)
                    batcher.push(mModel, pinMat)
                }
                if (batcher.count > 0) flushLodBatch(pinLods, 0)
                // Draw Glossy Metallic Swirled 3D Bowling Ball!
                glUniform1i(pbrProg["uInstanced"], 0)
                val ballMat = MaterialVariant(0.16f, 0.55f, 1.0f, 1f, 0.78f, 0.10f, 0.22f, 0f)
                Matrix.setIdentityM(mModel, 0)
                Matrix.translateM(mModel, 0, ballPos[0], ballPos[1], ballPos[2])
                Matrix.rotateM(mModel, 0, gameTime * (if (ballThrown) 540f else 40f), 1f, 0f, 0f)
                Matrix.scaleM(mModel, 0, 0.34f, 0.34f, 0.34f)
                drawSingleMesh(sphereLods.lod0, mModel, ballMat, ballPos[0], ballPos[1], ballPos[2], 0.35f)
            }
            VrGameMode.HORROR_ASYLUM, VrGameMode.HORROR_MANSION, VrGameMode.HORROR_FOREST -> {
                // Terrifying Lurking 3D Shadow Figure with Glowing Crimson Eyes!
                val ex = eye[0] + sin(horrorAngle) * horrorDist
                val ez = eye[2] - cos(horrorAngle) * horrorDist
                val faceYaw = Math.toDegrees(atan2((eye[0] - ex).toDouble(), (eye[2] - ez).toDouble())).toFloat()
                val shadowMat = MaterialVariant(0.06f, 0.06f, 0.08f, 0.94f, 0.1f, 0.9f, 0.02f, 0f)
                val eyeGlow = MaterialVariant(1.0f, 0.06f, 0.08f, 1f, 0.2f, 0.1f, 1.0f, 0.4f)
                val sway = sin(gameTime * 2.4f) * 0.08f

                Matrix.setIdentityM(mTmp, 0)
                Matrix.translateM(mTmp, 0, ex, eye[1] - 0.55f, ez)
                Matrix.rotateM(mTmp, 0, faceYaw, 0f, 1f, 0f)
                // Tall gaunt cloak silhouette
                Matrix.scaleM(mModel, 0, mTmp, 0, 0.48f, 1.85f, 0.32f)
                drawSingleMesh(pillarLods.lod0, mModel, shadowMat, ex, eye[1], ez, 1.6f)
                // Head
                Matrix.translateM(mModel, 0, mTmp, 0, sway, 1.08f, 0f)
                Matrix.scaleM(mModel, 0, 0.34f, 0.42f, 0.34f)
                drawSingleMesh(sphereLods.lod1, mModel, shadowMat, ex, eye[1] + 0.5f, ez, 0.5f)
                // Twin piercing crimson eyes!
                for (exOff in floatArrayOf(-0.07f, 0.07f)) {
                    Matrix.translateM(mModel, 0, mTmp, 0, sway + exOff, 1.12f, 0.16f)
                    Matrix.scaleM(mModel, 0, 0.055f, 0.04f, 0.04f)
                    drawSingleMesh(sphereLods.lod2, mModel, eyeGlow, ex, eye[1] + 0.55f, ez, 0.3f)
                }
            }
            VrGameMode.SPACE_BLASTER -> {
                for (t in targets) {
                    Matrix.setIdentityM(mModel, 0)
                    Matrix.translateM(mModel, 0, t.x, t.y, t.z)
                    Matrix.rotateM(mModel, 0, t.rx, 1f, 0f, 0f)
                    Matrix.rotateM(mModel, 0, t.ry, 0f, 1f, 0f)
                    Matrix.scaleM(mModel, 0, t.radius * 1.55f, t.radius * 1.55f, t.radius * 1.55f)
                    drawSingleMesh(octaMesh, mModel, t.mat, t.x, t.y, t.z, t.radius * 1.5f)
                }
            }
            VrGameMode.SKY_FLIGHT -> {
                glUniform1i(pbrProg["uInstanced"], 1)
                batcher.clear()
                for (t in targets) {
                    Matrix.setIdentityM(mTmp, 0)
                    Matrix.translateM(mTmp, 0, t.x, t.y, t.z)
                    Matrix.rotateM(mTmp, 0, arenaYawDeg, 0f, 1f, 0f)
                    for (seg in 0 until 8) {
                        val a = seg * (PI.toFloat() / 4f) + Math.toRadians(t.ry.toDouble()).toFloat()
                        Matrix.translateM(mModel, 0, mTmp, 0, cos(a) * t.radius, sin(a) * t.radius, 0f)
                        Matrix.rotateM(mModel, 0, Math.toDegrees(a.toDouble()).toFloat(), 0f, 0f, 1f)
                        Matrix.scaleM(mModel, 0, 0.08f, t.radius * 0.84f, 0.12f)
                        batcher.push(mModel, t.mat)
                    }
                }
                if (batcher.count > 0) {
                    perf.totalInstances += batcher.count; perf.instancedCalls++; perf.drawCalls++
                    batcher.flush(cubeMesh, pbrProg)
                }
                glUniform1i(pbrProg["uInstanced"], 0)
            }
            VrGameMode.NEON_ARCHERY -> {
                val layers = arrayOf(
                    Triple(1.15f, MaterialVariant(0.95f, 0.95f, 0.98f, 1f, 0.2f, 0.4f, 0.25f, 0f), 0f),
                    Triple(0.80f, MaterialVariant(0.15f, 0.62f, 0.98f, 1f, 0.2f, 0.4f, 0.35f, 0f), 0.03f),
                    Triple(0.48f, MaterialVariant(0.95f, 0.18f, 0.22f, 1f, 0.2f, 0.4f, 0.45f, 0f), 0.06f),
                    Triple(0.22f, MaterialVariant(1.0f, 0.84f, 0.12f, 1f, 0.3f, 0.3f, 0.75f, 0f), 0.09f),
                )
                for (t in targets) {
                    Matrix.setIdentityM(mTmp, 0)
                    Matrix.translateM(mTmp, 0, t.x, t.y, t.z)
                    Matrix.rotateM(mTmp, 0, arenaYawDeg, 0f, 1f, 0f)
                    for ((sc, mat, zOff) in layers) {
                        Matrix.translateM(mModel, 0, mTmp, 0, 0f, 0f, zOff)
                        Matrix.scaleM(mModel, 0, t.radius * 2f * sc, t.radius * 2f * sc, 0.04f)
                        drawSingleMesh(cubeMesh, mModel, mat, t.x, t.y, t.z, t.radius * 1.4f)
                    }
                }
            }
            else -> Unit
        }
    }

    private fun drawFxAndParticles(camX: Float, camY: Float, camZ: Float) {
        if (halves.isNotEmpty()) {
            glUniform1i(pbrProg["uInstanced"], 1)
            batcher.clear()
            for (h in halves) {
                Matrix.setIdentityM(mModel, 0)
                Matrix.translateM(mModel, 0, h.x, h.y, h.z)
                Matrix.rotateM(mModel, 0, h.rx, 1f, 0f, 0f)
                Matrix.rotateM(mModel, 0, h.ry, 0f, 1f, 0f)
                Matrix.scaleM(mModel, 0, h.scale, h.scale * 0.55f, h.scale)
                batcher.push(mModel, h.mat.copy(a = h.life.coerceIn(0f, 1f)))
            }
            perf.totalInstances += batcher.count; perf.instancedCalls++; perf.drawCalls++
            batcher.flush(wedgeMesh, pbrProg)
        }
        if (sparks.isNotEmpty() || projectiles.isNotEmpty() || slashTrail.isNotEmpty()) {
            glUniform1i(pbrProg["uInstanced"], 1)
            batcher.clear()
            for (sp in sparks) {
                Matrix.setIdentityM(mModel, 0)
                Matrix.translateM(mModel, 0, sp.x, sp.y, sp.z)
                Matrix.scaleM(mModel, 0, sp.size, sp.size, sp.size)
                batcher.push(mModel, sp.mat.copy(a = (sp.life * 1.6f).coerceIn(0f, 1f), emissive = 0.95f))
            }
            for (pr in projectiles) {
                Matrix.setIdentityM(mModel, 0)
                Matrix.translateM(mModel, 0, pr.x, pr.y, pr.z)
                Matrix.scaleM(mModel, 0, 0.04f, 0.04f, 0.44f)
                batcher.push(mModel, pr.mat)
            }
            for (tp in slashTrail) {
                Matrix.setIdentityM(mModel, 0)
                Matrix.translateM(mModel, 0, tp.x, tp.y, tp.z)
                val s = 0.055f * (tp.life / 0.24f)
                Matrix.scaleM(mModel, 0, s, s * 2.4f, s)
                batcher.push(mModel, MaterialVariant(0.45f, 0.95f, 1.0f, (tp.life / 0.24f) * 0.78f, 0.2f, 0.1f, 1.0f, 0f))
            }
            if (batcher.count > 0) {
                perf.totalInstances += batcher.count; perf.instancedCalls++; perf.drawCalls++
                batcher.flush(cubeMesh, pbrProg)
            }
        }
    }

    private fun drawHandWeapon(eye: FloatArray) {
        when (mode) {
            VrGameMode.KOPA_KATANA -> {
                Matrix.setIdentityM(mTmp, 0)
                Matrix.translateM(mTmp, 0, weaponPos[0], weaponPos[1], weaponPos[2])
                Matrix.rotateM(mTmp, 0, arenaYawDeg, 0f, 1f, 0f)
                Matrix.rotateM(mTmp, 0, swingAngleZ, 0f, 0f, 1f)
                Matrix.rotateM(mTmp, 0, swingPitchX, 1f, 0f, 0f)

                val hiltMat = MaterialVariant(0.14f, 0.12f, 0.18f, 1f, 0.25f, 0.65f, 0.02f, 0f)
                val goldMat = MaterialVariant(0.98f, 0.76f, 0.22f, 1f, 0.95f, 0.18f, 0.20f, 0f)
                val steelMat = MaterialVariant(0.90f, 0.95f, 1.0f, 1f, 0.98f, 0.08f, 0.32f, 0f)
                val edgeMat = MaterialVariant(0.55f, 0.94f, 1.0f, 1f, 1.0f, 0.05f, 0.78f, 0f)

                Matrix.translateM(mModel, 0, mTmp, 0, 0f, -0.14f, 0f); Matrix.scaleM(mModel, 0, 0.044f, 0.28f, 0.050f)
                drawSingleMesh(cubeMesh, mModel, hiltMat, weaponPos[0], weaponPos[1], weaponPos[2], 1.5f)
                Matrix.translateM(mModel, 0, mTmp, 0, 0f, 0.01f, 0f); Matrix.scaleM(mModel, 0, 0.14f, 0.026f, 0.14f)
                drawSingleMesh(cubeMesh, mModel, goldMat, weaponPos[0], weaponPos[1], weaponPos[2], 1.5f)
                Matrix.translateM(mModel, 0, mTmp, 0, 0f, 0.32f, -0.02f); Matrix.scaleM(mModel, 0, 0.036f, 0.58f, 0.068f)
                drawSingleMesh(cubeMesh, mModel, steelMat, weaponPos[0], weaponPos[1], weaponPos[2], 1.5f)
                Matrix.translateM(mModel, 0, mTmp, 0, 0f, 0.78f, -0.07f); Matrix.rotateM(mModel, 0, 8f, 1f, 0f, 0f); Matrix.scaleM(mModel, 0, 0.032f, 0.40f, 0.060f)
                drawSingleMesh(wedgeMesh, mModel, edgeMat, weaponPos[0], weaponPos[1], weaponPos[2], 1.5f)
            }
            VrGameMode.ROLLER_COASTER -> {
                // Sleek 3D Coaster Lap Bar & Cart Front Nose right below the rider!
                val cartMat = MaterialVariant(0.88f, 0.18f, 0.22f, 1f, 0.85f, 0.18f, 0.08f, 0f)
                val barMat = MaterialVariant(0.18f, 0.20f, 0.24f, 1f, 0.6f, 0.35f, 0.04f, 0f)
                val cx = eye[0] + cameraOffset[0]; val cy = eye[1] + cameraOffset[1]; val cz = eye[2] + cameraOffset[2]
                Matrix.setIdentityM(mTmp, 0)
                Matrix.translateM(mTmp, 0, cx, cy - 0.52f, cz)
                Matrix.rotateM(mTmp, 0, arenaYawDeg, 0f, 1f, 0f)
                Matrix.translateM(mModel, 0, mTmp, 0, 0f, 0.08f, -0.58f); Matrix.scaleM(mModel, 0, 0.86f, 0.06f, 0.06f)
                drawSingleMesh(cubeMesh, mModel, barMat, cx, cy, cz, 2f)
                Matrix.translateM(mModel, 0, mTmp, 0, 0f, -0.14f, -0.92f); Matrix.scaleM(mModel, 0, 0.92f, 0.24f, 0.62f)
                drawSingleMesh(cubeMesh, mModel, cartMat, cx, cy, cz, 2f)
            }
            VrGameMode.SPACE_BLASTER -> {
                Matrix.setIdentityM(mTmp, 0)
                Matrix.translateM(mTmp, 0, weaponPos[0], weaponPos[1], weaponPos[2])
                Matrix.rotateM(mTmp, 0, arenaYawDeg, 0f, 1f, 0f)
                Matrix.scaleM(mModel, 0, mTmp, 0, 0.11f, 0.09f, 0.38f)
                drawSingleMesh(cubeMesh, mModel, MaterialVariant(0.22f, 0.36f, 0.65f, 1f, 0.88f, 0.2f, 0.18f, 0f), weaponPos[0], weaponPos[1], weaponPos[2], 1.5f)
                Matrix.translateM(mModel, 0, mTmp, 0, 0f, 0.04f, -0.18f); Matrix.scaleM(mModel, 0, 0.045f, 0.045f, 0.24f)
                drawSingleMesh(cubeMesh, mModel, MaterialVariant(0.22f, 0.94f, 1.0f, 1f, 0.5f, 0.1f, 0.95f, 0f), weaponPos[0], weaponPos[1], weaponPos[2], 1.5f)
            }
            VrGameMode.NEON_ARCHERY -> {
                Matrix.setIdentityM(mTmp, 0)
                Matrix.translateM(mTmp, 0, weaponPos[0], weaponPos[1], weaponPos[2])
                Matrix.rotateM(mTmp, 0, arenaYawDeg, 0f, 1f, 0f)
                Matrix.scaleM(mModel, 0, mTmp, 0, 0.04f, 0.72f, 0.05f)
                drawSingleMesh(cubeMesh, mModel, MaterialVariant(0.96f, 0.72f, 0.24f, 1f, 0.75f, 0.25f, 0.35f, 0f), weaponPos[0], weaponPos[1], weaponPos[2], 1.5f)
                if (drawCharge > 0.05f) {
                    Matrix.translateM(mModel, 0, mTmp, 0, 0f, 0f, drawCharge * 0.22f); Matrix.scaleM(mModel, 0, 0.025f, 0.025f, 0.58f)
                    drawSingleMesh(cubeMesh, mModel, MaterialVariant(0.28f, 0.96f, 1.0f, 1f, 0.4f, 0.1f, 0.95f, 0f), weaponPos[0], weaponPos[1], weaponPos[2], 1.5f)
                }
            }
            else -> Unit
        }
    }

    private fun pointToSegmentDist(
        px: Float, py: Float, pz: Float,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
    ): Float {
        val abx = bx - ax; val aby = by - ay; val abz = bz - az
        val apx = px - ax; val apy = py - ay; val apz = pz - az
        val abLenSq = (abx * abx + aby * aby + abz * abz).coerceAtLeast(1e-5f)
        val t = ((apx * abx + apy * aby + apz * abz) / abLenSq).coerceIn(0f, 1f)
        val cx = ax + abx * t; val cy = ay + aby * t; val cz = az + abz * t
        return sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy) + (pz - cz) * (pz - cz))
    }

    fun release() {
        cubeMesh.release(); wedgeMesh.release(); octaMesh.release()
        pinLods.release(); sphereLods.release(); lanternLods.release(); treeLods.release(); pillarLods.release()
        batcher.release()
        shadowTarget?.release()
    }

    companion object {
        const val WORLD_SEED = 0x4A494D5652343030L // "JIMVR400"
    }
}
