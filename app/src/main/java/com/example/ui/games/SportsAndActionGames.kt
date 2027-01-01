package com.example.ui.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ArcadeDifficulty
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
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialDisplayFamily
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun BasketballGame(
    difficulty: ArcadeDifficulty,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val audio = remember { SpatialAudioEngine() }
    var timeLeft by remember { mutableFloatStateOf(60f) }
    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var hoopX by remember { mutableFloatStateOf(0.5f) }
    var ballActive by remember { mutableStateOf(false) }
    var bx by remember { mutableFloatStateOf(0.5f) }
    var by by remember { mutableFloatStateOf(0.84f) }
    var vx by remember { mutableFloatStateOf(0f) }
    var vy by remember { mutableFloatStateOf(0f) }
    var t by remember { mutableFloatStateOf(0f) }
    var shotDragStart by remember { mutableStateOf<Offset?>(null) }

    fun reset() {
        timeLeft = 60f; score = 0; streak = 0; finished = false
        ballActive = false; bx = 0.5f; by = 0.84f
    }

    LaunchedEffect(finished) {
        var lastNs = 0L
        while (!finished) {
            withFrameNanos { now ->
                if (lastNs == 0L) { lastNs = now; return@withFrameNanos }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                t += dt
                timeLeft = (timeLeft - dt).coerceAtLeast(0f)
                if (timeLeft <= 0f) { finished = true; onFinish(score); return@withFrameNanos }
                hoopX = 0.5f + sin(t * (0.55f + difficulty.multiplier * 0.45f)) * 0.25f
                if (ballActive) {
                    bx += vx * dt
                    by += vy * dt
                    vy += 1.55f * dt
                    if (vy > 0f && abs(by - 0.28f) < 0.045f && abs(bx - hoopX) < 0.095f) {
                        streak++
                        score += 2 + streak.coerceAtMost(5)
                        onHitHaptic()
                        audio.playDirectionalSfx(520.0, 960.0, 180, (hoopX - 0.5f) * 35f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                        ballActive = false; bx = 0.5f; by = 0.84f
                    } else if (by > 1.05f || bx < -0.1f || bx > 1.1f) {
                        streak = 0
                        ballActive = false; bx = 0.5f; by = 0.84f
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${timeLeft.toInt()}s  •  ${UiCopy.t(lang, "Streak", "স্ট্রিক")} ${streak}x", fontFamily = SpatialMonoFamily, color = SunriseGold)
            Text("${UiCopy.t(lang, "Score", "স্কোর")}: $score", fontFamily = SpatialMonoFamily, color = EmeraldLive, fontWeight = FontWeight.Bold)
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).pointerInput(finished, ballActive) {
                detectDragGestures(
                    onDragStart = { shotDragStart = it },
                    onDragEnd = {
                        val s = shotDragStart
                        if (s != null && !ballActive && !finished) {
                            ballActive = true
                            bx = 0.5f; by = 0.84f
                            vx = 0f
                            vy = -1.25f
                        }
                        shotDragStart = null
                    },
                ) { change, _ ->
                    val s = shotDragStart ?: return@detectDragGestures
                    if (!ballActive && !finished && (s.y - change.position.y) > 45f) {
                        val dx = (change.position.x - s.x) / size.width
                        val dy = (s.y - change.position.y) / size.height
                        ballActive = true
                        bx = 0.5f; by = 0.84f
                        vx = (dx * 2.2f).coerceIn(-0.9f, 0.9f)
                        vy = (-1.1f - dy * 0.9f).coerceIn(-1.65f, -1.05f)
                        shotDragStart = null
                    }
                }
            },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                drawRect(Brush.verticalGradient(listOf(Color(0xFF1A2238), Color(0xFF2B2017), VoidBlack)))
                val hx = hoopX * w; val hy = h * 0.28f
                drawRoundRect(IceWhite, Offset(hx - 62f, hy - 64f), Size(124f, 78f), CornerRadius(8f, 8f), style = Stroke(width = 6f))
                drawLine(CoralAlert, Offset(hx - 40f, hy), Offset(hx + 40f, hy), strokeWidth = 9f)
                // Net lines
                for (i in -2..2) drawLine(IceWhite.copy(alpha = 0.5f), Offset(hx + i * 16f, hy), Offset(hx + i * 10f, hy + 42f), strokeWidth = 2f)
                val br = if (ballActive) (24f + by * 16f) else 38f
                drawCircle(Color(0xFFFF7A1F), br, Offset(bx * w, by * h))
                drawCircle(Color(0xFF3E1F08), br, Offset(bx * w, by * h), style = Stroke(width = 3f))
            }
            if (finished) GameOverCard(UiCopy.t(lang, "Buzzer!", "সময় শেষ!"), "$score ${UiCopy.t(lang, "pts", "পয়েন্ট")}", SunriseGold) { reset() }
        }
        Button(
            onClick = { if (!ballActive && !finished) { ballActive = true; bx = 0.5f; by = 0.84f; vx = (hoopX - 0.5f) * 1.15f; vy = -1.32f } },
            colors = ButtonDefaults.buttonColors(containerColor = SunriseGold, contentColor = VoidBlack),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(UiCopy.t(lang, "SHOOT BALL", "বল ছুড়ুন"), fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun BoxingGame(
    difficulty: ArcadeDifficulty,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
    onHazardHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val audio = remember { SpatialAudioEngine() }
    var playerHp by remember { mutableIntStateOf(100) }
    var botHp by remember { mutableIntStateOf(100) }
    var score by remember { mutableIntStateOf(0) }
    var round by remember { mutableIntStateOf(1) }
    var botState by remember { mutableIntStateOf(0) } // 0=idle,1=telegraph,2=punch
    var botTimer by remember { mutableFloatStateOf(1.6f) }
    var blocking by remember { mutableStateOf(false) }
    var flash by remember { mutableFloatStateOf(0f) }
    var finished by remember { mutableStateOf(false) }

    fun reset() {
        playerHp = 100; botHp = 100; score = 0; round = 1; botState = 0; botTimer = 1.6f; finished = false
    }

    LaunchedEffect(finished) {
        var lastNs = 0L
        while (!finished) {
            withFrameNanos { now ->
                if (lastNs == 0L) { lastNs = now; return@withFrameNanos }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                flash = (flash - dt * 3f).coerceAtLeast(0f)
                botTimer -= dt * difficulty.multiplier
                if (botTimer <= 0f) {
                    when (botState) {
                        0 -> { botState = 1; botTimer = 0.65f }
                        1 -> {
                            botState = 2; botTimer = 0.4f
                            if (!blocking) {
                                playerHp = (playerHp - 14).coerceAtLeast(0)
                                flash = 1f
                                onHazardHaptic()
                                if (playerHp <= 0) { finished = true; onFinish(score) }
                            } else {
                                score += 15
                            }
                        }
                        else -> { botState = 0; botTimer = 1.3f + Random.nextFloat() * 0.7f }
                    }
                }
            }
        }
    }

    fun punch(isHook: Boolean) {
        if (finished) return
        val dmg = if (isHook) 14 else 9
        botHp = (botHp - dmg).coerceAtLeast(0)
        score += dmg * 3
        onHitHaptic()
        audio.playDirectionalSfx(200.0, 65.0, 120, if (isHook) -18f else 18f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
        if (botHp <= 0) {
            score += 200
            round++
            botHp = 100 + (round - 1) * 20
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${UiCopy.t(lang, "YOU", "আপনি")}: $playerHp HP", fontFamily = SpatialMonoFamily, color = EmeraldLive)
            Text("R$round  •  $score", fontFamily = SpatialMonoFamily, color = SunriseGold, fontWeight = FontWeight.Bold)
            Text("${UiCopy.t(lang, "BOT", "বট")}: $botHp HP", fontFamily = SpatialMonoFamily, color = CoralAlert)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).pointerInput(finished) {
            detectTapGestures { offset -> punch(offset.x < size.width / 2f) }
        }) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                drawRect(Brush.verticalGradient(listOf(Color(0xFF1A0D18), Color(0xFF28121A), VoidBlack)))
                // Ring ropes
                for (i in 1..3) drawLine(CoralAlert.copy(alpha = 0.45f), Offset(0f, h * (0.28f + i * 0.14f)), Offset(w, h * (0.28f + i * 0.14f)), strokeWidth = 5f)
                // Opponent silhouette
                val cx = w * 0.5f; val cy = h * 0.46f
                val headCol = if (botState == 1) SunriseGold else if (botState == 2) CoralAlert else IceWhite.copy(alpha = 0.85f)
                drawCircle(headCol, 58f, Offset(cx, cy - 58f))
                drawRoundRect(AuroraViolet.copy(alpha = 0.8f), Offset(cx - 72f, cy + 4f), Size(144f, 150f), CornerRadius(32f, 32f))
                val gloveOffset = if (botState == 2) 50f else 0f
                drawCircle(CoralAlert, 34f, Offset(cx - 76f, cy - 12f + gloveOffset))
                drawCircle(CoralAlert, 34f, Offset(cx + 76f, cy - 12f + gloveOffset))
                if (flash > 0f) drawRect(CoralAlert.copy(alpha = flash * 0.35f))
            }
            if (finished) GameOverCard(UiCopy.t(lang, "Knockout!", "নকআউট!"), "$score", CoralAlert) { reset() }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { punch(false) }, colors = ButtonDefaults.buttonColors(containerColor = AirCyan, contentColor = VoidBlack), modifier = Modifier.weight(1f)) { Text(UiCopy.t(lang, "JAB", "জ্যাব")) }
            Button(onClick = { blocking = !blocking }, colors = ButtonDefaults.buttonColors(containerColor = if (blocking) EmeraldLive else Color(0xFF233040), contentColor = if (blocking) VoidBlack else IceWhite), modifier = Modifier.weight(1f)) { Text(UiCopy.t(lang, if (blocking) "GUARD ON" else "GUARD", if (blocking) "গার্ড চালু" else "গার্ড")) }
            Button(onClick = { punch(true) }, colors = ButtonDefaults.buttonColors(containerColor = CoralAlert, contentColor = VoidBlack), modifier = Modifier.weight(1f)) { Text(UiCopy.t(lang, "HOOK", "হুক")) }
        }
    }
}

@Composable
fun TableTennisGame(
    difficulty: ArcadeDifficulty,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val audio = remember { SpatialAudioEngine() }
    var pScore by remember { mutableIntStateOf(0) }
    var aiScore by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var px by remember { mutableFloatStateOf(0.5f) }
    var aix by remember { mutableFloatStateOf(0.5f) }
    var bx by remember { mutableFloatStateOf(0.5f) }
    var by by remember { mutableFloatStateOf(0.5f) }
    var vx by remember { mutableFloatStateOf(0.32f) }
    var vy by remember { mutableFloatStateOf(0.52f) }

    fun reset() { pScore = 0; aiScore = 0; bx = 0.5f; by = 0.5f; vx = 0.3f; vy = 0.52f; finished = false }

    LaunchedEffect(finished) {
        var lastNs = 0L
        while (!finished) {
            withFrameNanos { now ->
                if (lastNs == 0L) { lastNs = now; return@withFrameNanos }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                bx += vx * dt; by += vy * dt
                if (bx < 0.08f || bx > 0.92f) vx = -vx
                aix += (bx - aix) * (2.6f * difficulty.multiplier * dt)
                if (by < 0.17f && abs(bx - aix) < 0.14f && vy < 0f) {
                    vy = abs(vy) * 1.03f
                    audio.playDirectionalSfx(620.0, 480.0, 60, (bx - 0.5f) * 30f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                }
                if (by > 0.82f && abs(bx - px) < 0.16f && vy > 0f) {
                    vy = -abs(vy) * 1.03f
                    vx = (bx - px) * 2.6f
                    onHitHaptic()
                    audio.playDirectionalSfx(740.0, 540.0, 60, (bx - 0.5f) * 30f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                }
                if (by < 0.06f) { pScore++; bx = 0.5f; by = 0.5f; vy = 0.52f }
                if (by > 0.96f) { aiScore++; bx = 0.5f; by = 0.5f; vy = -0.52f }
                if (pScore >= 11 || aiScore >= 11) { finished = true; onFinish(pScore * 30 + (pScore - aiScore).coerceAtLeast(0) * 20) }
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${UiCopy.t(lang, "YOU", "আপনি")}: $pScore", fontFamily = SpatialMonoFamily, color = AirCyan, fontWeight = FontWeight.Bold)
            Text("First to 11", fontFamily = SpatialMonoFamily, color = MistGrey)
            Text("AI: $aiScore", fontFamily = SpatialMonoFamily, color = CoralAlert, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).pointerInput(Unit) {
            detectDragGestures { change, _ -> px = (change.position.x / size.width).coerceIn(0.12f, 0.88f) }
        }) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                drawRect(Color(0xFF0A4D73))
                drawRect(IceWhite, Offset(w * 0.05f, h * 0.08f), Size(w * 0.9f, h * 0.84f), style = Stroke(width = 5f))
                drawLine(IceWhite.copy(alpha = 0.6f), Offset(w * 0.5f, h * 0.08f), Offset(w * 0.5f, h * 0.92f), strokeWidth = 3f)
                drawLine(AirCyan.copy(alpha = 0.85f), Offset(w * 0.05f, h * 0.5f), Offset(w * 0.95f, h * 0.5f), strokeWidth = 6f)
                drawRoundRect(CoralAlert, Offset(aix * w - 58f, h * 0.14f - 10f), Size(116f, 20f), CornerRadius(10f, 10f))
                drawRoundRect(AirCyan, Offset(px * w - 66f, h * 0.85f - 10f), Size(132f, 20f), CornerRadius(10f, 10f))
                drawCircle(SunriseGold, 15f, Offset(bx * w, by * h))
            }
            if (finished) GameOverCard(if (pScore > aiScore) UiCopy.t(lang, "Victory!", "জয়!") else UiCopy.t(lang, "Match Over", "ম্যাচ শেষ"), "$pScore - $aiScore", AirCyan) { reset() }
        }
    }
}

@Composable
fun FishingGame(
    difficulty: ArcadeDifficulty,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val audio = remember { SpatialAudioEngine() }
    var state by remember { mutableIntStateOf(0) } // 0=idle,1=waiting,2=bite!
    var timer by remember { mutableFloatStateOf(0f) }
    var score by remember { mutableIntStateOf(0) }
    var caught by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(UiCopy.t(lang, "Cast your line!", "ছিপ ফেলুন!")) }
    var animT by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(state) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNs == 0L) { lastNs = now; return@withFrameNanos }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                animT += dt
                if (state == 1) {
                    timer -= dt
                    if (timer <= 0f) {
                        state = 2
                        timer = (1.6f / difficulty.multiplier).coerceAtLeast(0.75f)
                        status = UiCopy.t(lang, "BITE! REEL NOW!", "মাছ ধরেছে! টানুন!")
                        onHitHaptic()
                        audio.playDirectionalSfx(620.0, 920.0, 180, 0f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                    }
                } else if (state == 2) {
                    timer -= dt
                    if (timer <= 0f) {
                        state = 0
                        status = UiCopy.t(lang, "Escaped! Cast again.", "ছুটে গেছে! আবার ফেলুন।")
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${UiCopy.t(lang, "Caught", "ধরা")}: $caught", fontFamily = SpatialMonoFamily, color = AirCyan)
            Text("${UiCopy.t(lang, "Score", "স্কোর")}: $score", fontFamily = SpatialMonoFamily, color = EmeraldLive, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).pointerInput(state) {
            detectTapGestures {
                when (state) {
                    0 -> {
                        state = 1; timer = 1.6f + Random.nextFloat() * 2.4f
                        status = UiCopy.t(lang, "Waiting for a bite...", "মাছের অপেক্ষা...")
                    }
                    2 -> {
                        val pts = 40 + Random.nextInt(120)
                        score += pts; caught++; state = 0
                        status = UiCopy.t(lang, "Nice catch! +$pts", "দারুণ! +$pts")
                        onHitHaptic()
                        onFinish(score)
                    }
                    else -> {
                        state = 0
                        status = UiCopy.t(lang, "Too early!", "তাড়াহুড়ো হয়েছে!")
                    }
                }
            }
        }) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0B2C45), Color(0xFF0C5A78), Color(0xFF073B4C))))
                for (i in 0..5) {
                    val y = h * (0.45f + i * 0.08f)
                    drawLine(AirCyan.copy(alpha = 0.2f), Offset(0f, y + sin(animT * 2f + i) * 8f), Offset(w, y - sin(animT * 2f + i) * 8f), strokeWidth = 3f)
                }
                val bobY = h * 0.56f + if (state == 2) sin(animT * 24f) * 18f else sin(animT * 2f) * 6f
                drawLine(IceWhite.copy(alpha = 0.7f), Offset(w * 0.5f, h), Offset(w * 0.5f, bobY), strokeWidth = 2f)
                drawCircle(if (state == 2) CoralAlert else SunriseGold, if (state == 2) 24f else 18f, Offset(w * 0.5f, bobY))
                if (state == 2) drawCircle(AirCyan.copy(alpha = 0.5f), 42f + sin(animT * 14f) * 12f, Offset(w * 0.5f, bobY), style = Stroke(width = 4f))
            }
            Surface(shape = RoundedCornerShape(12.dp), color = VoidBlack.copy(alpha = 0.72f), modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp)) {
                Text(status, color = if (state == 2) SunriseGold else IceWhite, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
            }
        }
    }
}

