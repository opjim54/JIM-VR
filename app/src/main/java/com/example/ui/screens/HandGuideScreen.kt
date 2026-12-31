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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.HandCursorState
import com.example.core.LocalStrings
import com.example.core.VrAssets
import com.example.core.VrSettings
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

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
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> onCameraPermissionResult(granted) }

    var padX by remember { mutableFloatStateOf(0.5f) }
    var padY by remember { mutableFloatStateOf(0.5f) }
    var padPinch by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            VrTopBar(
                title = s.handGuideTitle,
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.45f)),
                        color = VoidBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f),
                    ) {
                        val guidePainter = if (LocalInspectionMode.current) {
                            painterResource(VrAssets.HandTrackingGuide)
                        } else {
                            null
                        }
                        AsyncImage(
                            model = VrAssets.HandTrackingGuide,
                            contentDescription = s.handGuideTitle,
                            placeholder = guidePainter,
                            error = guidePainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                item {
                    Text(
                        text = s.handGuideSubtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MistGrey,
                    )
                }

                if (!hasCameraPermission) {
                    item {
                        VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.55f)) {
                            Text(s.cameraPermissionPrompt, style = MaterialTheme.typography.bodyMedium, color = IceWhite)
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("grant_camera_btn"),
                            ) {
                                Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.grantCamera, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                item {
                    VrGlassCard(borderColor = AirCyan.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(s.practicePadTitle, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                            Text(
                                text = if (padPinch || handCursor.isPinching) s.pinchDetected else s.handReady,
                                fontFamily = SpatialMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (padPinch || handCursor.isPinching) EmeraldLive else AirCyan,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(s.practicePadHint, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(VoidBlack.copy(alpha = 0.85f))
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        padX = (offset.x / size.width).coerceIn(0.05f, 0.95f)
                                        padY = (offset.y / size.height).coerceIn(0.05f, 0.95f)
                                        padPinch = true
                                        onUpdateCursor(
                                            HandCursorState(
                                                normX = padX,
                                                normY = padY,
                                                isDetected = true,
                                                isPinching = true,
                                                confidence = 1f,
                                                sourceLabel = "PAD-PINCH",
                                            ),
                                        )
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            padPinch = true
                                            padX = (offset.x / size.width).coerceIn(0.05f, 0.95f)
                                            padY = (offset.y / size.height).coerceIn(0.05f, 0.95f)
                                        },
                                        onDragEnd = { padPinch = false },
                                        onDragCancel = { padPinch = false },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            padX = (change.position.x / size.width).coerceIn(0.05f, 0.95f)
                                            padY = (change.position.y / size.height).coerceIn(0.05f, 0.95f)
                                            onUpdateCursor(
                                                HandCursorState(
                                                    normX = padX,
                                                    normY = padY,
                                                    isDetected = true,
                                                    isPinching = true,
                                                    confidence = 1f,
                                                    sourceLabel = "PAD-DRAG",
                                                ),
                                            )
                                        },
                                    )
                                },
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = padX * size.width
                                val cy = padY * size.height
                                val c = if (padPinch) EmeraldLive else AirCyan
                                drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, cy), Offset(size.width, cy), 1f)
                                drawLine(Color.White.copy(alpha = 0.08f), Offset(cx, 0f), Offset(cx, size.height), 1f)
                                drawCircle(c.copy(alpha = 0.25f), radius = if (padPinch) 52f else 36f, center = Offset(cx, cy))
                                drawCircle(c, radius = if (padPinch) 24f else 18f, center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(4f))
                                drawCircle(IceWhite, radius = 6f, center = Offset(cx, cy))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(s.sensitivityLabel, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                            Text("${"%.2f".format(settings.handSensitivity)}x", fontFamily = SpatialMonoFamily, color = AirCyan)
                        }
                        Slider(
                            value = settings.handSensitivity,
                            onValueChange = onSensitivityChange,
                            valueRange = 0.6f..2.0f,
                            colors = SliderDefaults.colors(thumbColor = AirCyan, activeTrackColor = AirCyan),
                        )
                        Button(
                            onClick = onRecenter,
                            colors = ButtonDefaults.buttonColors(containerColor = AuroraViolet, contentColor = IceWhite),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Filled.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.recenter)
                        }
                    }
                }

                item {
                    GestureCard(Icons.Filled.PanTool, AirCyan, s.gesturePointTitle, s.gesturePointDesc)
                }
                item {
                    GestureCard(Icons.Filled.TouchApp, EmeraldLive, s.gesturePinchTitle, s.gesturePinchDesc)
                }
                item {
                    GestureCard(Icons.Filled.OpenWith, AuroraViolet, s.gestureDragTitle, s.gestureDragDesc)
                }
                item {
                    GestureCard(Icons.Filled.SwapVert, SunriseGold, s.gestureScrollTitle, s.gestureScrollDesc)
                }
                item {
                    GestureCard(Icons.Filled.Gesture, AirCyan, s.gestureSliceTitle, s.gestureSliceDesc)
                }
            }
        }
    }
}

@Composable
private fun GestureCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    desc: String,
) {
    VrGlassCard(borderColor = accent.copy(alpha = 0.42f)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                Text(desc, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
            }
        }
    }
}
