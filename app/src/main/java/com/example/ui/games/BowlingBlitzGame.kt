package com.example.ui.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.ArcadeDifficulty
import com.example.core.HandCursorState
import com.example.core.HeadPose
import com.example.core.LocalLanguage
import com.example.core.SpatialRoomPreset
import com.example.core.UiCopy
import com.example.engine.SpatialAudioEngine
import com.example.ui.components.VrGlassCard
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure, unit-testable standard 10-pin Bowling scoring engine.
 * Handles strikes, spares, open frames, and 10th-frame bonus rolls (max 300).
 */
class BowlingScoreEngine {
    private val rolls = mutableListOf<Int>()

    fun recordRoll(pinsKnocked: Int) {
        if (isComplete()) return
        val clamped = pinsKnocked.coerceIn(0, remainingPinsThisThrow())
        rolls.add(clamped)
    }

    fun reset() {
        rolls.clear()
    }

    fun rollCount(): Int = rolls.size

    fun remainingPinsThisThrow(): Int {
        if (isComplete()) return 0
        val frameIdx = currentFrameIndex()
        var idx = 0
        repeat(frameIdx) {
            idx += if (rolls.getOrNull(idx) == 10) 1 else 2
        }
        val first = rolls.getOrNull(idx) ?: return 10
        if (frameIdx < 9) {
            return (10 - first).coerceAtLeast(0)
        }
        // 10th frame rules
        val second = rolls.getOrNull(idx + 1) ?: return if (first == 10) 10 else (10 - first)
        return when {
            first == 10 && second == 10 -> 10
            first == 10 && second < 10 -> 10 - second
            first + second == 10 -> 10
            else -> 0
        }
    }

    fun currentFrameIndex(): Int {
        var idx = 0
        var frame = 0
        while (frame < 9 && idx < rolls.size) {
            if (rolls[idx] == 10) {
                idx += 1
                frame += 1
            } else if (idx + 1 < rolls.size) {
                idx += 2
                frame += 1
            } else {
                return frame
            }
        }
        return frame.coerceAtMost(9)
    }

    fun isFrameFirstRoll(): Boolean {
        val frameIdx = currentFrameIndex()
        var idx = 0
        repeat(frameIdx) {
            idx += if (rolls.getOrNull(idx) == 10) 1 else 2
        }
        return idx == rolls.size
    }

    fun shouldResetRackAfterLastRoll(): Boolean {
        if (isComplete()) return true
        val frameIdx = currentFrameIndex()
        var idx = 0
        repeat(frameIdx) {
            idx += if (rolls.getOrNull(idx) == 10) 1 else 2
        }
        val inFrame = rolls.size - idx
        if (frameIdx < 9) return inFrame == 0
        val first = rolls.getOrNull(idx) ?: return true
        val second = rolls.getOrNull(idx + 1)
        return when (inFrame) {
            1 -> first == 10
            2 -> (first == 10 && second == 10) || (first + (second ?: 0) == 10)
            else -> false
        }
    }

    fun isComplete(): Boolean {
        var idx = 0
        var frame = 0
        while (frame < 9) {
            if (idx >= rolls.size) return false
            if (rolls[idx] == 10) {
                idx += 1
            } else {
                if (idx + 1 >= rolls.size) return false
                idx += 2
            }
            frame += 1
        }
        // Frame 10
        if (idx + 1 >= rolls.size) return false
        val first = rolls[idx]
        val second = rolls[idx + 1]
        return if (first == 10 || first + second == 10) {
            idx + 2 < rolls.size
        } else {
            true
        }
    }

    fun frameScores(): List<Int?> {
        val result = MutableList<Int?>(10) { null }
        var idx = 0
        var running = 0
        for (frame in 0 until 10) {
            if (idx >= rolls.size) break
            val r0 = rolls[idx]
            if (r0 == 10) {
                if (idx + 2 < rolls.size) {
                    running += 10 + rolls[idx + 1] + rolls[idx + 2]
                    result[frame] = running
                }
                idx += 1
            } else if (idx + 1 < rolls.size) {
                val r1 = rolls[idx + 1]
                if (r0 + r1 == 10) {
                    if (idx + 2 < rolls.size) {
                        running += 10 + rolls[idx + 2]
                        result[frame] = running
                    }
                } else {
                    running += r0 + r1
                    result[frame] = running
                }
                idx += 2
            } else {
                break
            }
        }
        return result
    }

