package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.HandCursorState
import com.example.core.LocalStrings
import com.example.core.SpatialRoomPreset
import com.example.core.VrAssets
import com.example.engine.KopaAudioEngine
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialDisplayFamily
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.random.Random

private enum class BlockKind { NORMAL, GOLDEN, BOMB }

private data class SliceBlock(
    val id: Int,
    val kind: BlockKind,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var spin: Float,
    val radius: Float,
    val color: Color,
    val accent: Color,
    var sliced: Boolean = false,
)

private data class SliceParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val color: Color,
    val radius: Float,
)

private data class TrailPoint(val x: Float, val y: Float, var alpha: Float)

@Composable
fun KopaGameScreen(
    bestScore: Int,
    maxLevel: Int,
    soundEnabled: Boolean,
    spatialAudioEnabled: Boolean,
    spatialReverbMix: Float,
    spatialRoomPreset: SpatialRoomPreset,
    handCursor: HandCursorState,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleSound: () -> Unit,
    onNewProgress: (Int, Int) -> Unit,
    onSliceHaptic: () -> Unit,
    onBombHaptic: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val audio = remember { KopaAudioEngine() }

    var isPlaying by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var isGameOver by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var level by remember { mutableIntStateOf(1) }
    var showLevelUpBanner by remember { mutableStateOf(false) }
    var combo by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var spawnTimer by remember { mutableFloatStateOf(0f) }
    var nextBlockId by remember { mutableIntStateOf(1) }
    var tick by remember { mutableIntStateOf(0) }
    var canvasW by remember { mutableFloatStateOf(1080f) }
    var canvasH by remember { mutableFloatStateOf(1920f) }

    val blocks = remember { mutableStateListOf<SliceBlock>() }
    val particles = remember { mutableStateListOf<SliceParticle>() }
    val trail = remember { mutableStateListOf<TrailPoint>() }

    LaunchedEffect(showLevelUpBanner) {
        if (showLevelUpBanner) {
            delay(1400L)
            showLevelUpBanner = false
        }
    }

    fun spawnBlock() {
        val w = canvasW.coerceAtLeast(320f)
        val h = canvasH.coerceAtLeast(480f)
        val startX = Random.nextFloat() * (w * 0.68f) + w * 0.16f
        val towardCenter = (w * 0.5f - startX) * (0.28f + Random.nextFloat() * 0.35f)
        val roll = Random.nextFloat()
        val bombChance = (0.08f + (level - 1) * 0.04f).coerceAtMost(0.24f)
        val kind = when {
            roll < bombChance && level >= 1 && score >= 20 -> BlockKind.BOMB
            roll > 0.88f -> BlockKind.GOLDEN
            else -> BlockKind.NORMAL
        }
        val (baseColor, accentColor) = when (kind) {
            BlockKind.BOMB -> CoralAlert to Color(0xFFFFD1DC)
            BlockKind.GOLDEN -> SunriseGold to Color(0xFFFFF4C2)
            BlockKind.NORMAL -> listOf(
                Color(0xFF4CD97B) to EmeraldLive,
                Color(0xFF39C5FF) to AirCyan,
                Color(0xFFA782FF) to Color.White,
            ).random()
        }
        val speedBoost = (1f + (level - 1) * 0.06f).coerceAtMost(1.32f)
        blocks.add(
            SliceBlock(
                id = nextBlockId++,
                kind = kind,
                x = startX,
                y = h + 70f,
                vx = towardCenter,
                vy = -(h * (0.98f + Random.nextFloat() * 0.22f)) * speedBoost,
                angle = Random.nextFloat() * 360f,
                spin = (Random.nextFloat() - 0.5f) * (240f + level * 20f),
                radius = if (kind == BlockKind.GOLDEN) 48f else 52f + Random.nextFloat() * 12f,
                color = baseColor,
                accent = accentColor,
            ),
        )
    }

    fun sliceAt(px: Float, py: Float) {
        trail.add(TrailPoint(px, py, 1f))
        if (trail.size > 18) trail.removeAt(0)
        if (!isPlaying || isPaused) return

        for (i in blocks.indices) {
            val b = blocks[i]
            if (!b.sliced && hypot(px - b.x, py - b.y) <= b.radius + 44f) {
                blocks[i] = b.copy(sliced = true, vx = b.vx + 220f, vy = -230f, spin = 420f)
                when (b.kind) {
                    BlockKind.BOMB -> {
                        combo = 0
                        lives--
                        onBombHaptic()
                        audio.playBomb(soundEnabled, spatialAudioEnabled, spatialReverbMix, spatialRoomPreset)
                        if (lives <= 0) {
                            isPlaying = false
                            isGameOver = true
                        }
                    }

                    BlockKind.GOLDEN -> {
                        score += 35 + combo * 3
                        combo++
                        if (lives < 4) lives++
                        onSliceHaptic()
                        audio.playGolden(soundEnabled, spatialAudioEnabled, spatialReverbMix, spatialRoomPreset)
                    }

                    BlockKind.NORMAL -> {
                        score += 10 + combo * 2
                        combo++
                        onSliceHaptic()
                        audio.playSlice(soundEnabled, combo, spatialAudioEnabled, spatialReverbMix, spatialRoomPreset)
                    }
                }

                val targetLevel = (score / 120) + 1
                if (targetLevel > level && targetLevel <= 5) {
                    level = targetLevel
                    showLevelUpBanner = true
                    audio.playLevelUp(soundEnabled, spatialAudioEnabled, spatialReverbMix, spatialRoomPreset)
                }
                if (score > bestScore || level > maxLevel) {
                    onNewProgress(maxOf(bestScore, score), maxOf(maxLevel, level))
                }

                repeat(12) {
                    val ang = Random.nextFloat() * Math.PI * 2.0
                    val spd = 140f + Random.nextFloat() * 360f
                    particles.add(
                        SliceParticle(
                            x = b.x,
                            y = b.y,
                            vx = (kotlin.math.cos(ang) * spd).toFloat(),
                            vy = (kotlin.math.sin(ang) * spd).toFloat(),
                            life = 1f,
                            color = if (it % 2 == 0) b.accent else b.color,
                            radius = 6f + Random.nextFloat() * 8f,
                        ),
                    )
                }
            }
        }
    }

    fun startGame() {
        blocks.clear()
        particles.clear()
        trail.clear()
        score = 0
        level = 1
        combo = 0
        lives = 3
        spawnTimer = 0.25f
        showLevelUpBanner = false
        isPaused = false
        isGameOver = false
        isPlaying = true
        audio.playLevelUp(soundEnabled, spatialAudioEnabled, spatialReverbMix, spatialRoomPreset)
    }

    LaunchedEffect(handCursor.normX, handCursor.normY, handCursor.velocity, isPlaying, isPaused) {
        if (isPlaying && !isPaused && handCursor.isDetected && handCursor.velocity > 0.35f) {
            sliceAt(handCursor.normX * canvasW, handCursor.normY * canvasH)
        }
    }

    LaunchedEffect(isPlaying, isPaused) {
        if (!isPlaying || isPaused) return@LaunchedEffect
        var lastNanos = 0L
        while (isPlaying && !isPaused) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = now

                spawnTimer -= dt
                if (spawnTimer <= 0f) {
                    val burst = if (level >= 3 && Random.nextFloat() > 0.55f) 2 else 1
                    repeat(burst) { spawnBlock() }
                    spawnTimer = (1.18f - level * 0.14f).coerceIn(0.45f, 1.18f)
                }

                val gravity = canvasH * 1.18f
                val iterator = blocks.listIterator()
                while (iterator.hasNext()) {
                    val b = iterator.next()
                    val nx = b.x + b.vx * dt
                    val ny = b.y + b.vy * dt
                    val nvy = b.vy + gravity * dt
                    val nAngle = b.angle + b.spin * dt
                    if (ny > canvasH + 130f && nvy > 0f) {
                        if (!b.sliced && b.kind == BlockKind.NORMAL) {
                            lives--
                            combo = 0
                            if (lives <= 0) {
                                isPlaying = false
                                isGameOver = true
                            }
                        }
                        iterator.remove()
                    } else {
                        iterator.set(b.copy(x = nx, y = ny, vy = nvy, angle = nAngle))
                    }
                }

                val pIter = particles.listIterator()
                while (pIter.hasNext()) {
                    val p = pIter.next()
                    val nextLife = p.life - dt * 1.9f
                    if (nextLife <= 0f) pIter.remove() else {
                        pIter.set(
                            p.copy(
                                x = p.x + p.vx * dt,
                                y = p.y + p.vy * dt,
                                vy = p.vy + 620f * dt,
                                life = nextLife,
                            ),
                        )
                    }
                }

                val tIter = trail.listIterator()
                while (tIter.hasNext()) {
                    val t = tIter.next()
                    val nextA = t.alpha - dt * 5.2f
                    if (nextA <= 0f) tIter.remove() else tIter.set(t.copy(alpha = nextA))
                }
                tick++
            }
        }
    }

    val levelTint = when (level) {
        1 -> Color.Transparent
        2 -> SunriseGold.copy(alpha = 0.14f)
        3 -> AirCyan.copy(alpha = 0.16f)
        4 -> Color(0xFF472578).copy(alpha = 0.30f)
        else -> VoidBlack.copy(alpha = 0.42f)
    }

    Box(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        val riverPainter = if (LocalInspectionMode.current) painterResource(VrAssets.KopaRiver) else null
        AsyncImage(
            model = VrAssets.KopaRiver,
            contentDescription = s.kopaTitle,
            placeholder = riverPainter,
            error = riverPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(modifier = Modifier.fillMaxSize().background(levelTint))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(VoidBlack.copy(alpha = 0.56f), Color.Transparent, VoidBlack.copy(alpha = 0.56f)),
                    ),
                ),
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isPlaying, isPaused) {
                    detectDragGestures(
                        onDragStart = { offset -> sliceAt(offset.x, offset.y) },
                        onDrag = { change, _ ->
                            change.consume()
                            sliceAt(change.position.x, change.position.y)
                        },
                    )
                },
        ) {
            canvasW = size.width
            canvasH = size.height
            @Suppress("UNUSED_EXPRESSION")
            tick

            blocks.forEach { b ->
                rotate(degrees = b.angle, pivot = Offset(b.x, b.y)) {
                    if (b.kind == BlockKind.BOMB && !b.sliced) {
                        drawCircle(color = CoralAlert.copy(alpha = 0.3f), radius = b.radius * 1.25f, center = Offset(b.x, b.y))
                        drawCircle(color = VoidBlack, radius = b.radius * 0.92f, center = Offset(b.x, b.y))
                        drawCircle(color = CoralAlert, radius = b.radius * 0.92f, center = Offset(b.x, b.y), style = Stroke(width = 7f))
                        drawLine(CoralAlert, Offset(b.x - 22f, b.y - 22f), Offset(b.x + 22f, b.y + 22f), strokeWidth = 8f, cap = StrokeCap.Round)
                        drawLine(CoralAlert, Offset(b.x + 22f, b.y - 22f), Offset(b.x - 22f, b.y + 22f), strokeWidth = 8f, cap = StrokeCap.Round)
                    } else if (!b.sliced) {
                        drawRoundRect(
                            color = b.color,
                            topLeft = Offset(b.x - b.radius, b.y - b.radius),
                            size = Size(b.radius * 2f, b.radius * 2f),
                            cornerRadius = CornerRadius(18f, 18f),
                        )
                        drawRoundRect(
                            color = b.accent.copy(alpha = 0.85f),
                            topLeft = Offset(b.x - b.radius * 0.58f, b.y - b.radius * 0.58f),
                            size = Size(b.radius * 1.16f, b.radius * 1.16f),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                        if (b.kind == BlockKind.GOLDEN) {
                            drawCircle(color = IceWhite.copy(alpha = 0.65f), radius = b.radius * 1.18f, center = Offset(b.x, b.y), style = Stroke(width = 3f))
                        }
                    } else {
                        drawRoundRect(
                            color = b.color.copy(alpha = 0.72f),
                            topLeft = Offset(b.x - b.radius, b.y - b.radius * 0.48f),
                            size = Size(b.radius * 0.9f, b.radius * 1.6f),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                        drawRoundRect(
                            color = b.accent.copy(alpha = 0.65f),
                            topLeft = Offset(b.x + 14f, b.y - b.radius * 0.6f),
                            size = Size(b.radius * 0.82f, b.radius * 1.5f),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                    }
                }
            }

            particles.forEach { p ->
                drawCircle(
                    color = p.color.copy(alpha = p.life.coerceIn(0f, 1f)),
                    radius = p.radius * p.life,
                    center = Offset(p.x, p.y),
                )
            }

            for (i in 1 until trail.size) {
                val p0 = trail[i - 1]
                val p1 = trail[i]
                drawLine(
                    color = AirCyan.copy(alpha = p1.alpha.coerceIn(0f, 1f)),
                    start = Offset(p0.x, p0.y),
                    end = Offset(p1.x, p1.y),
                    strokeWidth = 10f + i * 0.8f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = IceWhite.copy(alpha = (p1.alpha * 0.8f).coerceIn(0f, 1f)),
                    start = Offset(p0.x, p0.y),
                    end = Offset(p1.x, p1.y),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            VrTopBar(
                title = s.kopaTitle,
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
                trailing = {
                    Surface(
                        shape = CircleShape,
                        color = GlassSurfaceHigh.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, GlassBorder),
                    ) {
                        IconButton(onClick = onToggleSound, modifier = Modifier.testTag("kopa_sound_btn")) {
                            Icon(
                                imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = if (soundEnabled) s.kopaSoundOn else s.kopaSoundOff,
                                tint = if (soundEnabled) SunriseGold else MistGrey,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
            )

            val levelName = s.kopaLevelNames.getOrElse((level - 1).coerceIn(0, s.kopaLevelNames.lastIndex)) { "Stage $level" }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VoidBlack.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column {
                            Text(s.kopaScore, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                            Text("$score", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AirCyan)
                        }
                        Column {
                            Text(s.kopaBest, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                            Text("${maxOf(bestScore, score)}", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = SunriseGold)
                        }
                        Column {
                            Text("${s.kopaLevel} $level", style = MaterialTheme.typography.labelSmall, color = MistGrey)
                            Text(levelName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = EmeraldLive)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isPlaying) {
                        Surface(shape = CircleShape, color = VoidBlack.copy(alpha = 0.65f)) {
                            IconButton(onClick = { isPaused = !isPaused }) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = if (isPaused) s.kopaResume else s.pause,
                                    tint = AirCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    repeat(3) { idx ->
                        Surface(shape = CircleShape, color = VoidBlack.copy(alpha = 0.62f)) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = s.kopaLives,
                                tint = if (idx < lives) CoralAlert else MistGrey.copy(alpha = 0.25f),
                                modifier = Modifier.padding(5.dp).size(18.dp),
                            )
                        }
                    }
                }
            }

            if (showLevelUpBanner) {
                Surface(
                    shape = CircleShape,
                    color = EmeraldLive.copy(alpha = 0.26f),
                    border = BorderStroke(1.5.dp, EmeraldLive),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
                ) {
                    Text(
                        text = "${s.kopaLevelUp}  $levelName",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldLive,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                    )
                }
            } else if (combo >= 2 && isPlaying && !isPaused) {
                Surface(
                    shape = CircleShape,
                    color = SunriseGold.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, SunriseGold),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp),
                ) {
                    Text(
                        text = "${s.kopaCombo} x$combo",
                        style = MaterialTheme.typography.labelLarge,
                        color = SunriseGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            if (!isPlaying || isPaused) {
                VrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    borderColor = SunriseGold.copy(alpha = 0.6f),
                ) {
                    Text(
                        text = when {
                            isPaused -> s.paused
                            isGameOver -> s.kopaGameOver
                            else -> s.kopaTitle
                        },
                        fontFamily = SpatialDisplayFamily,
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = IceWhite,
                    )
                    Text(
                        text = if (isGameOver) "${s.kopaScore}: $score • ${s.kopaLevel} $level" else s.kopaSubtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = SunriseGold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(s.kopaSwipeHint, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                    Text(s.kopaBombWarning, style = MaterialTheme.typography.bodyMedium, color = CoralAlert)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { if (isPaused) isPaused = false else startGame() },
                        colors = ButtonDefaults.buttonColors(containerColor = SunriseGold, contentColor = VoidBlack),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("kopa_start_btn"),
                    ) {
                        Icon(
                            imageVector = when {
                                isPaused -> Icons.Filled.PlayArrow
                                isGameOver -> Icons.Filled.Replay
                                else -> Icons.Filled.PlayArrow
                            },
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                isPaused -> s.kopaResume
                                isGameOver -> s.kopaRestart
                                else -> s.kopaStart
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