@Composable
fun SpaceShooterGame(
    difficulty: ArcadeDifficulty,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val audio = remember { SpatialAudioEngine() }
    var shipX by remember { mutableFloatStateOf(0.5f) }
    var score by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var finished by remember { mutableStateOf(false) }
    val enemies = remember { mutableStateListOf<Offset>() }
    val bullets = remember { mutableStateListOf<Offset>() }

    fun reset() { shipX = 0.5f; score = 0; lives = 3; enemies.clear(); bullets.clear(); finished = false }

    LaunchedEffect(finished) {
        var lastNs = 0L
        var spawnT = 0f
        var fireT = 0f
        while (!finished) {
            withFrameNanos { now ->
                if (lastNs == 0L) { lastNs = now; return@withFrameNanos }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                spawnT -= dt; fireT -= dt
                if (spawnT <= 0f) {
                    spawnT = (0.9f / difficulty.multiplier).coerceAtLeast(0.35f)
                    enemies.add(Offset(0.12f + Random.nextFloat() * 0.76f, 0.05f))
                }
                if (fireT <= 0f) {
                    fireT = 0.24f
                    bullets.add(Offset(shipX, 0.80f))
                }
                for (i in bullets.indices.reversed()) {
                    val b = bullets[i].copy(y = bullets[i].y - 1.15f * dt)
                    if (b.y < 0f) bullets.removeAt(i) else bullets[i] = b
                }
                for (i in enemies.indices.reversed()) {
                    val e = enemies[i].copy(y = enemies[i].y + (0.28f * difficulty.multiplier) * dt)
                    var hit = false
                    for (j in bullets.indices.reversed()) {
                        if (hypot(bullets[j].x - e.x, bullets[j].y - e.y) < 0.075f) {
                            bullets.removeAt(j); hit = true; score += 25
                            onHitHaptic()
                            audio.playDirectionalSfx(600.0, 180.0, 70, (e.x - 0.5f) * 35f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                            break
                        }
                    }
                    if (hit) enemies.removeAt(i)
                    else if (e.y > 0.92f) {
                        enemies.removeAt(i); lives--
                        if (lives <= 0) { finished = true; onFinish(score) }
                    } else enemies[i] = e
                }
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("♥".repeat(lives.coerceAtLeast(0)), color = CoralAlert)
            Text("${UiCopy.t(lang, "Score", "স্কোর")}: $score", fontFamily = SpatialMonoFamily, color = AirCyan, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).pointerInput(Unit) {
            detectDragGestures { change, _ -> shipX = (change.position.x / size.width).coerceIn(0.10f, 0.90f) }
        }) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                drawRect(Brush.verticalGradient(listOf(Color(0xFF040512), Color(0xFF100B2A), VoidBlack)))
                enemies.forEach { e ->
                    drawCircle(CoralAlert, 24f, Offset(e.x * w, e.y * h))
                    drawCircle(SunriseGold, 10f, Offset(e.x * w, e.y * h))
                }
                bullets.forEach { b ->
                    drawLine(AirCyan, Offset(b.x * w, b.y * h), Offset(b.x * w, b.y * h + 24f), strokeWidth = 6f)
                }
                val sx = shipX * w; val sy = h * 0.85f
                val ship = Path().apply { moveTo(sx, sy - 28f); lineTo(sx - 24f, sy + 20f); lineTo(sx + 24f, sy + 20f); close() }
                drawPath(ship, EmeraldLive)
            }
            if (finished) GameOverCard(UiCopy.t(lang, "Hull Breached!", "শিপ ধ্বংস!"), "$score", AirCyan) { reset() }
        }
    }
}

