package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.HeadPose
import com.example.core.LocalLanguage
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

private data class AirStroke(
    val points: List<Offset>,
    val color: Color,
    val width: Float,
    val neonGlow: Boolean,
    val depthLayer: Float,
)

@Composable
fun AirDrawScreen(
    measuredFps: Int,
    headPose: HeadPose,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onStrokeAdded: (Int) -> Unit,
    titleOverride: String? = null,
) {
    BackHandler(onBack = onBack)
    val isBn = LocalLanguage.current == AppLanguage.BN
    val palette = remember { listOf(AirCyan, AuroraViolet, EmeraldLive, SunriseGold, CoralAlert, Color(0xFFFF59C7), IceWhite) }
    var selectedColor by remember { mutableIntStateOf(0) }
    var brushWidth by remember { mutableFloatStateOf(12f) }
    var neonMode by remember { mutableIntStateOf(0) } // 0 = neon, 1 = tube, 2 = ribbon
    val strokes = remember { mutableStateListOf<AirStroke>() }
    val activePoints = remember { mutableStateListOf<Offset>() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.85f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            VrTopBar(
                title = titleOverride ?: if (isBn) "এয়ার ড্র 3D স্টুডিও" else "Air Draw 3D Studio",
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )

            // Floating parallax 3D Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(VoidBlack.copy(alpha = 0.72f))
                    .pointerInput(selectedColor, brushWidth, neonMode) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activePoints.clear()
                                activePoints.add(start)
                            },
                            onDragEnd = {
                                if (activePoints.size > 1) {
                                    strokes.add(
                                        AirStroke(
                                            points = activePoints.toList(),
                                            color = palette[selectedColor],
                                            width = brushWidth,
                                            neonGlow = neonMode == 0,
                                            depthLayer = (strokes.size % 4) * 0.4f + 0.4f,
                                        ),
                                    )
                                    onStrokeAdded(strokes.size)
                                }
                                activePoints.clear()
                            },
                        ) { change, _ ->
                            activePoints.add(change.position)
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val shiftX = (-headPose.yawDeg * 0.8f).coerceIn(-40f, 40f)
                    val shiftY = (headPose.pitchDeg * 0.6f).coerceIn(-30f, 30f)

                    // Subtle depth grid
                    val step = 68f
                    var gx = 0f
                    while (gx < size.width) {
                        drawLine(GlassBorder.copy(alpha = 0.16f), Offset(gx, 0f), Offset(gx, size.height), 1f)
                        gx += step
                    }
                    var gy = 0f
                    while (gy < size.height) {
                        drawLine(GlassBorder.copy(alpha = 0.16f), Offset(0f, gy), Offset(size.width, gy), 1f)
                        gy += step
                    }

                    fun drawStroke(pts: List<Offset>, color: Color, width: Float, neon: Boolean, ox: Float, oy: Float) {
                        if (pts.size < 2) return
                        val path = Path().apply {
                            moveTo(pts.first().x + ox, pts.first().y + oy)
                            for (i in 1 until pts.size) lineTo(pts[i].x + ox, pts[i].y + oy)
                        }
                        if (neon) {
                            drawPath(
                                path = path,
                                color = color.copy(alpha = 0.28f),
                                style = Stroke(width = width * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        if (neon) {
                            drawPath(
                                path = path,
                                color = IceWhite.copy(alpha = 0.72f),
                                style = Stroke(width = width * 0.35f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }

                    strokes.forEach { s ->
                        drawStroke(s.points, s.color, s.width, s.neonGlow, shiftX * s.depthLayer, shiftY * s.depthLayer)
                    }
                    if (activePoints.size > 1) {
                        drawStroke(activePoints, palette[selectedColor], brushWidth, neonMode == 0, 0f, 0f)
                    }
                }

                if (strokes.isEmpty() && activePoints.isEmpty()) {
                    Text(
                        text = if (isBn) "শূন্যে 3D নিওন আঁকতে আঙুল দিয়ে ড্র্যাগ করুন ✨" else "Drag anywhere to paint glowing 3D neon strokes ✨",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MistGrey.copy(alpha = 0.8f),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }

            // Brush controls
            VrGlassCard(
                borderColor = GlassBorder,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        palette.forEachIndexed { idx, col ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .clickable { selectedColor = idx }
                                    .then(
                                        if (selectedColor == idx) {
                                            Modifier.background(col)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                if (selectedColor == idx) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .align(Alignment.Center)
                                            .clip(CircleShape)
                                            .background(VoidBlack),
                                    )
                                }
                            }
                        }
                    }
                    Row {
                        IconButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }, modifier = Modifier.testTag("airdraw_undo")) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = IceWhite)
                        }
                        IconButton(onClick = { strokes.clear() }, modifier = Modifier.testTag("airdraw_clear")) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear", tint = CoralAlert)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val modes = if (isBn) listOf("নিওন", "টিউব", "রিবন") else listOf("Neon", "Tube", "Ribbon")
                    modes.forEachIndexed { idx, label ->
                        val active = neonMode == idx
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) AirCyan.copy(alpha = 0.22f) else GlassSurfaceHigh,
                            border = BorderStroke(1.dp, if (active) AirCyan else GlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { neonMode = idx },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, color = if (active) AirCyan else IceWhite, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Slider(
                    value = brushWidth,
                    onValueChange = { brushWidth = it },
                    valueRange = 4f..30f,
                    colors = SliderDefaults.colors(thumbColor = palette[selectedColor], activeTrackColor = palette[selectedColor]),
                )
            }
        }
    }
}
