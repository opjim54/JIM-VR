package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.HandCursorState
import com.example.core.LocalLanguage
import com.example.core.LocalStrings
import com.example.core.UiCopy
import com.example.core.VrSettings
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

private val HAND_BONE_PAIRS = listOf(
    0 to 1, 1 to 2, 2 to 3, 3 to 4,
    0 to 5, 5 to 6, 6 to 7, 7 to 8,
    0 to 9, 9 to 10, 10 to 11, 11 to 12,
    0 to 13, 13 to 14, 14 to 15, 15 to 16,
    0 to 17, 17 to 18, 18 to 19, 19 to 20,
    5 to 9, 9 to 13, 13 to 17,
)

/**
 * Live 21-landmark MediaPipe hand tracking tester & gesture calibration guide.
 */
@Composable
fun HandGuideScreen(
    settings: VrSettings,
    hasCameraPermission: Boolean,
    handCursor: HandCursorState,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onCameraPermissionResult: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onRecenter: () -> Unit,
    onUpdateCursor: (HandCursorState) -> Unit,
    onToggleFrontCamera: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = LocalLanguage.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onCameraPermissionResult(granted)
    }

    var padX by remember { mutableFloatStateOf(0.5f) }
    var padY by remember { mutableFloatStateOf(0.5f) }
    var padPinch by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            VrTopBar(title = s.handGuideTitle, measuredFps = measuredFps, onBack = onBack, onToggleLanguage = onToggleLanguage)

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 98.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Live 21-Landmark Hand Skeleton Visualizer
                item {
                    VrGlassCard(borderColor = if (handCursor.isDetected) EmeraldLive else AirCyan.copy(alpha = 0.5f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (handCursor.usingMediaPipe) "MediaPipe 21-Joint Live" else "Hand Tracker Live",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = IceWhite,
                            )
                            Text(
                                handCursor.gestureLabel.ifEmpty { if (handCursor.isDetected) "Tracking" else "Waiting…" },
                                fontFamily = SpatialMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (handCursor.isPinching) EmeraldLive else AirCyan,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(VoidBlack.copy(alpha = 0.88f))
                                .pointerInput(Unit) {
                                    detectTapGestures { o ->
                                        padX = (o.x / size.width).coerceIn(0.05f, 0.95f)
                                        padY = (o.y / size.height).coerceIn(0.05f, 0.95f)
                                        padPinch = true
                                        onUpdateCursor(HandCursorState(normX = padX, normY = padY, isDetected = true, isPinching = true, confidence = 1f, sourceLabel = "PAD-PINCH"))
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { o -> padPinch = true; padX = o.x / size.width; padY = o.y / size.height },
                                        onDragEnd = { padPinch = false },
                                        onDrag = { ch, _ ->
                                            ch.consume()
                                            padX = (ch.position.x / size.width).coerceIn(0.05f, 0.95f)
                                            padY = (ch.position.y / size.height).coerceIn(0.05f, 0.95f)
                                            onUpdateCursor(HandCursorState(normX = padX, normY = padY, isDetected = true, isPinching = true, confidence = 1f, sourceLabel = "PAD-DRAG"))
                                        },
                                    )
                                },
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val lms = handCursor.landmarks
                                if (lms.size >= 21) {
                                    HAND_BONE_PAIRS.forEach { (a, b) ->
                                        val pa = Offset(lms[a].first * size.width, lms[a].second * size.height)
                                        val pb = Offset(lms[b].first * size.width, lms[b].second * size.height)
                                        drawLine(AirCyan.copy(alpha = 0.7f), pa, pb, strokeWidth = 4f)
                                    }
                                    lms.forEachIndexed { idx, p ->
                                        val col = when (idx) {
                                            4, 8 -> if (handCursor.isPinching) EmeraldLive else SunriseGold
                                            else -> IceWhite
                                        }
                                        drawCircle(col, radius = if (idx == 4 || idx == 8) 9f else 5f, center = Offset(p.first * size.width, p.second * size.height))
                                    }
                                } else {
                                    val cx = (if (handCursor.isDetected) handCursor.normX else padX) * size.width
                                    val cy = (if (handCursor.isDetected) handCursor.normY else padY) * size.height
                                    val c = if (padPinch || handCursor.isPinching) EmeraldLive else AirCyan
                                    drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, cy), Offset(size.width, cy), 1f)
                                    drawLine(Color.White.copy(alpha = 0.08f), Offset(cx, 0f), Offset(cx, size.height), 1f)
                                    drawCircle(c.copy(alpha = 0.25f), radius = if (padPinch) 48f else 34f, center = Offset(cx, cy))
                                    drawCircle(c, radius = if (padPinch) 22f else 16f, center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(4f))
                                    drawCircle(IceWhite, radius = 5f, center = Offset(cx, cy))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Confidence: ${(handCursor.confidence * 100).toInt()}%  •  Pinch: ${(handCursor.pinchStrength * 100).toInt()}%  •  Palm Menu: ${if (handCursor.palmFacing) "READY" else "—"}", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(progress = { handCursor.pinchStrength.coerceIn(0f, 1f) }, color = if (handCursor.isPinching) EmeraldLive else SunriseGold, trackColor = GlassSurfaceHigh, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(UiCopy.t(lang, "Front Camera Mirror", "ফ্রন্ট ক্যামেরা ব্যবহার"), color = IceWhite)
                            Switch(checked = settings.useFrontCameraHands, onCheckedChange = { onToggleFrontCamera() }, colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = AirCyan))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.sensitivityLabel, color = MistGrey)
                            Text("${"%.2f".format(settings.handSensitivity)}x", fontFamily = SpatialMonoFamily, color = AirCyan)
                        }
                        Slider(value = settings.handSensitivity, onValueChange = onSensitivityChange, valueRange = 0.6f..2.0f, colors = SliderDefaults.colors(thumbColor = AirCyan, activeTrackColor = AirCyan))
                        Button(onClick = onRecenter, colors = ButtonDefaults.buttonColors(containerColor = AuroraViolet, contentColor = IceWhite), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                            Icon(Icons.Filled.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.recenter)
                        }
                    }
                }

                if (!hasCameraPermission) {
                    item {
                        VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.55f)) {
                            Text(s.cameraPermissionPrompt, color = IceWhite)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("grant_camera_btn")) {
                                Icon(Icons.Filled.Videocam, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(s.grantCamera, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                item { GuideCard(Icons.Filled.PanTool, AirCyan, s.gesturePointTitle, s.gesturePointDesc) }
                item { GuideCard(Icons.Filled.TouchApp, EmeraldLive, s.gesturePinchTitle, s.gesturePinchDesc) }
                item { GuideCard(Icons.Filled.OpenWith, AuroraViolet, s.gestureDragTitle, s.gestureDragDesc) }
                item { GuideCard(Icons.Filled.SwapVert, SunriseGold, s.gestureScrollTitle, s.gestureScrollDesc) }
                item { GuideCard(Icons.Filled.Gesture, AirCyan, UiCopy.t(lang, "Open Palm Menu", "খোলা হাতের তালু মেনু"), UiCopy.t(lang, "Hold your open palm facing the camera for 0.4s to summon Quick Settings.", "ক্যামেরার দিকে খোলা তালু ধরলে কুইক সেটিংস খুলবে।")) }
            }
        }
    }
}

@Composable
private fun GuideCard(icon: ImageVector, accent: Color, title: String, desc: String) {
    VrGlassCard(borderColor = accent.copy(alpha = 0.42f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MistGrey)
            }
        }
    }
}