    fun totalScore(): Int = frameScores().filterNotNull().lastOrNull() ?: rolls.sum()
}

private enum class BowlingTheme(
    val labelEn: String,
    val labelBn: String,
    val skyTop: Color,
    val skyMid: Color,
    val laneBase: Color,
    val gutterColor: Color,
    val accent: Color,
    val secondary: Color,
    val pinTint: Color,
) {
    AQUARIUM(
        "Aquarium", "অ্যাকোয়ারিয়াম",
        Color(0xFF042A40), Color(0xFF0A4E6E), Color(0xFF1A3A4F), Color(0xFF051C2A),
        Color(0xFF22E5FF), Color(0xFF34F5A4), Color(0xFFE9FCFF),
    ),
    NEON_FOREST(
        "Neon Forest", "নিওন ফরেস্ট",
        Color(0xFF0A1F1D), Color(0xFF173D38), Color(0xFF1F2B28), Color(0xFF0A1513),
        Color(0xFF34F5A4), Color(0xFF9172FF), Color(0xFFF0FFF9),
    ),
    COSMIC(
        "Cosmic", "কসমিক",
        Color(0xFF090418), Color(0xFF1D0E42), Color(0xFF181430), Color(0xFF0B071C),
        Color(0xFFB088FF), Color(0xFFFF59C7), Color(0xFFF7F2FF),
    ),
    DRAGON_TEMPLE(
        "Dragon", "ড্রাগন টেম্পল",
        Color(0xFF290A0A), Color(0xFF4F1612), Color(0xFF3B1E14), Color(0xFF1D0806),
        Color(0xFFFFBC52), Color(0xFFFF5252), Color(0xFFFFF5E4),
    ),
    NEON_LUXURY(
        "Luxury Neon", "লাক্সারি নিওন",
        Color(0xFF0D1020), Color(0xFF1C2042), Color(0xFF23203A), Color(0xFF0D0C1D),
        Color(0xFFFF59C7), Color(0xFF22E5FF), Color(0xFFFFFFFF),
    ),
}

private data class BowlingPin(
    val id: Int,
    var x: Float,      // lane-local [-1..1]
    var z: Float,      // lane depth [0..1] (0 = foul line, 1 = pin deck)
    var vx: Float = 0f,
    var vz: Float = 0f,
    var fallen: Boolean = false,
    var tilt: Float = 0f,
)

private data class BowlParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val color: Color,
)

