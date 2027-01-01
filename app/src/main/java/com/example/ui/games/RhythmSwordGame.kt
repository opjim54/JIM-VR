package com.example.ui.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ArcadeDifficulty
import com.example.core.HandCursorState
import com.example.core.HeadPose
import com.example.core.LocalLanguage
import com.example.core.SpatialRoomPreset
import com.example.core.UiCopy
import com.example.engine.SpatialAudioEngine
import com.example.ui.components.VrGlassCard
import com.example.ui.theme.AirCyan
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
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

private data class BeatBlock(
    val id: Long,
    val lane: Int,       // 0..3
    val isRightCrimson: Boolean,
    val arrowDir: Int,   // 0=any/up,1=down,2=left,3=right
    var z: Float,        // 0 (far) -> 1 (hit line) -> 1.2 (missed)
    var sliced: Boolean = false,
    var sliceSplit: Float = 0f,
)

private data class Spark(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val color: Color,
)

/**
 * Dual-saber neon Rhythm Sword arena synchronized to 124 / 136 / 150 BPM synth pulses.
 */
@Composable
fun RhythmSwordGame(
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
    val audio = remember { SpatialAudioEngine() }
    val bpm = when (difficulty) {
        ArcadeDifficulty.EASY -> 124
        ArcadeDifficulty.NORMAL -> 136
        ArcadeDifficulty.HARD -> 150
    }
    val beatSec = 60f / bpm

    var playing by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var maxCombo by remember { mutableIntStateOf(0) }
    var shield by remember { mutableFloatStateOf(1f) }
    var timeLeft by remember { mutableFloatStateOf(60f) }
    var beatFlash by remember { mutableFloatStateOf(0f) }
    var hits by remember { mutableIntStateOf(0) }
    var totalSpawned by remember { mutableIntStateOf(0) }
    var leftSaber by remember { mutableStateOf(Offset(0.32f, 0.78f)) }
    var rightSaber by remember { mutableStateOf(Offset(0.68f, 0.78f)) }

    val blocks = remember { mutableStateListOf<BeatBlock>() }
    val sparks = remember { mutableStateListOf<Spark>() }
    val trailLeft = remember { mutableStateListOf<Offset>() }
    val trailRight = remember { mutableStateListOf<Offset>() }

    fun resetAndStart() {
        blocks.clear()
        sparks.clear()
        trailLeft.clear()
        trailRight.clear()
        score = 0
        combo = 0
        maxCombo = 0
        shield = 1f
        timeLeft = 60f
        hits = 0
        totalSpawned = 0
        finished = false
        playing = true
    }

    fun sliceAt(normX: Float, normY: Float, isRight: Boolean) {
        if (!playing) return
        val hit = blocks.firstOrNull { b ->
            if (b.sliced || b.z < 0.62f || b.z > 1.09f) return@firstOrNull false
            val bx = 0.16f + b.lane * 0.226f
            val by = 0.28f + b.z * 0.56f
            hypot(bx - normX, by - normY) < 0.165f
        } ?: return

        hit.sliced = true
        hits++
        combo++
        if (combo > maxCombo) maxCombo = combo
        val mult = (1 + combo / 6).coerceAtMost(8)
        val colorMatchBonus = if (hit.isRightCrimson == isRight) 10 else 0
        score += (25 + colorMatchBonus) * mult
        shield = (shield + 0.04f).coerceAtMost(1f)
        onHitHaptic()

        val bx = 0.16f + hit.lane * 0.226f
        val by = 0.28f + hit.z * 0.56f
        val col = if (hit.isRightCrimson) CoralAlert else AirCyan
        repeat(10) {
            val a = Random.nextFloat() * 6.28f
            val sp = 0.28f + Random.nextFloat() * 0.55f
            sparks.add(Spark(bx, by, cos(a) * sp, sin(a) * sp, 1f, col))
        }
        audio.playDirectionalSfx(
            freqStart = if (hit.isRightCrimson) 520.0 else 660.0,
            freqEnd = 240.0,
            durationMs = 95,
            sourceAzimuthDeg = (hit.lane - 1.5f) * 26f,
            headYawDeg = headPose.yawDeg,
            enabled = soundEnabled,
            reverbMix = reverbMix,
            preset = roomPreset,
        )
    }

    // Drive active saber from camera hand cursor when detected
    LaunchedEffect(handCursor.isDetected, handCursor.normX, handCursor.normY, playing) {
        if (playing && handCursor.isDetected) {
            val isRight = handCursor.normX >= 0.5f
            val pt = Offset(handCursor.normX, handCursor.normY)
            if (isRight) rightSaber = pt else leftSaber = pt
            sliceAt(handCursor.normX, handCursor.normY, isRight)
        }
    }

    LaunchedEffect(playing, bpm) {
        if (!playing) return@LaunchedEffect
        var lastNs = 0L
        var beatAccum = 0f
        var beatIdx = 0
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
                beatFlash = (beatFlash - dt * 3.8f).coerceAtLeast(0f)
                beatAccum += dt

                if (beatAccum >= beatSec) {
                    beatAccum -= beatSec
                    beatIdx++
                    beatFlash = 1f
                    // Synth kick / hi-hat pulse
                    audio.playDirectionalSfx(
                        freqStart = if (beatIdx % 4 == 0) 140.0 else 108.0,
                        freqEnd = 52.0,
                        durationMs = 70,
                        sourceAzimuthDeg = 0f,
                        headYawDeg = headPose.yawDeg,
                        enabled = soundEnabled,
                        reverbMix = reverbMix * 0.4f,
                        preset = roomPreset,
                        masterVolume = 0.55f,
                    )
                    if (blocks.size < 14) {
                        val lane = Random.nextInt(4)
                        val isRight = lane >= 2
                        blocks.add(
                            BeatBlock(
                                id = nextId++,
                                lane = lane,
                                isRightCrimson = isRight,
                                arrowDir = Random.nextInt(4),
                                z = 0f,
                            ),
                        )
                        totalSpawned++
                    }
                }

                val speed = 0.54f * difficulty.multiplier
                val removeIds = mutableListOf<Long>()
                for (b in blocks) {
                    b.z += speed * dt
                    if (b.sliced) {
                        b.sliceSplit += dt * 1.9f
                        if (b.sliceSplit > 1f) removeIds.add(b.id)
                    } else if (b.z > 1.14f) {
                        removeIds.add(b.id)
                        combo = 0
                        shield = (shield - 0.14f).coerceAtLeast(0f)
                        onHazardHaptic()
                    }
                }
                blocks.removeAll { it.id in removeIds }

                val dead = mutableListOf<Spark>()
                for (s in sparks) {
                    s.x += s.vx * dt
                    s.y += s.vy * dt
                    s.life -= dt * 2.4f
                    if (s.life <= 0f) dead.add(s)
                }
                sparks.removeAll(dead)

                if (trailLeft.size > 10) trailLeft.removeAt(0)
                if (trailRight.size > 10) trailRight.removeAt(0)

                if (timeLeft <= 0f || shield <= 0f) {
                    playing = false
                    finished = true
                    onFinish(score)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // HUD row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "$bpm BPM  •  ${timeLeft.toInt()}s",
                fontFamily = SpatialMonoFamily,
                color = AirCyan,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = "${UiCopy.t(lang, "Combo", "কম্বো")} ${combo}x  •  ${UiCopy.t(lang, "Score", "স্কোর")} $score",
                fontFamily = SpatialMonoFamily,
                color = if (combo >= 6) SunriseGold else IceWhite,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        // Shield bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(VoidBlack.copy(alpha = 0.6f))
                .padding(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(shield.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (shield > 0.35f) EmeraldLive else CoralAlert)
                    .padding(vertical = 3.dp),
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .pointerInput(playing) {
                    detectDragGestures(
                        onDragEnd = {
                            trailLeft.clear()
                            trailRight.clear()
                        },
                    ) { change, _ ->
                        if (!playing) return@detectDragGestures
                        val nx = change.position.x / size.width
                        val ny = change.position.y / size.height
                        val isRight = nx >= 0.5f
                        if (isRight) {
                            rightSaber = Offset(nx, ny)
                            trailRight.add(change.position)
                        } else {
                            leftSaber = Offset(nx, ny)
                            trailLeft.add(change.position)
                        }
                        sliceAt(nx, ny, isRight)
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val pxShift = (-headPose.yawDeg * 0.7f).coerceIn(-30f, 30f)

                drawRect(Brush.verticalGradient(listOf(Color(0xFF040712), Color(0xFF0E0824), Color(0xFF040712))))

                // Pulsing synth tunnel ribs
                for (r in 1..6) {
                    val f = r / 6f
                    val alpha = (0.12f + beatFlash * 0.18f) * (1f - f * 0.4f)
                    val rw = w * (0.28f + f * 0.72f)
                    val rh = h * (0.20f + f * 0.72f)
                    drawRect(
                        color = (if (r % 2 == 0) AirCyan else CoralAlert).copy(alpha = alpha),
                        topLeft = Offset(w * 0.5f - rw * 0.5f + pxShift * (1f - f), h * 0.28f - rh * 0.2f),
                        size = Size(rw, rh),
                        style = Stroke(width = 3f),
                    )
                }

                // 4 beat lanes converging
                val hitY = h * 0.84f
                for (i in 0..4) {
                    val bx = w * (0.05f + i * 0.225f)
                    val tx = w * (0.34f + i * 0.08f) + pxShift * 0.4f
                    drawLine(AirCyan.copy(alpha = 0.28f), Offset(tx, h * 0.28f), Offset(bx, h), strokeWidth = 2f)
                }
                drawLine(SunriseGold.copy(alpha = 0.55f + beatFlash * 0.35f), Offset(0f, hitY), Offset(w, hitY), strokeWidth = 5f)

                // Blocks
                blocks.sortedBy { it.z }.forEach { b ->
                    val p = b.z.coerceIn(0f, 1.2f)
                    val laneNorm = 0.16f + b.lane * 0.226f
                    val centerNorm = 0.5f + (laneNorm - 0.5f) * (0.35f + p * 0.65f)
                    val cx = centerNorm * w + pxShift * (1f - p) * 0.3f
                    val cy = h * (0.28f + p * 0.56f)
                    val sz = (24f + p * 56f)
                    val col = if (b.isRightCrimson) CoralAlert else AirCyan

                    if (!b.sliced) {
                        drawRoundRect(
                            color = col,
                            topLeft = Offset(cx - sz * 0.5f, cy - sz * 0.5f),
                            size = Size(sz, sz),
                            cornerRadius = CornerRadius(12f, 12f),
                        )
                        drawRoundRect(
                            color = IceWhite.copy(alpha = 0.85f),
                            topLeft = Offset(cx - sz * 0.22f, cy - sz * 0.22f),
                            size = Size(sz * 0.44f, sz * 0.18f),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    } else {
                        val split = b.sliceSplit * sz * 0.9f
                        drawRect(col.copy(alpha = (1f - b.sliceSplit).coerceAtLeast(0f)), Offset(cx - sz * 0.5f - split, cy - sz * 0.5f), Size(sz * 0.46f, sz))
                        drawRect(col.copy(alpha = (1f - b.sliceSplit).coerceAtLeast(0f)), Offset(cx + split, cy - sz * 0.5f), Size(sz * 0.46f, sz))
                    }
                }

                // Dual neon sabers
                fun drawSaber(posNorm: Offset, hiltX: Float, col: Color, trail: List<Offset>) {
                    val tip = Offset(posNorm.x * w, posNorm.y * h)
                    val hilt = Offset(hiltX, h + 18f)
                    drawLine(col.copy(alpha = 0.35f), hilt, tip, strokeWidth = 22f, cap = StrokeCap.Round)
                    drawLine(col, hilt, tip, strokeWidth = 10f, cap = StrokeCap.Round)
                    drawLine(IceWhite, hilt, tip, strokeWidth = 4f, cap = StrokeCap.Round)
                    for (i in 1 until trail.size) {
                        drawLine(col.copy(alpha = i.toFloat() / trail.size), trail[i - 1], trail[i], strokeWidth = 12f * (i.toFloat() / trail.size), cap = StrokeCap.Round)
                    }
                }
                drawSaber(leftSaber, w * 0.20f, AirCyan, trailLeft)
                drawSaber(rightSaber, w * 0.80f, CoralAlert, trailRight)

                // Sparks
                sparks.forEach { sp ->
                    drawCircle(sp.color.copy(alpha = sp.life.coerceIn(0f, 1f)), 6f * sp.life.coerceIn(0.2f, 1f), Offset(sp.x * w, sp.y * h))
                }
            }

            if (!playing) {
                val acc = if (totalSpawned > 0) (hits * 100 / totalSpawned) else 100
                VrGlassCard(
                    borderColor = if (finished) EmeraldLive else AirCyan,
                    backgroundAlpha = 0.90f,
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.84f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (finished) UiCopy.t(lang, "Track Complete!", "ট্র্যাক সম্পূর্ণ!") else UiCopy.t(lang, "Rhythm Sword", "রিদম সোর্ড"),
                            fontFamily = SpatialDisplayFamily,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = IceWhite,
                        )
                        Text(
                            text = if (finished) {
                                UiCopy.t(lang, "Score $score • Max Combo ${maxCombo}x • Accuracy $acc%", "স্কোর $score • ম্যাক্স কম্বো ${maxCombo}x • একিউরেসি $acc%")
                            } else {
                                UiCopy.t(lang, "Swipe left cyan & right crimson blocks on the $bpm BPM beat!", "$bpm BPM বিটে বামে সায়ান আর ডানে লাল ব্লক কাটুন!")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistGrey,
                        )
                        Button(
                            onClick = { resetAndStart() },
                            colors = ButtonDefaults.buttonColors(containerColor = AirCyan, contentColor = VoidBlack),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (finished) UiCopy.t(lang, "Play Again", "আবার খেলুন") else UiCopy.t(lang, "Start Beat", "শুরু করুন"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
