package com.example.ui.screens

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Paint
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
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
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.HandCursorState
import com.example.core.HeadPose
import com.example.core.LocalLanguage
import com.example.core.UiCopy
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
    handCursor: HandCursorState = HandCursorState(),
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lang = LocalLanguage.current
    val isBn = lang == AppLanguage.BN
    val palette = remember { listOf(AirCyan, AuroraViolet, EmeraldLive, SunriseGold, CoralAlert, Color(0xFFFF59C7), IceWhite) }
    var selectedColor by remember { mutableIntStateOf(0) }
    var brushWidth by remember { mutableFloatStateOf(12f) }
    var neonMode by remember { mutableIntStateOf(0) } // 0 = neon, 1 = tube, 2 = ribbon
    val strokes = remember { mutableStateListOf<AirStroke>() }
    val activePoints = remember { mutableStateListOf<Offset>() }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1080)) }
    var wasHandPinching by remember { mutableStateOf(false) }

    // Hands-free pinch-to-paint support
    LaunchedEffect(handCursor.isDetected, handCursor.isPinching, handCursor.normX, handCursor.normY) {
        if (!handCursor.isDetected || canvasSize.width <= 0) return@LaunchedEffect
        val pt = Offset(handCursor.normX * canvasSize.width, handCursor.normY * canvasSize.height)
        if (handCursor.isPinching) {
            if (!wasHandPinching) {
                activePoints.clear()
            }
            activePoints.add(pt)
        } else if (wasHandPinching && activePoints.size > 1) {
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
            activePoints.clear()
        }
        wasHandPinching = handCursor.isPinching
    }

    fun exportDrawingPng() {
        if (strokes.isEmpty()) {
            Toast.makeText(context, UiCopy.t(lang, "Draw something first!", "আগে কিছু আঁকুন!"), Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            val bw = canvasSize.width.coerceIn(512, 1920)
            val bh = canvasSize.height.coerceIn(512, 1920)
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            c.drawColor(android.graphics.Color.rgb(6, 10, 20))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val sx = bw.toFloat() / canvasSize.width.coerceAtLeast(1)
            val sy = bh.toFloat() / canvasSize.height.coerceAtLeast(1)
            strokes.forEach { s ->
                if (s.points.size < 2) return@forEach
                paint.color = s.color.toArgb()
                paint.strokeWidth = s.width * sx
                val p = android.graphics.Path().apply {
                    moveTo(s.points.first().x * sx, s.points.first().y * sy)
                    for (i in 1 until s.points.size) lineTo(s.points[i].x * sx, s.points[i].y * sy)
                }
                c.drawPath(p, paint)
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "JIMVR_Draw_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/JIM VR")
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            uri?.let {
                context.contentResolver.openOutputStream(it)?.use { os ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, os)
                }
            }
            bmp.recycle()
            Toast.makeText(context, UiCopy.t(lang, "Saved to Pictures/JIM VR", "Pictures/JIM VR এ সেভ হয়েছে"), Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, UiCopy.t(lang, "Export failed", "সেভ ব্যর্থ"), Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.85f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            VrTopBar(
                title = titleOverride ?: if (isBn) "এয়ার ড্র 3D স্টুডিও" else "Air Draw 3D Studio",
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(VoidBlack.copy(alpha = 0.72f))
                    .onSizeChanged { canvasSize = it }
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
                            drawPath(path, color.copy(alpha = 0.28f), style = Stroke(width * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                        drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        if (neon) {
                            drawPath(path, IceWhite.copy(alpha = 0.72f), style = Stroke(width * 0.35f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }

                    strokes.forEach { s -> drawStroke(s.points, s.color, s.width, s.neonGlow, shiftX * s.depthLayer, shiftY * s.depthLayer) }
                    if (activePoints.size > 1) drawStroke(activePoints, palette[selectedColor], brushWidth, neonMode == 0, 0f, 0f)
                }

                if (strokes.isEmpty() && activePoints.isEmpty()) {
                    Text(
                        text = if (isBn) "আঙুল ড্র্যাগ বা হাত পিঞ্চ করে 3D নিওন আঁকুন ✨" else "Drag or pinch your hand to paint glowing 3D neon ✨",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MistGrey.copy(alpha = 0.8f),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }

            VrGlassCard(borderColor = GlassBorder, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        palette.forEachIndexed { idx, col ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .clickable { selectedColor = idx },
                            ) {
                                if (selectedColor == idx) {
                                    Box(Modifier.size(11.dp).align(Alignment.Center).clip(CircleShape).background(VoidBlack))
                                }
                            }
                        }
                    }
                    Row {
                        IconButton(onClick = { exportDrawingPng() }, modifier = Modifier.testTag("airdraw_save")) {
                            Icon(Icons.Filled.Save, contentDescription = "Save PNG", tint = EmeraldLive)
                        }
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
                            modifier = Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).clickable { neonMode = idx },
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