@Composable
fun BowlingBlitzGame(
    difficulty: ArcadeDifficulty,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    handCursor: HandCursorState,
    onFinish: (score: Int) -> Unit,
    onHitHaptic: () -> Unit,
    onHazardHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val isBn = lang == AppLanguage.BN
    val audio = remember { SpatialAudioEngine() }
    val scoreEngine = remember { BowlingScoreEngine() }

    var theme by remember { mutableStateOf(BowlingTheme.AQUARIUM) }
    var showTutorial by remember { mutableStateOf(true) }
    var finished by remember { mutableStateOf(false) }
    var frameBanner by remember { mutableStateOf("") }
    var aimX by remember { mutableFloatStateOf(0f) }        // -0.75..0.75
    var spin by remember { mutableFloatStateOf(0f) }        // -1..1
    var power by remember { mutableFloatStateOf(0.82f) }    // 0.35..1.0
    var ballActive by remember { mutableStateOf(false) }
    var ballX by remember { mutableFloatStateOf(0f) }
    var ballZ by remember { mutableFloatStateOf(0f) }
    var ballVx by remember { mutableFloatStateOf(0f) }
    var ballVz by remember { mutableFloatStateOf(0f) }
    var ballSpin by remember { mutableFloatStateOf(0f) }
    var rollTimer by remember { mutableFloatStateOf(0f) }
    var pinsAtRollStart by remember { mutableIntStateOf(10) }
    var frameScores by remember { mutableStateOf(List<Int?>(10) { null }) }
    var currentTotal by remember { mutableIntStateOf(0) }
    var animTime by remember { mutableFloatStateOf(0f) }
    var wasPinching by remember { mutableStateOf(false) }

    val pins = remember { mutableStateListOf<BowlingPin>() }
    val particles = remember { mutableStateListOf<BowlParticle>() }

    fun spawnRack() {
        pins.clear()
        var id = 0
        // Standard 10-pin triangle centered around z = 0.86..0.95
        val rowSpacingZ = 0.032f
        val colSpacingX = 0.145f
        for (row in 0 until 4) {
            val z = 0.84f + row * rowSpacingZ
            val startX = -(row * colSpacingX) * 0.5f
            for (c in 0..row) {
                pins.add(BowlingPin(id = id++, x = startX + c * colSpacingX, z = z))
            }
        }
    }

    fun resetMatch() {
        scoreEngine.reset()
        spawnRack()
        particles.clear()
        ballActive = false
        ballX = aimX
        ballZ = 0f
        ballVx = 0f
        ballVz = 0f
        frameScores = List(10) { null }
        currentTotal = 0
        frameBanner = ""
        finished = false
    }

    LaunchedEffect(Unit) { spawnRack() }

    fun throwBall(releasePower: Float = power, releaseSpin: Float = spin) {
        if (ballActive || finished) return
        showTutorial = false
        ballActive = true
        rollTimer = 0f
        pinsAtRollStart = pins.count { !it.fallen }
        ballX = aimX.coerceIn(-0.78f, 0.78f)
        ballZ = 0.02f
        ballSpin = releaseSpin.coerceIn(-1f, 1f)
        val speedScale = 0.62f + releasePower.coerceIn(0.3f, 1f) * 0.62f
        ballVx = (-headPose.rollDeg * 0.008f) + ballSpin * 0.04f
        ballVz = speedScale
        onHitHaptic()
        audio.playDirectionalSfx(
            freqStart = 180.0,
            freqEnd = 90.0,
            durationMs = 180,
            sourceAzimuthDeg = aimX * 28f,
            headYawDeg = headPose.yawDeg,
            enabled = soundEnabled,
            reverbMix = reverbMix,
            preset = roomPreset,
        )
    }

    // Optional hands-free pinch release
    LaunchedEffect(handCursor.isDetected, handCursor.isPinching, handCursor.normX) {
        if (handCursor.isDetected && !ballActive && !finished) {
            aimX = ((handCursor.normX - 0.5f) * 1.4f).coerceIn(-0.75f, 0.75f)
            if (handCursor.isPinching && !wasPinching) {
                throwBall(0.84f, ((handCursor.normX - 0.5f) * -0.7f))
            }
            wasPinching = handCursor.isPinching
        }
    }

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNs == 0L) {
                    lastNs = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                animTime += dt

                // Update particles
                val dead = mutableListOf<BowlParticle>()
                for (p in particles) {
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.vy += 0.45f * dt
                    p.life -= dt * 1.9f
                    if (p.life <= 0f) dead.add(p)
                }
                particles.removeAll(dead)

                if (!ballActive) return@withFrameNanos
                rollTimer += dt
                val curvePull = ballSpin * (0.28f + difficulty.multiplier * 0.14f) * (ballZ * ballZ)
                ballVx += curvePull * dt
                ballX += ballVx * dt
                ballZ += ballVz * dt

                // Gutter drop
                if (abs(ballX) > 0.90f) {
                    ballX = ballX.coerceIn(-0.98f, 0.98f)
                    ballVx *= 0.2f
                } else {
                    // Pin collisions with real chain scatter
                    val ballRadiusX = 0.095f
                    val ballRadiusZ = 0.026f
                    for (pin in pins) {
                        if (pin.fallen) continue
                        val dx = (pin.x - ballX) / ballRadiusX
                        val dz = (pin.z - ballZ) / ballRadiusZ
                        val dist = hypot(dx, dz)
                        if (dist < 1.35f) {
                            pin.fallen = true
                            val push = 1.6f + Random.nextFloat() * 0.8f
                            pin.vx = (pin.x - ballX) * 6.5f + ballVx * 0.8f + (Random.nextFloat() - 0.5f) * 1.1f
                            pin.vz = push * 0.26f
                            onHitHaptic()
                            repeat(6) {
                                val a = Random.nextFloat() * 6.28f
                                val sp = 0.18f + Random.nextFloat() * 0.42f
                                particles.add(BowlParticle(0.5f + pin.x * 0.14f, 0.34f, cos(a) * sp, sin(a) * sp - 0.1f, 1f, theme.accent))
                            }
                            audio.playDirectionalSfx(
                                freqStart = 580.0 + pin.id * 22.0,
                                freqEnd = 220.0,
                                durationMs = 130,
                                sourceAzimuthDeg = pin.x * 35f,
                                headYawDeg = headPose.yawDeg,
                                enabled = soundEnabled,
                                reverbMix = reverbMix,
                                preset = roomPreset,
                            )
                        }
                    }
                }

                // Pin-to-pin scatter physics
                for (i in pins.indices) {
                    val p = pins[i]
                    if (p.fallen) {
                        p.x += p.vx * dt
                        p.z += p.vz * dt
                        p.tilt = (p.tilt + dt * 5.2f).coerceAtMost(1.5f)
                        for (j in pins.indices) {
                            if (i == j) continue
                            val q = pins[j]
                            if (q.fallen) continue
                            val dx = (q.x - p.x) / 0.12f
                            val dz = (q.z - p.z) / 0.032f
                            if (hypot(dx, dz) < 1.15f) {
                                q.fallen = true
                                q.vx = (q.x - p.x) * 4.5f + p.vx * 0.65f
                                q.vz = (q.z - p.z) * 1.2f + p.vz * 0.65f
                                repeat(4) {
                                    particles.add(BowlParticle(0.5f + q.x * 0.14f, 0.34f, (Random.nextFloat() - 0.5f) * 0.4f, -0.25f * Random.nextFloat(), 0.85f, SunriseGold))
                                }
                            }
                        }
                    }
                }

                if (ballZ > 1.08f || rollTimer > 3.6f) {
                    ballActive = false
                    val standing = pins.count { !it.fallen }
                    val knocked = (pinsAtRollStart - standing).coerceIn(0, pinsAtRollStart)
                    scoreEngine.recordRoll(knocked)
                    frameScores = scoreEngine.frameScores()
                    currentTotal = scoreEngine.totalScore()
                    frameBanner = when {
                        knocked == 10 && pinsAtRollStart == 10 -> UiCopy.t(lang, "STRIKE!", "স্ট্রাইক!")
                        standing == 0 -> UiCopy.t(lang, "SPARE!", "স্পেয়ার!")
                        knocked == 0 -> {
                            onHazardHaptic()
                            UiCopy.t(lang, "Gutter", "গাটার")
                        }
                        else -> UiCopy.t(lang, "$knocked Pins", "$knocked পিন")
                    }
                    if (knocked == 10 || standing == 0) {
                        audio.playDirectionalSfx(660.0, 1046.0, 320, 0f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                    }
                    if (scoreEngine.isComplete()) {
                        finished = true
                        onFinish(currentTotal)
                    } else if (scoreEngine.shouldResetRackAfterLastRoll()) {
                        spawnRack()
                    } else {
                        pins.removeAll { it.fallen }
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Theme switcher strip (5 distinct original environments)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BowlingTheme.entries.forEach { t ->
                val selected = t == theme
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) t.accent.copy(alpha = 0.25f) else GlassSurfaceHigh,
                    border = BorderStroke(1.dp, if (selected) t.accent else GlassBorder),
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { theme = t },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(
                            text = if (isBn) t.labelBn else t.labelEn,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) t.accent else IceWhite,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // 10-frame scoreboard
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            frameScores.forEachIndexed { idx, fs ->
                val active = idx == scoreEngine.currentFrameIndex() && !finished
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) theme.accent.copy(alpha = 0.22f) else VoidBlack.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, if (active) theme.accent else GlassBorder),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(34.dp).padding(vertical = 4.dp),
                    ) {
                        Text("${idx + 1}", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        Text(fs?.toString() ?: "·", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = theme.accent.copy(alpha = 0.28f),
                border = BorderStroke(1.dp, theme.accent),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(48.dp).padding(vertical = 4.dp),
                ) {
                    Text(UiCopy.t(lang, "TOT", "মোট"), fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = theme.accent)
                    Text("$currentTotal", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                }
            }
        }

        // Main 3D perspective lane canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .pointerInput(ballActive, finished) {
                    detectDragGestures(
                        onDragEnd = {
                            if (!ballActive && !finished) throwBall(power, spin)
                        },
                    ) { change, dragAmount ->
                        if (ballActive || finished) return@detectDragGestures
                        aimX = ((change.position.x / size.width - 0.5f) * 1.6f).coerceIn(-0.75f, 0.75f)
                        spin = (spin + dragAmount.x / size.width * 2.4f).coerceIn(-1f, 1f)
                        power = (power - dragAmount.y / size.height * 1.4f).coerceIn(0.45f, 1f)
                    }
                }
                .pointerInput(ballActive, finished) {
                    detectTapGestures { offset ->
                        if (!ballActive && !finished) {
                            aimX = ((offset.x / size.width - 0.5f) * 1.5f).coerceIn(-0.75f, 0.75f)
                            throwBall(power, spin)
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val pxShift = (-headPose.yawDeg * 0.6f).coerceIn(-34f, 34f)
                val horizonY = h * 0.28f

                // Backdrop gradient
                drawRect(Brush.verticalGradient(listOf(theme.skyTop, theme.skyMid, VoidBlack)))

                // Original themed background details per BowlingTheme
                drawBowlingThemeDecor(theme, animTime, pxShift, horizonY)

                // Perspective bowling lane trapezoid
                val topHalfW = w * 0.17f
                val botHalfW = w * 0.45f
                val cxTop = w * 0.5f + pxShift * 0.35f
                val cxBot = w * 0.5f

                // Outer gutters
                val gutterPath = Path().apply {
                    moveTo(cxTop - topHalfW * 1.24f, horizonY)
                    lineTo(cxTop + topHalfW * 1.24f, horizonY)
                    lineTo(cxBot + botHalfW * 1.18f, h)
                    lineTo(cxBot - botHalfW * 1.18f, h)
                    close()
                }
                drawPath(gutterPath, theme.gutterColor)

                // Glowing lane rails
                drawLine(theme.accent, Offset(cxTop - topHalfW * 1.24f, horizonY), Offset(cxBot - botHalfW * 1.18f, h), strokeWidth = 5f)
                drawLine(theme.accent, Offset(cxTop + topHalfW * 1.24f, horizonY), Offset(cxBot + botHalfW * 1.18f, h), strokeWidth = 5f)

                // Lane surface
                val lanePath = Path().apply {
                    moveTo(cxTop - topHalfW, horizonY)
                    lineTo(cxTop + topHalfW, horizonY)
                    lineTo(cxBot + botHalfW, h)
                    lineTo(cxBot - botHalfW, h)
                    close()
                }
                drawPath(
                    lanePath,
                    Brush.verticalGradient(listOf(theme.laneBase.copy(alpha = 0.85f), theme.laneBase)),
                )

                // Wood/neon planks converging toward horizon
                for (i in -4..4) {
                    val f = i / 5f
                    drawLine(
                        color = theme.accent.copy(alpha = if (i == 0) 0.36f else 0.14f),
                        start = Offset(cxTop + f * topHalfW, horizonY),
                        end = Offset(cxBot + f * botHalfW, h),
                        strokeWidth = if (i == 0) 3f else 1.5f,
                    )
                }

                // Aim chevron arrow preview
                if (!ballActive && !finished) {
                    val aimStartX = cxBot + aimX * botHalfW * 0.9f
                    val aimEndX = cxTop + (aimX + spin * 0.25f) * topHalfW * 0.9f
                    drawLine(
                        color = theme.accent.copy(alpha = 0.72f),
                        start = Offset(aimStartX, h * 0.86f),
                        end = Offset(aimEndX, horizonY + (h - horizonY) * 0.12f),
                        strokeWidth = 5f,
                    )
                }

                // Helper mapping lane (x in [-1..1], z in [0..1]) -> screen
                fun proj(lx: Float, lz: Float): Pair<Offset, Float> {
                    val depth = (1f - lz).coerceIn(0f, 1.05f)
                    val p = depth * depth * 0.75f + depth * 0.25f
                    val y = horizonY + (h * 0.90f - horizonY) * p
                    val cx = cxTop + (cxBot - cxTop) * p
                    val halfW = topHalfW + (botHalfW - topHalfW) * p
                    val scale = 0.38f + p * 0.82f
                    return Offset(cx + lx * halfW, y) to scale
                }

                // Draw pins sorted back-to-front
                pins.sortedByDescending { it.z }.forEach { pin ->
                    val (pos, s) = proj(pin.x, pin.z)
                    val pw = 18f * s
                    val ph = 52f * s
                    val tiltShift = sin(pin.tilt) * ph * 0.75f
                    val pinTopY = pos.y - cos(pin.tilt) * ph
                    drawOval(Color.Black.copy(alpha = 0.32f), Offset(pos.x - pw * 0.9f, pos.y - 4f), Size(pw * 1.8f, 8f * s))
                    drawRoundRect(
                        color = theme.pinTint,
                        topLeft = Offset(pos.x - pw * 0.45f + tiltShift * 0.5f, pinTopY),
                        size = Size(pw * 0.9f, (pos.y - pinTopY).coerceAtLeast(8f)),
                        cornerRadius = CornerRadius(pw * 0.45f, pw * 0.45f),
                    )
                    drawLine(
                        color = CoralAlert,
                        start = Offset(pos.x - pw * 0.4f + tiltShift * 0.35f, pinTopY + ph * 0.28f * cos(pin.tilt)),
                        end = Offset(pos.x + pw * 0.4f + tiltShift * 0.35f, pinTopY + ph * 0.28f * cos(pin.tilt)),
                        strokeWidth = 4f * s,
                    )
                }

                // Draw bowling ball
                val (bPos, bScale) = proj(if (ballActive) ballX else aimX, if (ballActive) ballZ else 0.04f)
                val br = 36f * bScale
                drawOval(Color.Black.copy(alpha = 0.38f), Offset(bPos.x - br * 0.9f, bPos.y + br * 0.35f), Size(br * 1.8f, br * 0.45f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(theme.accent, theme.secondary, Color(0xFF0A0A14)),
                        center = Offset(bPos.x - br * 0.28f, bPos.y - br * 0.28f),
                        radius = br * 1.3f,
                    ),
                    radius = br,
                    center = bPos,
                )
                drawCircle(IceWhite.copy(alpha = 0.45f), radius = br * 0.24f, center = Offset(bPos.x - br * 0.32f, bPos.y - br * 0.32f))

                // Particles
                particles.forEach { p ->
                    drawCircle(p.color.copy(alpha = p.life.coerceIn(0f, 1f)), 8f * p.life.coerceIn(0.2f, 1f), Offset(p.x * w, p.y * h))
                }
            }

            if (frameBanner.isNotEmpty() && !finished) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VoidBlack.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, theme.accent),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp),
                ) {
                    Text(
                        text = frameBanner,
                        fontFamily = SpatialDisplayFamily,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = theme.accent,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                    )
                }
            }

            if (showTutorial && !ballActive && !finished) {
                VrGlassCard(
                    borderColor = theme.accent,
                    backgroundAlpha = 0.88f,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = UiCopy.t(
                                lang,
                                "Drag forward to aim, curve & roll — or tap lane / pinch hand!",
                                "লক্ষ্য ঠিক করতে ড্র্যাগ করে ছেড়ে দিন অথবা লেনে ট্যাপ/পিঞ্চ করুন!",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = IceWhite,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { showTutorial = false },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = VoidBlack),
                        ) { Text(UiCopy.t(lang, "OK", "ঠিক আছে")) }
                    }
                }
            }

            if (finished) {
                VrGlassCard(
                    borderColor = EmeraldLive,
                    backgroundAlpha = 0.92f,
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.84f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = UiCopy.t(lang, "Game Complete!", "গেম শেষ!"),
                            fontFamily = SpatialDisplayFamily,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = IceWhite,
                        )
                        Text(
                            text = UiCopy.t(lang, "Final Score: $currentTotal / 300", "মোট স্কোর: $currentTotal / ৩০০"),
                            fontFamily = SpatialMonoFamily,
                            style = MaterialTheme.typography.titleLarge,
                            color = theme.accent,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = { resetMatch() },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = VoidBlack),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(UiCopy.t(lang, "Bowl Again", "আবার খেলুন"), fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // Quick action bar for spin / roll / reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { spin = (spin - 0.3f).coerceIn(-1f, 1f) },
                colors = ButtonDefaults.buttonColors(containerColor = GlassSurfaceHigh, contentColor = IceWhite),
            ) { Text("↺") }
            Button(
                onClick = { throwBall(power, spin) },
                enabled = !ballActive && !finished,
                colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = VoidBlack),
                modifier = Modifier.weight(1f),
            ) { Text(UiCopy.t(lang, "ROLL BALL", "বল ছুড়ুন"), fontWeight = FontWeight.Bold) }
            Button(
                onClick = { spin = (spin + 0.3f).coerceIn(-1f, 1f) },
                colors = ButtonDefaults.buttonColors(containerColor = GlassSurfaceHigh, contentColor = IceWhite),
            ) { Text("↻") }
            Button(
                onClick = { resetMatch() },
                colors = ButtonDefaults.buttonColors(containerColor = GlassSurfaceHigh, contentColor = MistGrey),
            ) { Text(UiCopy.t(lang, "New", "নতুন")) }
        }
    }
}

