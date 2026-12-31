package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.core.LocalStrings
import com.example.core.SpatialWindowState
import com.example.core.TranslationHistoryEntity
import com.example.core.VrAppId
import com.example.core.VrNoteEntity
import com.example.core.VrSettings
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SkyGlow
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack
import android.net.Uri
import kotlin.math.roundToInt

@Composable
fun FloatingRoomScreen(
    settings: VrSettings,
    windows: List<SpatialWindowState>,
    notes: List<VrNoteEntity>,
    translationHistory: List<TranslationHistoryEntity>,
    selectedPhotoUris: List<Uri>,
    hasCameraPermission: Boolean,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onCameraGranted: (Boolean) -> Unit,
    onOpenWindow: (VrAppId) -> Unit,
    onCloseWindow: (String) -> Unit,
    onBringToFront: (String) -> Unit,
    onMoveWindow: (String, Float, Float) -> Unit,
    onResizeWindow: (String, Float, Float) -> Unit,
    onResetWindows: () -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onTranslate: (String, Boolean) -> String,
    onClearTranslations: () -> Unit,
    onAddPhotos: (List<Uri>) -> Unit,
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val density = LocalDensity.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        VrTopBar(
            title = s.roomTitle,
            measuredFps = measuredFps,
            onBack = onBack,
            onToggleLanguage = onToggleLanguage,
            trailing = {
                Surface(
                    shape = CircleShape,
                    color = GlassSurfaceHigh.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, GlassBorder),
                ) {
                    IconButton(
                        onClick = onResetWindows,
                        modifier = Modifier.testTag("room_reset_layout_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = s.roomResetLayout,
                            tint = AirCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            },
        )

        // Spatial Workspace Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (windows.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DragHandle,
                        contentDescription = null,
                        tint = AirCyan,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = s.roomEmpty,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MistGrey,
                    )
                }
            } else {
                windows.sortedBy { it.zIndex }.forEach { win ->
                    val title = when (win.appId) {
                        VrAppId.NOTES -> s.appNotes
                        VrAppId.CALCULATOR -> s.appCalculator
                        VrAppId.ONUBAD -> s.appOnubad
                        VrAppId.BROWSER -> s.appBrowser
                        VrAppId.YOUTUBE -> s.appYoutube
                        VrAppId.PHOTOS -> s.appPhotos
                        VrAppId.TELEPROMPTER -> s.appTeleprompter
                    }
                    val accent = when (win.appId) {
                        VrAppId.NOTES -> AirCyan
                        VrAppId.CALCULATOR -> AuroraViolet
                        VrAppId.ONUBAD -> EmeraldLive
                        VrAppId.BROWSER -> SkyGlow
                        VrAppId.YOUTUBE -> CoralAlert
                        VrAppId.PHOTOS -> SunriseGold
                        VrAppId.TELEPROMPTER -> EmeraldLive
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = VoidBlack.copy(alpha = 0.84f),
                        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.58f)),
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .zIndex(win.zIndex.toFloat())
                            .offset {
                                IntOffset(
                                    x = (win.offsetX * density.density).roundToInt(),
                                    y = (win.offsetY * density.density).roundToInt(),
                                )
                            }
                            .width(win.widthDp.dp)
                            .height(win.heightDp.dp)
                            .clickable(
                                interactionSource = null,
                                indication = null,
                                onClick = { onBringToFront(win.id) },
                            ),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Draggable Window Title Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(GlassSurface.copy(alpha = 0.94f))
                                    .pointerInput(win.id) {
                                        detectDragGestures(
                                            onDragStart = { onBringToFront(win.id) },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                onMoveWindow(
                                                    win.id,
                                                    dragAmount.x / density.density,
                                                    dragAmount.y / density.density,
                                                )
                                            },
                                        )
                                    }
                                    .padding(start = 14.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(accent, CircleShape),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IceWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onCloseWindow(win.id) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = s.close,
                                        tint = MistGrey,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            // Window Content
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                when (win.appId) {
                                    VrAppId.NOTES -> NotesPane(
                                        notes = notes,
                                        defaultBanglaKb = settings.defaultKeyboardBangla,
                                        onAddNote = onAddNote,
                                        onDeleteNote = onDeleteNote,
                                        compact = true,
                                    )
                                    VrAppId.CALCULATOR -> CalculatorPane(compact = true)
                                    VrAppId.ONUBAD -> OnubadPane(
                                        history = translationHistory,
                                        defaultBanglaKb = settings.defaultKeyboardBangla,
                                        hasCameraPermission = hasCameraPermission,
                                        onCameraGranted = onCameraGranted,
                                        onTranslate = onTranslate,
                                        onClearHistory = onClearTranslations,
                                        compact = true,
                                    )
                                    VrAppId.BROWSER -> BrowserPane(
                                        initialUrl = "https://www.wikipedia.org",
                                        compact = true,
                                    )
                                    VrAppId.YOUTUBE -> BrowserPane(
                                        initialUrl = "https://m.youtube.com",
                                        isYoutubeHub = true,
                                        compact = true,
                                    )
                                    VrAppId.PHOTOS -> PhotosPane(
                                        photoUris = selectedPhotoUris,
                                        onAddPhotos = onAddPhotos,
                                        compact = true,
                                    )
                                    VrAppId.TELEPROMPTER -> TeleprompterPane(compact = true)
                                }

                                // Resize Corner Handle
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(48.dp)
                                        .pointerInput(win.id) {
                                            detectDragGestures(
                                                onDragStart = { onBringToFront(win.id) },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    onResizeWindow(
                                                        win.id,
                                                        dragAmount.x / density.density,
                                                        dragAmount.y / density.density,
                                                    )
                                                },
                                            )
                                        },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OpenInFull,
                                        contentDescription = "Resize",
                                        tint = accent.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Helpful subtle hint at top
            Surface(
                shape = CircleShape,
                color = VoidBlack.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp),
            ) {
                Text(
                    text = s.roomDragHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGrey,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }

        // Bottom Floating Spatial Dock
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = VoidBlack.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockButton(s.appNotes, Icons.Filled.Description, AirCyan) { onOpenWindow(VrAppId.NOTES) }
                DockButton(s.appCalculator, Icons.Filled.Calculate, AuroraViolet) { onOpenWindow(VrAppId.CALCULATOR) }
                DockButton(s.appOnubad, Icons.Filled.Translate, EmeraldLive) { onOpenWindow(VrAppId.ONUBAD) }
                DockButton(s.appBrowser, Icons.Filled.Public, SkyGlow) { onOpenWindow(VrAppId.BROWSER) }
                DockButton(s.appYoutube, Icons.Filled.SmartDisplay, CoralAlert) { onOpenWindow(VrAppId.YOUTUBE) }
                DockButton(s.appPhotos, Icons.Filled.PhotoLibrary, SunriseGold) { onOpenWindow(VrAppId.PHOTOS) }
                DockButton(s.appTeleprompter, Icons.Filled.PlayArrow, EmeraldLive) { onOpenWindow(VrAppId.TELEPROMPTER) }
            }
        }
    }
}

@Composable
private fun DockButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GlassSurfaceHigh.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = IceWhite, maxLines = 1)
        }
    }
}
