package com.example.ui.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import kotlin.math.hypot

private data class GolfCourseDef(
    val nameEn: String,
    val nameBn: String,
    val par: Int,
    val start: Offset,
    val hole: Offset,
    val bgTop: Color,
    val turf: Color,
    val wallColor: Color,
    val hazards: List<Pair<Rect, Boolean>>, // true = water, false = sand
    val bumpers: List<Rect>,
)

private val GOLF_COURSES = listOf(
    GolfCourseDef(
        "Pirate Cove", "পাইরেট কোভ", 3,
        Offset(0.20f, 0.80f), Offset(0.76f, 0.22f),
        Color(0xFF1B3A4B), Color(0xFF2E8B57), Color(0xFF8C5A2B),
        hazards = listOf(Rect(0.38f, 0.44f, 0.62f, 0.56f) to true),
        bumpers = listOf(Rect(0.18f, 0.34f, 0.42f, 0.39f)),
    ),
    GolfCourseDef(
        "Neon Oasis", "নিওন ওয়েসিস", 4,
        Offset(0.50f, 0.84f), Offset(0.50f, 0.16f),
        Color(0xFF160B30), Color(0xFF165C59), Color(0xFF22E5FF),
        hazards = listOf(Rect(0.14f, 0.46f, 0.34f, 0.58f) to false, Rect(0.66f, 0.46f, 0.86f, 0.58f) to false),
        bumpers = listOf(Rect(0.34f, 0.34f, 0.66f, 0.39f)),
    ),
    GolfCourseDef(
        "Alpine Lodge", "আলপাইন লজ", 3,
        Offset(0.22f, 0.82f), Offset(0.80f, 0.18f),
        Color(0xFF1A2940), Color(0xFF3E7A56), Color(0xFFE2ECF5),
        hazards = listOf(Rect(0.45f, 0.26f, 0.64f, 0.39f) to true),
        bumpers = listOf(Rect(0.30f, 0.56f, 0.62f, 0.61f), Rect(0.62f, 0.16f, 0.66f, 0.46f)),
    ),
)

