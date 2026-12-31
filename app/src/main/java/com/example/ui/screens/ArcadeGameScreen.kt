package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.ArcadeEngineKind
import com.example.core.HeadPose
import com.example.core.LocalLanguage
import com.example.core.SpatialRoomPreset
import com.example.core.VrGameInfo
import com.example.engine.KopaAudioEngine
import com.example.ui.components.FpsPill
import com.example.ui.components.VrGlassCard
import com.example.ui.theme.AirCyan
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialDisplayFamily
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private data class ArcadeNode(
    val id: Long,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var isHazard: Boolean = false,
    var isGolden: Boolean = false,
    var lane: Int = 0,
    var hp: Int = 1,
)

private data class ArcadeParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val color: Color,
)

@Composable
fun ArcadeGameScreen(
    game: VrGameInfo,
    bestScore: Int,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSessionFinished: (gameId: String, score: Int) -> Unit,
    onDrawStrokeCount: (Int) -> Unit,
    onHitHaptic: () -> Unit,
    onHazardHaptic: () -> Unit,
) {
    BackHandler(onBack = onBack)

    if (game.engine == ArcadeEngineKind.AIR_DRAW_STUDIO) {
        AirDrawScreen(
            titleOverride = game.title(LocalLanguage.current),
            measuredFps = measuredFps,
            headPose = headPose,
            onBack = onBack,
            onToggleLanguage = onToggleLanguage,
            onStrokeAdded = onDrawStrokeCount,
        )
        return
    }

    val lang = LocalLanguage.current
    val isBn = lang == AppLanguage.BN
    val accent = Color(game.accentHex)
    val secondary = Color(game.secondaryHex)
    val audio = remember { KopaAudioEngine() }

    var playing by remember(game.id) { mutableStateOf(false) }
    var gameOver by remember(game.id) { mutableStateOf(false) }
    var score by remember(game.id) { mutableIntStateOf(0) }
    var combo by remember(game.id) { mutableIntStateOf(0) }
    var lives by remember(game.id) { mutableIntStateOf(3) }
    var timeLeft by remember(game.id) { mutableFloatStateOf(game.durationSec.toFloat()) }
    var sessionBest by remember(game.id, bestScore) { mutableIntStateOf(bestScore) }
    var playerX by remember(game.id) { mutableFloatStateOf(0.5f) }
    var shieldActive by remember(game.id) { mutableStateOf(false) }
    var bombRuleColor by remember(game.id) { mutableIntStateOf(0) }
    var vaultTarget by remember(game.id) { mutableStateOf(listOf(1, 3, 2, 4)) }
    var vaultInput by remember(game.id) { mutableStateOf(emptyList<Int>()) }
    var gridTiles by remember(game.id) { mutableStateOf(List(16) { Random.nextInt(3) == 0 }) }

    val nodes = remember(game.id) { mutableStateListOf<ArcadeNode>() }
    val particles = remember(game.id) { mutableStateListOf<ArcadeParticle>() }
    val trail = remember(game.id) { mutableStateListOf<Offset>() }

    fun spawnBurst(nx: Float, ny: Float, color: Color) {
        repeat(8) {
            val angle = Random.nextFloat() * 6.283f
            val speed = 0.25f + Random.nextFloat() * 0.55f
            particles.add(ArcadeParticle(nx, ny, cos(angle) * speed, sin(angle) * speed, 1f, color))
        }
    }

    fun finishRun() {
        playing = false
        gameOver = true
        if (score > sessionBest) sessionBest = score
        onSessionFinished(game.id, score)
    }

    fun startRun() {
        nodes.clear()
        particles.clear()
        trail.clear()
        score = 0
        combo = 0
        lives = 3
        timeLeft = game.durationSec.toFloat()
        playerX = 0.5f
        shieldActive = false
        bombRuleColor = Random.nextInt(3)
        vaultTarget = (1..4).shuffled()
        vaultInput = emptyList()
        gridTiles = List(16) { Random.nextFloat() < 0.35f }
        if (gridTiles.none { it }) gridTiles = List(16) { it == 5 || it == 6 || it == 9 || it == 10 }
        gameOver = false
        playing = true
    }

    // 60 FPS continuous loop for Rhythm / Shooter / Sports / Climb engines
    LaunchedEffect(playing, game.id) {
        if (!playing || game.engine == ArcadeEngineKind.PUZZLE_LOGIC) return@LaunchedEffect
        var lastNs = 0L
        var spawnTimer = 0f
        var nextId = 1L

        while (playing) {
            withFrameNanos { now ->
                if (lastNs == 0L) {
                    lastNs = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now

                timeLeft = (timeLeft - dt).coerceAtLeast(0f)
                if (timeLeft <= 0f) {
                    finishRun()
                    return@withFrameNanos
                }

                // Update head tilt steering gently for Climb / Locomotion games
                if (game.engine == ArcadeEngineKind.CLIMB_LOCOMOTION) {
                    playerX = (playerX + headPose.rollDeg * 0.012f * dt).coerceIn(0.12f, 0.88f)
                }

                // Spawn pacing by engine
                spawnTimer -= dt
                val interval = when (game.engine) {
                    ArcadeEngineKind.RHYTHM_SLICER -> (0.72f - (score / 1200f).coerceAtMost(0.32f))
                    ArcadeEngineKind.AIM_SHOOTER -> (0.88f - (score / 1400f).coerceAtMost(0.35f))
                    ArcadeEngineKind.SPORTS_ARCADE -> 0.95f
                    ArcadeEngineKind.CLIMB_LOCOMOTION -> 0.65f
                    else -> 0.85f
                }
                if (spawnTimer <= 0f && nodes.size < 14) {
                    spawnTimer = interval
                    val lane = Random.nextInt(4)
                    val hazardChance = if (game.engine == ArcadeEngineKind.CLIMB_LOCOMOTION) 0.30f else 0.16f
                    val isHazard = Random.nextFloat() < hazardChance
                    val isGolden = !isHazard && Random.nextFloat() < 0.14f
                    val x = when (game.engine) {
                        ArcadeEngineKind.RHYTHM_SLICER -> 0.18f + lane * 0.21f
                        ArcadeEngineKind.CLIMB_LOCOMOTION -> 0.14f + Random.nextFloat() * 0.72f
                        else -> 0.14f + Random.nextFloat() * 0.72f
                    }
                    val y = when (game.engine) {
                        ArcadeEngineKind.AIM_SHOOTER -> 0.18f + Random.nextFloat() * 0.56f
                        else -> 0.04f
                    }
                    val vy = when (game.engine) {
                        ArcadeEngineKind.RHYTHM_SLICER -> 0.42f + (score / 2500f).coerceAtMost(0.35f)
                        ArcadeEngineKind.CLIMB_LOCOMOTION -> 0.46f + (score / 2200f).coerceAtMost(0.38f)
                        ArcadeEngineKind.SPORTS_ARCADE -> 0.36f + Random.nextFloat() * 0.18f
                        else -> (Random.nextFloat() - 0.5f) * 0.12f
                    }
                    val vx = when (game.engine) {
                        ArcadeEngineKind.AIM_SHOOTER -> (Random.nextFloat() - 0.5f) * 0.24f
                        ArcadeEngineKind.SPORTS_ARCADE -> (Random.nextFloat() - 0.5f) * 0.22f
                        else -> 0f
                    }
                    nodes.add(
                        ArcadeNode(
                            id = nextId++,
                            x = x,
                            y = y,
                            vx = vx,
                            vy = vy,
                            radius = if (isGolden) 0.056f else 0.068f,
                            isHazard = isHazard,
                            isGolden = isGolden,
                            lane = lane,
                        ),
                    )
                }

                // Update nodes
                val removeIds = mutableListOf<Long>()
                for (n in nodes) {
                    n.x += n.vx * dt
                    n.y += n.vy * dt
                    if (n.x < 0.08f || n.x > 0.92f) n.vx = -n.vx
                    if (game.engine == ArcadeEngineKind.AIM_SHOOTER && (n.y < 0.14f || n.y > 0.80f)) {
                        n.vy = -n.vy
                    }
                    if (game.engine == ArcadeEngineKind.CLIMB_LOCOMOTION && abs(n.y - 0.80f) < 0.055f && abs(n.x - playerX) < 0.095f) {
                        removeIds.add(n.id)
                        if (n.isHazard && !shieldActive) {
                            lives--
                            combo = 0
                            spawnBurst(n.x, n.y, CoralAlert)
                            onHazardHaptic()
                            audio.playBomb(soundEnabled, spatialEnabled, reverbMix, roomPreset)
                        } else {
                            combo++
                            val pts = if (n.isGolden) 35 else 15 + combo.coerceAtMost(8) * 2
                            score += pts
                            spawnBurst(n.x, n.y, if (n.isGolden) SunriseGold else EmeraldLive)
                            onHitHaptic()
                            if (n.isGolden) {
                                audio.playGolden(soundEnabled, spatialEnabled, reverbMix, roomPreset)
                            } else {
                                audio.playSlice(soundEnabled, combo, spatialEnabled, reverbMix, roomPreset)
                            }
                        }
                    } else if (n.y > 1.05f) {
                        removeIds.add(n.id)
                        if (!n.isHazard && game.engine == ArcadeEngineKind.RHYTHM_SLICER) {
                            combo = 0
                        }
                    }
                }
                if (removeIds.isNotEmpty()) {
                    nodes.removeAll { it.id in removeIds }
                }

                if (lives <= 0) {
                    finishRun()
                }

                // Update particles
                val deadParticles = mutableListOf<ArcadeParticle>()
                for (p in particles) {
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.life -= dt * 2.2f
                    if (p.life <= 0f) deadParticles.add(p)
                }
                particles.removeAll(deadParticles)
                if (trail.size > 14) trail.removeAt(0)
            }
        }
    }

    // Countdown timer for Puzzle Logic mode
    LaunchedEffect(playing, game.engine) {
        if (!playing || game.engine != ArcadeEngineKind.PUZZLE_LOGIC) return@LaunchedEffect
        while (playing) {
            kotlinx.coroutines.delay(100L)
            timeLeft = (timeLeft - 0.1f).coerceAtLeast(0f)
            if (timeLeft <= 0f) finishRun()
        }
    }

    fun hitAtNorm(nx: Float, ny: Float) {
        if (!playing) return
        val hit = nodes.firstOrNull { hypot(it.x - nx, it.y - ny) <= it.radius * 1.48f }
        if (hit != null) {
            nodes.remove(hit)
            if (hit.isHazard) {
                if (shieldActive) {
                    score += 10
                    spawnBurst(hit.x, hit.y, AirCyan)
                    onHitHaptic()
                } else {
                    lives--
                    combo = 0
                    spawnBurst(hit.x, hit.y, CoralAlert)
                    onHazardHaptic()
                    audio.playBomb(soundEnabled, spatialEnabled, reverbMix, roomPreset)
                    if (lives <= 0) finishRun()
                }
            } else {
                combo++
                val gain = (if (hit.isGolden) 40 else 20) + combo.coerceAtMost(8) * 3
                score += gain
                spawnBurst(hit.x, hit.y, if (hit.isGolden) SunriseGold else accent)
                onHitHaptic()
                if (hit.isGolden) {
                    audio.playGolden(soundEnabled, spatialEnabled, reverbMix, roomPreset)
                } else {
                    audio.playSlice(soundEnabled, combo, spatialEnabled, reverbMix, roomPreset)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(VoidBlack, accent.copy(alpha = 0.14f), VoidBlack),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top HUD bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("arcade_game_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = IceWhite)
                    }
                    Column {
                        Text(
                            text = game.title(lang),
                            fontFamily = SpatialDisplayFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = IceWhite,
                        )
                        Text(
                            text = "${if (isBn) "সেরা" else "Best"}: $sessionBest  •  ${timeLeft.toInt()}s",
                            fontFamily = SpatialMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, accent),
                    ) {
                        Text(
                            text = "$score",
                            fontFamily = SpatialMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    FpsPill(fps = measuredFps)
                }
            }

            // Stats Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${if (isBn) "কম্বো" else "Combo"}: ${combo}x",
                    fontFamily = SpatialMonoFamily,
                    color = if (combo >= 4) SunriseGold else MistGrey,
                )
                Text(
                    text = "♥ ".repeat(lives.coerceAtLeast(0)),
                    color = CoralAlert,
                    fontWeight = FontWeight.Bold,
                )
                if (game.engine == ArcadeEngineKind.AIM_SHOOTER || game.engine == ArcadeEngineKind.CLIMB_LOCOMOTION) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (shieldActive) AirCyan.copy(alpha = 0.3f) else VoidBlack.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, if (shieldActive) AirCyan else GlassBorder),
                        modifier = Modifier.testTag("arcade_shield_btn"),
                    ) {
                        Row(
                            modifier = Modifier
                                .pointerInput(Unit) {
                                    detectTapGestures(onTap = { shieldActive = !shieldActive })
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = AirCyan, modifier = Modifier.size(16.dp))
                            Text(if (isBn) "শিল্ড" else "Shield", style = MaterialTheme.typography.labelSmall, color = IceWhite)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Main Interactive Play Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (game.engine == ArcadeEngineKind.PUZZLE_LOGIC) {
                    PuzzleArena(
                        game = game,
                        isBn = isBn,
                        playing = playing,
                        accent = accent,
                        secondary = secondary,
                        bombRuleColor = bombRuleColor,
                        vaultTarget = vaultTarget,
                        vaultInput = vaultInput,
                        gridTiles = gridTiles,
                        onBombCut = { cutIdx ->
                            if (cutIdx == bombRuleColor) {
                                score += 50
                                combo++
                                bombRuleColor = Random.nextInt(3)
                                onHitHaptic()
                                audio.playGolden(soundEnabled, spatialEnabled, reverbMix, roomPreset)
                            } else {
                                lives--
                                combo = 0
                                onHazardHaptic()
                                audio.playBomb(soundEnabled, spatialEnabled, reverbMix, roomPreset)
                                if (lives <= 0) finishRun()
                            }
                        },
                        onVaultDigit = { digit ->
                            val next = vaultInput + digit
                            val expected = vaultTarget[next.lastIndex]
                            if (digit == expected) {
                                vaultInput = next
                                score += 25
                                onHitHaptic()
                                if (next.size == vaultTarget.size) {
                                    score += 100
                                    combo++
                                    vaultTarget = (1..4).shuffled()
                                    vaultInput = emptyList()
                                    audio.playLevelUp(soundEnabled, spatialEnabled, reverbMix, roomPreset)
                                }
                            } else {
                                vaultInput = emptyList()
                                combo = 0
                                lives--
                                onHazardHaptic()
                                if (lives <= 0) finishRun()
                            }
                        },
                        onTileToggle = { idx ->
                            val next = gridTiles.toMutableList()
                            next[idx] = !next[idx]
                            gridTiles = next
                            if (next[idx]) {
                                score += 15
                                combo++
                                onHitHaptic()
                                audio.playSlice(soundEnabled, combo, spatialEnabled, reverbMix, roomPreset)
                            }
                            if (next.count { it } >= 12) {
                                score += 120
                                gridTiles = List(16) { Random.nextFloat() < 0.25f }
                                audio.playLevelUp(soundEnabled, spatialEnabled, reverbMix, roomPreset)
                            }
                        },
                    )
                } else {
                    // 60 FPS Spatial Canvas Arena
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(VoidBlack.copy(alpha = 0.52f), RoundedCornerShape(22.dp))
                            .pointerInput(playing, game.id) {
                                detectTapGestures { offset ->
                                    if (!playing) return@detectTapGestures
                                    val nx = offset.x / size.width
                                    val ny = offset.y / size.height
                                    playerX = nx.coerceIn(0.10f, 0.90f)
                                    hitAtNorm(nx, ny)
                                }
                            }
                            .pointerInput(playing, game.id) {
                                detectDragGestures(
                                    onDragEnd = { trail.clear() },
                                ) { change, _ ->
                                    if (!playing) return@detectDragGestures
                                    val pos = change.position
                                    trail.add(pos)
                                    val nx = pos.x / size.width
                                    val ny = pos.y / size.height
                                    playerX = nx.coerceIn(0.10f, 0.90f)
                                    hitAtNorm(nx, ny)
                                }
                            },
                    ) {
                        val w = size.width
                        val h = size.height
                        val pxOffset = (-headPose.yawDeg * 0.9f).coerceIn(-30f, 30f)

                        // Depth perspective lane lines
                        for (i in 1..3) {
                            val lx = w * (i / 4f)
                            drawLine(
                                color = accent.copy(alpha = 0.14f),
                                start = Offset(w * 0.5f + (lx - w * 0.5f) * 0.35f + pxOffset, 0f),
                                end = Offset(lx, h),
                                strokeWidth = 2f,
                            )
                        }

                        // Nodes (Beat blocks / Targets / Rings / Balls)
                        for (n in nodes) {
                            val cx = n.x * w
                            val cy = n.y * h
                            val r = n.radius * minOf(w, h)
                            val col = when {
                                n.isHazard -> CoralAlert
                                n.isGolden -> SunriseGold
                                game.engine == ArcadeEngineKind.RHYTHM_SLICER && n.lane % 2 == 1 -> secondary
                                else -> accent
                            }
                            drawCircle(color = col.copy(alpha = 0.22f), radius = r * 1.45f, center = Offset(cx, cy))
                            if (game.engine == ArcadeEngineKind.RHYTHM_SLICER && !n.isHazard) {
                                drawRoundRect(
                                    color = col,
                                    topLeft = Offset(cx - r, cy - r * 0.85f),
                                    size = Size(r * 2f, r * 1.7f),
                                    cornerRadius = CornerRadius(18f, 18f),
                                )
                                drawRoundRect(
                                    color = IceWhite.copy(alpha = 0.85f),
                                    topLeft = Offset(cx - r * 0.45f, cy - r * 0.12f),
                                    size = Size(r * 0.9f, r * 0.24f),
                                    cornerRadius = CornerRadius(6f, 6f),
                                )
                            } else {
                                drawCircle(color = col, radius = r, center = Offset(cx, cy))
                                drawCircle(
                                    color = IceWhite.copy(alpha = 0.8f),
                                    radius = r * 0.42f,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 4f),
                                )
                            }
                        }

                        // Player glider / paddle / catcher
                        if (game.engine == ArcadeEngineKind.CLIMB_LOCOMOTION || game.engine == ArcadeEngineKind.SPORTS_ARCADE) {
                            val py = h * 0.80f
                            val px = playerX * w
                            drawRoundRect(
                                color = if (shieldActive) AirCyan else accent,
                                topLeft = Offset(px - 62f, py - 14f),
                                size = Size(124f, 28f),
                                cornerRadius = CornerRadius(16f, 16f),
                            )
                        }

                        // Katana / pointer trail
                        for (i in 1 until trail.size) {
                            drawLine(
                                color = accent.copy(alpha = i.toFloat() / trail.size),
                                start = trail[i - 1],
                                end = trail[i],
                                strokeWidth = 10f * (i.toFloat() / trail.size),
                                cap = StrokeCap.Round,
                            )
                        }

                        // Burst particles
                        for (p in particles) {
                            drawCircle(
                                color = p.color.copy(alpha = p.life.coerceIn(0f, 1f)),
                                radius = 7f * p.life.coerceIn(0.2f, 1f),
                                center = Offset(p.x * w, p.y * h),
                            )
                        }
                    }
                }

                // Start / Game Over Overlay
                if (!playing) {
                    VrGlassCard(
                        borderColor = accent,
                        backgroundAlpha = 0.90f,
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .padding(16.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (gameOver) {
                                    if (isBn) "সেশন সম্পন্ন!" else "Session Complete!"
                                } else {
                                    game.title(lang)
                                },
                                fontFamily = SpatialDisplayFamily,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = IceWhite,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = if (gameOver) {
                                    if (isBn) "স্কোর: $score  •  সেরা: $sessionBest  •  +${(score / 4).coerceAtLeast(15)} XP"
                                    else "Score: $score  •  Best: $sessionBest  •  +${(score / 4).coerceAtLeast(15)} XP"
                                } else {
                                    game.howTo(lang)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MistGrey,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = { startRun() },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("arcade_start_btn"),
                            ) {
                                Icon(
                                    imageVector = if (gameOver) Icons.Filled.Refresh else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (gameOver) {
                                        if (isBn) "আবার খেলুন" else "Play Again"
                                    } else {
                                        if (isBn) "খেলা শুরু করুন" else "Play Now"
                                    },
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PuzzleArena(
    game: VrGameInfo,
    isBn: Boolean,
    playing: Boolean,
    accent: Color,
    secondary: Color,
    bombRuleColor: Int,
    vaultTarget: List<Int>,
    vaultInput: List<Int>,
    gridTiles: List<Boolean>,
    onBombCut: (Int) -> Unit,
    onVaultDigit: (Int) -> Unit,
    onTileToggle: (Int) -> Unit,
) {
    VrGlassCard(borderColor = accent.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
        when (game.id) {
            "bomb" -> {
                val names = if (isBn) listOf("লাল", "সায়ান", "সোনালি") else listOf("RED", "CYAN", "GOLD")
                val colors = listOf(CoralAlert, AirCyan, SunriseGold)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = if (isBn) "নিয়ম: ${names[bombRuleColor]} তারটি কাটুন!" else "RULE: Cut the ${names[bombRuleColor]} wire!",
                        fontFamily = SpatialDisplayFamily,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors[bombRuleColor],
                        fontWeight = FontWeight.Bold,
                    )
                    colors.forEachIndexed { idx, col ->
                        Button(
                            onClick = { if (playing) onBombCut(idx) },
                            colors = ButtonDefaults.buttonColors(containerColor = col, contentColor = VoidBlack),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                        ) {
                            Text("━━━  ${names[idx]}  ━━━", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            "spydesk" -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = if (isBn) "ভল্ট কোড: ${vaultTarget.joinToString(" - ")}" else "VAULT CODE: ${vaultTarget.joinToString(" - ")}",
                        fontFamily = SpatialMonoFamily,
                        style = MaterialTheme.typography.titleLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = vaultInput.joinToString(" - ").ifEmpty { "• • • •" },
                        fontFamily = SpatialMonoFamily,
                        style = MaterialTheme.typography.headlineSmall,
                        color = EmeraldLive,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        (1..4).forEach { digit ->
                            Button(
                                onClick = { if (playing) onVaultDigit(digit) },
                                colors = ButtonDefaults.buttonColors(containerColor = secondary.copy(alpha = 0.35f), contentColor = IceWhite),
                                border = BorderStroke(1.dp, accent),
                                shape = CircleShape,
                                modifier = Modifier.weight(1f).height(64.dp),
                            ) {
                                Text("$digit", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            else -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.RotateRight, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isBn) "১২টি টাইল জ্বালিয়ে বোর্ড ক্লিয়ার করুন!" else "Light up 12 glowing tiles to clear the board!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IceWhite,
                        )
                    }
                    gridTiles.chunked(4).forEachIndexed { r, row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEachIndexed { c, lit ->
                                val idx = r * 4 + c
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (lit) accent.copy(alpha = 0.85f) else VoidBlack.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, if (lit) IceWhite else GlassBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(60.dp)
                                        .pointerInput(playing, idx) {
                                            detectTapGestures { if (playing) onTileToggle(idx) }
                                        },
                                ) {}
                            }
                        }
                    }
                }
            }
        }
    }
}