private fun DrawScope.drawBowlingThemeDecor(
    theme: BowlingTheme,
    t: Float,
    pxShift: Float,
    horizonY: Float,
) {
    val w = size.width
    val h = size.height
    when (theme) {
        BowlingTheme.AQUARIUM -> {
            // Animated bubbles & fish silhouettes behind glass arch
            for (i in 0 until 18) {
                val x = ((i * 97f + pxShift * 0.5f + sin(t + i) * 18f) % w + w) % w
                val y = ((h - (t * (22f + (i % 5) * 8f) + i * 53f) % (horizonY + 40f)))
                drawCircle(Color(0xFF88F4FF).copy(alpha = 0.25f), radius = 3f + (i % 4) * 2f, center = Offset(x, y))
            }
            for (i in 0 until 5) {
                val fx = ((t * (24f + i * 7f) + i * 180f) % (w + 100f)) - 50f
                val fy = 36f + i * (horizonY * 0.16f) + sin(t * 2f + i) * 8f
                drawOval(theme.secondary.copy(alpha = 0.32f), Offset(fx, fy), Size(34f, 14f))
            }
        }
        BowlingTheme.NEON_FOREST -> {
            for (i in 0 until 10) {
                val tx = w * (i / 9f) + pxShift * 0.4f
                drawLine(Color(0xFF0A322C), Offset(tx, 0f), Offset(tx, horizonY), strokeWidth = 14f)
                drawCircle(theme.accent.copy(alpha = 0.22f + 0.08f * sin(t * 2f + i)), radius = 26f, center = Offset(tx, horizonY * (0.28f + (i % 3) * 0.2f)))
            }
        }
        BowlingTheme.COSMIC -> {
            // Aurora ribbon + twinkling stars
            val path = Path().apply {
                moveTo(0f, horizonY * 0.48f)
                for (i in 0..8) {
                    val x = w * i / 8f
                    val y = horizonY * 0.42f + sin(t * 0.9f + i * 0.8f) * 24f
                    lineTo(x, y)
                }
            }
            drawPath(path, theme.accent.copy(alpha = 0.32f), style = Stroke(width = 28f))
            drawPath(path, theme.secondary.copy(alpha = 0.22f), style = Stroke(width = 12f))
            for (i in 0 until 32) {
                val sx = (i * 73f + pxShift * 0.25f) % w
                val sy = (i * 41f) % horizonY
                drawCircle(Color.White.copy(alpha = 0.35f + 0.4f * abs(sin(t * 2f + i))), radius = 1.6f + (i % 2), center = Offset(sx, sy))
            }
        }
        BowlingTheme.DRAGON_TEMPLE -> {
            // Hanging lanterns swaying gently
            for (i in 0 until 6) {
                val lx = w * (0.1f + i * 0.16f) + sin(t * 1.4f + i) * 6f
                val ly = 36f + (i % 2) * 28f
                drawLine(SunriseGold.copy(alpha = 0.5f), Offset(lx, 0f), Offset(lx, ly), strokeWidth = 2f)
                drawOval(Color(0xFFFF5252).copy(alpha = 0.85f), Offset(lx - 14f, ly), Size(28f, 36f))
                drawCircle(SunriseGold.copy(alpha = 0.26f), radius = 34f, center = Offset(lx, ly + 18f))
            }
        }
        BowlingTheme.NEON_LUXURY -> {
            // Neon concentric arches
            for (k in 1..4) {
                val rx = w * (0.16f + k * 0.11f)
                val ry = horizonY * (0.35f + k * 0.22f)
                drawArc(
                    color = (if (k % 2 == 0) theme.accent else theme.secondary).copy(alpha = 0.32f + 0.12f * sin(t * 2.5f + k)),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.5f - rx + pxShift * 0.3f, horizonY - ry * 0.9f),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 5f),
                )
            }
        }
    }
}