@Composable
fun MiniGolfGame(
    difficulty: ArcadeDifficulty,
    soundEnabled: Boolean,
    spatialEnabled: Boolean,
    reverbMix: Float,
    roomPreset: SpatialRoomPreset,
    headPose: HeadPose,
    onFinish: (score: Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val audio = remember { SpatialAudioEngine() }

    var courseIdx by remember { mutableIntStateOf(0) }
    val course = GOLF_COURSES[courseIdx]
    var ball by remember(courseIdx) { mutableStateOf(course.start) }
    var vel by remember(courseIdx) { mutableStateOf(Offset.Zero) }
    var strokes by remember(courseIdx) { mutableIntStateOf(0) }
    var totalScore by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCur by remember { mutableStateOf<Offset?>(null) }

    fun resetRound() {
        courseIdx = 0
        totalScore = 0
        finished = false
        ball = GOLF_COURSES[0].start
        vel = Offset.Zero
        strokes = 0
    }

    LaunchedEffect(courseIdx, finished) {
        var lastNs = 0L
        while (!finished) {
            withFrameNanos { now ->
                if (lastNs == 0L) {
                    lastNs = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                if (hypot(vel.x, vel.y) < 0.008f) {
                    vel = Offset.Zero
                    return@withFrameNanos
                }
                val curCourse = GOLF_COURSES[courseIdx]
                var nx = ball.x + vel.x * dt
                var ny = ball.y + vel.y * dt
                var vx = vel.x
                var vy = vel.y

                // Outer wall bounce
                if (nx < 0.08f) { nx = 0.08f; vx = kotlin.math.abs(vx) * 0.85f }
                if (nx > 0.92f) { nx = 0.92f; vx = -kotlin.math.abs(vx) * 0.85f }
                if (ny < 0.08f) { ny = 0.08f; vy = kotlin.math.abs(vy) * 0.85f }
                if (ny > 0.92f) { ny = 0.92f; vy = -kotlin.math.abs(vy) * 0.85f }

                // Bumper obstacles
                curCourse.bumpers.forEach { b ->
                    if (nx in b.left..b.right && ny in b.top..b.bottom) {
                        val dTop = kotlin.math.abs(ny - b.top)
                        val dBot = kotlin.math.abs(ny - b.bottom)
                        val dLeft = kotlin.math.abs(nx - b.left)
                        val dRight = kotlin.math.abs(nx - b.right)
                        val m = minOf(dTop, dBot, dLeft, dRight)
                        when (m) {
                            dTop -> { ny = b.top - 0.01f; vy = -kotlin.math.abs(vy) * 0.82f }
                            dBot -> { ny = b.bottom + 0.01f; vy = kotlin.math.abs(vy) * 0.82f }
                            dLeft -> { nx = b.left - 0.01f; vx = -kotlin.math.abs(vx) * 0.82f }
                            else -> { nx = b.right + 0.01f; vx = kotlin.math.abs(vx) * 0.82f }
                        }
                        onHitHaptic()
                    }
                }

                // Hazards (sand slows heavily, water resets to start)
                var friction = 0.965f
                for ((rect, isWater) in curCourse.hazards) {
                    if (nx in rect.left..rect.right && ny in rect.top..rect.bottom) {
                        if (isWater) {
                            nx = curCourse.start.x
                            ny = curCourse.start.y
                            vx = 0f
                            vy = 0f
                            strokes += 1
                            break
                        } else {
                            friction = 0.84f
                        }
                    }
                }

                ball = Offset(nx, ny)
                vel = Offset(vx * friction, vy * friction)

                // Check hole sink
                val dHole = hypot(ball.x - curCourse.hole.x, ball.y - curCourse.hole.y)
                if (dHole < 0.055f && hypot(vel.x, vel.y) < 0.65f) {
                    val holePts = ((curCourse.par + 3 - strokes).coerceAtLeast(1) * 45 * difficulty.multiplier).toInt()
                    totalScore += holePts
                    audio.playDirectionalSfx(523.0, 987.0, 280, 0f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                    if (courseIdx + 1 < GOLF_COURSES.size) {
                        courseIdx += 1
                    } else {
                        finished = true
                        onFinish(totalScore)
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GOLF_COURSES.forEachIndexed { idx, c ->
                val active = idx == courseIdx
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) EmeraldLive.copy(alpha = 0.25f) else GlassSurfaceHigh,
                    border = BorderStroke(1.dp, if (active) EmeraldLive else GlassBorder),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable {
                        courseIdx = idx
                        finished = false
                    },
                ) {
                    Text(
                        text = if (lang == com.example.core.AppLanguage.BN) c.nameBn else c.nameEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) EmeraldLive else IceWhite,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "${UiCopy.t(lang, "Hole", "হোল")} ${courseIdx + 1}/3  •  Par ${course.par}  •  ${UiCopy.t(lang, "Strokes", "স্ট্রোক")}: $strokes",
                fontFamily = SpatialMonoFamily,
                color = SunriseGold,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                "${UiCopy.t(lang, "Score", "স্কোর")}: $totalScore",
                fontFamily = SpatialMonoFamily,
                color = EmeraldLive,
                style = MaterialTheme.typography.labelLarge,
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .pointerInput(courseIdx, finished) {
                    detectDragGestures(
                        onDragStart = { start ->
                            if (hypot(vel.x, vel.y) < 0.02f && !finished) {
                                dragStart = start
                                dragCur = start
                            }
                        },
                        onDragEnd = {
                            val s = dragStart
                            val e = dragCur
                            if (s != null && e != null) {
                                val dx = (s.x - e.x) / size.width
                                val dy = (s.y - e.y) / size.height
                                if (hypot(dx, dy) > 0.03f) {
                                    vel = Offset((dx * 2.6f).coerceIn(-1.25f, 1.25f), (dy * 2.6f).coerceIn(-1.25f, 1.25f))
                                    strokes += 1
                                    onHitHaptic()
                                    audio.playDirectionalSfx(240.0, 140.0, 90, 0f, headPose.yawDeg, soundEnabled, reverbMix, roomPreset)
                                }
                            }
                            dragStart = null
                            dragCur = null
                        },
                    ) { change, _ ->
                        dragCur = change.position
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(Brush.verticalGradient(listOf(course.bgTop, VoidBlack)))
                // Course green turf
                drawRect(course.turf, Offset(w * 0.06f, h * 0.06f), Size(w * 0.88f, h * 0.88f))
                drawRect(course.wallColor, Offset(w * 0.06f, h * 0.06f), Size(w * 0.88f, h * 0.88f), style = Stroke(width = 10f))

                // Hazards
                course.hazards.forEach { (rect, isWater) ->
                    drawRect(
                        color = if (isWater) Color(0xFF0E7DC4) else Color(0xFFD9B675),
                        topLeft = Offset(rect.left * w, rect.top * h),
                        size = Size(rect.width * w, rect.height * h),
                    )
                }
                // Bumpers
                course.bumpers.forEach { b ->
                    drawRect(course.wallColor, Offset(b.left * w, b.top * h), Size(b.width * w, b.height * h))
                }
                // Hole & flag
                val hx = course.hole.x * w
                val hy = course.hole.y * h
                drawCircle(VoidBlack, 20f, Offset(hx, hy))
                drawCircle(SunriseGold.copy(alpha = 0.7f), 22f, Offset(hx, hy), style = Stroke(width = 3f))
                drawLine(IceWhite, Offset(hx, hy), Offset(hx, hy - 54f), strokeWidth = 4f)
                drawRect(CoralAlert, Offset(hx, hy - 54f), Size(28f, 18f))

                // Slingshot aim line
                val s = dragStart
                val e = dragCur
                if (s != null && e != null) {
                    val bx = ball.x * w
                    val by = ball.y * h
                    drawLine(AirCyan, Offset(bx, by), Offset(bx + (s.x - e.x), by + (s.y - e.y)), strokeWidth = 5f)
                }

                // Ball
                drawCircle(Color.Black.copy(alpha = 0.35f), 14f, Offset(ball.x * w + 3f, ball.y * h + 4f))
                drawCircle(IceWhite, 13f, Offset(ball.x * w, ball.y * h))
            }

            if (finished) {
                VrGlassCard(borderColor = EmeraldLive, backgroundAlpha = 0.92f, modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.84f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(UiCopy.t(lang, "Course Complete!", "কোর্স সম্পন্ন!"), fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineSmall, color = IceWhite, fontWeight = FontWeight.Bold)
                        Text("${UiCopy.t(lang, "Total Score", "মোট স্কোর")}: $totalScore", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.titleLarge, color = EmeraldLive)
                        Button(onClick = { resetRound() }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack), modifier = Modifier.fillMaxWidth()) {
                            Text(UiCopy.t(lang, "Play Again", "আবার খেলুন"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
