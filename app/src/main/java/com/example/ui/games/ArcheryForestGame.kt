package com.example.ui.games

import androidx.compose.foundation.Canvas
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
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private data class FlyingArrow(
    var x: Float,
    var y: Float,
    var z: Float,   // 0 (bow) -> 1 (target)
    var vx: Float,
    var vy: Float,
    var stuck: Boolean = false,
)

/**
 * Forest Archery Range with bow draw tension, wind drift, moving bullseyes & parabolic flight.
 */
@Composable
fun ArcheryForestGame(
    difficulty: ArcadeDifficulty,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    handCursor: HandCursorState,
    onFinish: (score: Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val audio = remember { SpatialAudioEngine() }

    var endlessMode by remember { mutableStateOf(false) }
    var arrowsLeft by remember { mutableIntStateOf(15) }
    var score by remember { mutableIntStateOf(0) }
    var lastHitLabel by remember { mutableStateOf("") }
    var finished by remember { mutableStateOf(false) }
    var aimX by remember { mutableFloatStateOf(0.5f) }
    var aimY by remember { mutableFloatStateOf(0.45f) }
    var drawTension by remember { mutableFloatStateOf(0f) } // 0..1
    var wind by remember { mutableFloatStateOf((Random.nextFloat() - 0.5f) * 0.25f) }
    var targetX by remember { mutableFloatStateOf(0.5f) }
    var targetY by remember { mutableFloatStateOf(0.42f) }
    var t by remember { mutableFloatStateOf(0f) }

    val arrows = remember { mutableStateListOf<FlyingArrow>() }

    fun reset() {
        arrows.clear()
        score = 0
        arrowsLeft = 15
        finished = false
        lastHitLabel = ""
        wind = (Random.nextFloat() - 0.5f) * 0.26f * difficulty.multiplier
    }

    fun looseArrow() {
        if (finished || (!endlessMode && arrowsLeft <= 0)) return
        if (!endlessMode) arrowsLeft--
        val power = drawTension.coerceIn(0.45f, 1f)
        val vx = (aimX - 0.5f) * 0.22f + wind * 0.35f
        val vy = (aimY - 0.55f) * 0.22f - (1f - power) * 0.16f
        arrows.add(FlyingArrow(x = aimX, y = aimY + 0.08f, z = 0f, vx = vx, vy = vy))
        drawTension = 0f
        onHitHaptic()
        audio.playDirectionalSfx(420.0, 180.0, 140, (aimX - 0.5f) * 40f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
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
                t += dt

                // Moving bullseye speed based on difficulty
                targetX = 0.5f + sin(t * (0.45f + difficulty.multiplier * 0.45f)) * 0.24f
                targetY = 0.42f + sin(t * 0.35f) * 0.04f

                for (a in arrows) {
                    if (a.stuck) continue
                    a.z += dt * 1.45f
                    a.x += (a.vx + wind * 0.16f) * dt
                    a.y += (a.vy + a.z * 0.20f) * dt
                    if (a.z >= 1f) {
                        a.stuck = true
                        val d = hypot(a.x - targetX, a.y - targetY)
                        val pts = when {
                            d < 0.036f -> {
                                lastHitLabel = UiCopy.t(lang, "BULLSEYE! +100", "বুলসআই! +১০০")
                                audio.playDirectionalSfx(784.0, 1046.0, 260, 0f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                                100
                            }
                            d < 0.072f -> {
                                lastHitLabel = "+60"
                                60
                            }
                            d < 0.115f -> {
                                lastHitLabel = "+30"
                                30
                            }
                            d < 0.16f -> {
                                lastHitLabel = "+15"
                                15
                            }
                            else -> {
                                lastHitLabel = UiCopy.t(lang, "Miss", "মিস")
                                0
                            }
                        }
                        score += pts
                        wind = (Random.nextFloat() - 0.5f) * 0.28f * difficulty.multiplier
                        if (!endlessMode && arrowsLeft <= 0) {
                            finished = true
                            onFinish(score)
                        }
                    }
                }
                if (arrows.size > 8) arrows.removeAt(0)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            val windDir = if (wind >= 0) "→" else "←"
            Text(
                text = "${UiCopy.t(lang, "Wind", "বাতাস")}: $windDir ${(kotlin.math.abs(wind) * 100).toInt()}  •  ${if (endlessMode) "∞" else "$arrowsLeft"} 🏹",
                fontFamily = SpatialMonoFamily,
                color = SunriseGold,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = "${UiCopy.t(lang, "Score", "স্কোর")}: $score",
                fontFamily = SpatialMonoFamily,
                color = EmeraldLive,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .pointerInput(finished) {
                    detectDragGestures(
                        onDragStart = { start ->
                            aimX = (start.x / size.width).coerceIn(0.08f, 0.92f)
                            aimY = (start.y / size.height).coerceIn(0.14f, 0.78f)
                            drawTension = 0.25f
                        },
                        onDragEnd = { looseArrow() },
                    ) { change, drag ->
                        aimX = (change.position.x / size.width).coerceIn(0.08f, 0.92f)
                        aimY = (change.position.y / size.height).coerceIn(0.14f, 0.78f)
                        drawTension = (drawTension + hypot(drag.x, drag.y) / 280f).coerceIn(0.25f, 1f)
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val pxShift = (-headPose.yawDeg * 0.5f).coerceIn(-28f, 28f)

                // Sunlit forest sky & meadow
                drawRect(Brush.verticalGradient(listOf(Color(0xFF1F4E78), Color(0xFF5FA3C8), Color(0xFF28582B), Color(0xFF183A1C))))

                // Distant pine silhouettes
                for (i in 0 until 9) {
                    val tx = w * (i / 8f) + pxShift * 0.35f
                    val th = h * (0.26f + (i % 3) * 0.08f)
                    val path = Path().apply {
                        moveTo(tx, h * 0.55f - th)
                        lineTo(tx - 38f, h * 0.58f)
                        lineTo(tx + 38f, h * 0.58f)
                        close()
                    }
                    drawPath(path, Color(0xFF14381E))
                }

                // Target stand & concentric bullseye rings
                val tcx = targetX * w + pxShift * 0.25f
                val tcy = targetY * h
                val rMax = minOf(w, h) * 0.16f
                drawLine(Color(0xFF5A3B22), Offset(tcx - rMax * 0.5f, tcy + rMax * 0.5f), Offset(tcx - rMax * 0.85f, h * 0.76f), strokeWidth = 10f)
                drawLine(Color(0xFF5A3B22), Offset(tcx + rMax * 0.5f, tcy + rMax * 0.5f), Offset(tcx + rMax * 0.85f, h * 0.76f), strokeWidth = 10f)
                val ringColors = listOf(IceWhite, Color(0xFF1A222E), Color(0xFF29B6F6), CoralAlert, SunriseGold)
                ringColors.forEachIndexed { idx, c ->
                    val frac = 1f - idx * 0.2f
                    drawCircle(c, rMax * frac, Offset(tcx, tcy))
                }

                // Flying / stuck arrows
                arrows.forEach { a ->
                    val scale = 1f - a.z * 0.65f
                    val ax = a.x * w
                    val ay = a.y * h
                    drawLine(Color(0xFFFFD54F), Offset(ax - 8f * scale, ay + 48f * scale), Offset(ax, ay), strokeWidth = 4f * scale.coerceAtLeast(0.45f), cap = StrokeCap.Round)
                    drawCircle(CoralAlert, 4f * scale.coerceAtLeast(0.4f), Offset(ax, ay))
                }

                // Aim reticle
                val ax = aimX * w
                val ay = aimY * h
                drawCircle(AirCyan, 20f * (1f - drawTension * 0.35f), Offset(ax, ay), style = Stroke(width = 3f))
                drawLine(AirCyan, Offset(ax - 24f, ay), Offset(ax + 24f, ay), strokeWidth = 2f)
                drawLine(AirCyan, Offset(ax, ay - 24f), Offset(ax, ay + 24f), strokeWidth = 2f)

                // Wooden bow drawn in foreground
                val bowX = w * 0.5f + (aimX - 0.5f) * w * 0.28f
                val bowTop = Offset(bowX, h * 0.66f)
                val bowBot = Offset(bowX, h * 0.96f)
                val stringPull = Offset(bowX - drawTension * 55f, h * 0.81f)
                drawLine(IceWhite.copy(alpha = 0.8f), bowTop, stringPull, strokeWidth = 2.5f)
                drawLine(IceWhite.copy(alpha = 0.8f), bowBot, stringPull, strokeWidth = 2.5f)
                drawArc(Color(0xFFB56E37), -90f, 180f, false, Offset(bowX - 36f, h * 0.66f), Size(72f, h * 0.30f), style = Stroke(width = 14f, cap = StrokeCap.Round))
            }

            if (lastHitLabel.isNotEmpty() && !finished) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VoidBlack.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                ) {
                    Text(
                        lastHitLabel,
                        fontFamily = SpatialDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        color = SunriseGold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                }
            }

            if (finished) {
                VrGlassCard(borderColor = EmeraldLive, backgroundAlpha = 0.92f, modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.84f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(UiCopy.t(lang, "Round Finished!", "রাউন্ড শেষ!"), fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineSmall, color = IceWhite, fontWeight = FontWeight.Bold)
                        Text("${UiCopy.t(lang, "Score", "স্কোর")}: $score", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.titleLarge, color = SunriseGold)
                        Button(onClick = { reset() }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack), modifier = Modifier.fillMaxWidth()) {
                            Text(UiCopy.t(lang, "Shoot Again", "আবার খেলুন"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { endlessMode = !endlessMode; reset() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F2A38), contentColor = IceWhite),
            ) { Text(if (endlessMode) UiCopy.t(lang, "Endless", "আনলিমিটেড") else UiCopy.t(lang, "15 Arrows", "১৫ তীর")) }
            Button(
                onClick = {
                    drawTension = 0.92f
                    looseArrow()
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack),
                modifier = Modifier.weight(1f),
            ) { Text(UiCopy.t(lang, "SHOOT", "তীর ছুড়ুন"), fontWeight = FontWeight.Bold) }
            Button(onClick = { reset() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F2A38), contentColor = MistGrey)) {
                Text(UiCopy.t(lang, "Reset", "রিসেট"))
            }
        }
    }
}