@Composable
fun CorridorSimGame(
    mode: String, // "race", "kayak", "drone", "fly"
    difficulty: ArcadeDifficulty,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val audio = remember { SpatialAudioEngine() }
    val accent = when (mode) {
        "kayak" -> Color(0xFF26C6DA)
        "drone" -> AuroraViolet
        "fly" -> SunriseGold
        else -> CoralAlert
    }
    var playerX by remember { mutableFloatStateOf(0.5f) }
    var score by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableFloatStateOf(60f) }
    var finished by remember { mutableStateOf(false) }
    val gates = remember { mutableStateListOf<Triple<Float, Float, Boolean>>() } // x, z, isBonus

    fun reset() { playerX = 0.5f; score = 0; timeLeft = 60f; gates.clear(); finished = false }

    LaunchedEffect(finished) {
        var lastNs = 0L
        var spawnT = 0f
        while (!finished) {
            withFrameNanos { now ->
                if (lastNs == 0L) { lastNs = now; return@withFrameNanos }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                timeLeft = (timeLeft - dt).coerceAtLeast(0f)
                if (timeLeft <= 0f) { finished = true; onFinish(score); return@withFrameNanos }
                playerX = (playerX + headPose.rollDeg * 0.015f * dt).coerceIn(0.12f, 0.88f)
                spawnT -= dt
                if (spawnT <= 0f) {
                    spawnT = (0.85f / difficulty.multiplier).coerceAtLeast(0.45f)
                    gates.add(Triple(0.18f + Random.nextFloat() * 0.64f, 0f, Random.nextFloat() < 0.7f))
                }
                for (i in gates.indices.reversed()) {
                    val g = gates[i].copy(second = gates[i].second + 0.58f * difficulty.multiplier * dt)
                    if (g.second > 0.82f && g.second < 0.94f && abs(g.first - playerX) < 0.14f) {
                        gates.removeAt(i)
                        score += if (g.third) 35 else -15
                        if (score < 0) score = 0
                        onHitHaptic()
                        audio.playDirectionalSfx(if (g.third) 560.0 else 180.0, if (g.third) 860.0 else 90.0, 90, 0f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                    } else if (g.second > 1.1f) {
                        gates.removeAt(i)
                    } else gates[i] = g
                }
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${timeLeft.toInt()}s  •  ${mode.uppercase()}", fontFamily = SpatialMonoFamily, color = accent)
            Text("${UiCopy.t(lang, "Score", "স্কোর")}: $score", fontFamily = SpatialMonoFamily, color = EmeraldLive, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).pointerInput(Unit) {
            detectDragGestures { change, _ -> playerX = (change.position.x / size.width).coerceIn(0.12f, 0.88f) }
        }) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), VoidBlack)))
                drawLine(accent.copy(alpha = 0.4f), Offset(w * 0.40f, h * 0.2f), Offset(w * 0.05f, h), strokeWidth = 4f)
                drawLine(accent.copy(alpha = 0.4f), Offset(w * 0.60f, h * 0.2f), Offset(w * 0.95f, h), strokeWidth = 4f)
                gates.forEach { (gx, gz, bonus) ->
                    val y = h * (0.20f + gz * 0.72f)
                    val x = w * (0.5f + (gx - 0.5f) * (0.25f + gz * 0.75f))
                    val r = 18f + gz * 38f
                    drawCircle(if (bonus) EmeraldLive else CoralAlert, r, Offset(x, y), style = Stroke(width = 8f))
                }
                drawRoundRect(accent, Offset(playerX * w - 40f, h * 0.85f - 18f), Size(80f, 36f), CornerRadius(14f, 14f))
            }
            if (finished) GameOverCard(UiCopy.t(lang, "Run Complete!", "রান শেষ!"), "$score", accent) { reset() }
        }
    }
}

@Composable
fun TargetPracticeGame(
    difficulty: ArcadeDifficulty,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val audio = remember { SpatialAudioEngine() }
    var score by remember { mutableIntStateOf(0) }
    var hits by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableFloatStateOf(45f) }
    var finished by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf(Offset(0.5f, 0.5f)) }

    fun reset() { score = 0; hits = 0; timeLeft = 45f; finished = false }

    LaunchedEffect(finished) {
        var lastNs = 0L
        var jumpT = 1.6f
        while (!finished) {
            withFrameNanos { now ->
                if (lastNs == 0L) { lastNs = now; return@withFrameNanos }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                timeLeft = (timeLeft - dt).coerceAtLeast(0f)
                jumpT -= dt * difficulty.multiplier
                if (jumpT <= 0f) {
                    jumpT = 1.5f
                    target = Offset(0.16f + Random.nextFloat() * 0.68f, 0.16f + Random.nextFloat() * 0.68f)
                }
                if (timeLeft <= 0f) { finished = true; onFinish(score) }
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${timeLeft.toInt()}s  •  ${UiCopy.t(lang, "Hits", "হিট")}: $hits", fontFamily = SpatialMonoFamily, color = SunriseGold)
            Text("$score", fontFamily = SpatialMonoFamily, color = EmeraldLive, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).pointerInput(finished) {
            detectTapGestures { offset ->
                if (finished) return@detectTapGestures
                val nx = offset.x / size.width; val ny = offset.y / size.height
                val d = hypot(nx - target.x, ny - target.y)
                if (d < 0.12f) {
                    hits++; score += if (d < 0.045f) 50 else 25
                    target = Offset(0.16f + Random.nextFloat() * 0.68f, 0.16f + Random.nextFloat() * 0.68f)
                    onHitHaptic()
                    audio.playDirectionalSfx(720.0, 420.0, 90, 0f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                }
            }
        }) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0E1D2F), VoidBlack)))
                val cx = target.x * size.width; val cy = target.y * size.height
                drawCircle(IceWhite, 52f, Offset(cx, cy))
                drawCircle(CoralAlert, 36f, Offset(cx, cy))
                drawCircle(SunriseGold, 18f, Offset(cx, cy))
            }
            if (finished) GameOverCard(UiCopy.t(lang, "Range Complete!", "সমাপ্ত!"), "$score ($hits hits)", SunriseGold) { reset() }
        }
    }
}

@Composable
internal fun GameOverCard(
    title: String,
    subtitle: String,
    accent: Color,
    onRetry: () -> Unit,
) {
    val lang = LocalLanguage.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        VrGlassCard(borderColor = accent, backgroundAlpha = 0.92f, modifier = Modifier.fillMaxWidth(0.84f)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text(title, fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineSmall, color = IceWhite, fontWeight = FontWeight.Bold)
                Text(subtitle, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.titleLarge, color = accent)
                Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack), modifier = Modifier.fillMaxWidth()) {
                    Text(UiCopy.t(lang, "Play Again", "আবার খেলুন"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
