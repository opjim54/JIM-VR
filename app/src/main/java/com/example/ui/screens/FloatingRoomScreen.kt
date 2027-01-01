package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.core.HeadPose
import com.example.core.LocalLanguage
import com.example.core.LocalStrings
import com.example.core.RecordingItem
import com.example.core.SpatialWindowState
import com.example.core.TranslationHistoryEntity
import com.example.core.UiCopy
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
import kotlin.math.roundToInt

/**
 * Upgraded Multi-Window Spatial Workspace inspired by Meta Quest Horizon OS.
 * Supports move, resize, minimize (to pill strip), maximize, world-pinned vs head-following
 * modes, all 12 built-in apps, and 1-tap reset layout.
 */
@Composable
fun FloatingRoomScreen(
    settings: VrSettings,
    headPose: HeadPose,
    windows: List<SpatialWindowState>,
    notes: List<VrNoteEntity>,
    translationHistory: List<TranslationHistoryEntity>,
    selectedPhotoUris: List<Uri>,
    recordings: List<RecordingItem>,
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
    onToggleMinimize: (String) -> Unit,
    onToggleMaximize: (String) -> Unit,
    onTogglePinWorld: (String) -> Unit,
    onResetWindows: () -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onTranslate: (String, Boolean) -> String,
    onClearTranslations: () -> Unit,
    onAddPhotos: (List<Uri>) -> Unit,
    onOpenInCinema: (Uri) -> Unit = {},
    onRefreshRecordings: () -> Unit = {},
    onDeleteRecording: (String) -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = LocalLanguage.current
    val density = LocalDensity.current

    fun appTitle(id: VrAppId): String = when (id) {
        VrAppId.NOTES -> s.appNotes
        VrAppId.CALCULATOR -> s.appCalculator
        VrAppId.ONUBAD -> s.appOnubad
        VrAppId.BROWSER -> s.appBrowser
        VrAppId.YOUTUBE -> s.appYoutube
        VrAppId.PHOTOS, VrAppId.GALLERY -> s.appPhotos
        VrAppId.TELEPROMPTER -> s.appTeleprompter
        VrAppId.MEDIA_PLAYER -> UiCopy.t(lang, "Media Player", "মিডিয়া")
        VrAppId.FILE_MANAGER -> UiCopy.t(lang, "Files", "ফাইলস")
        VrAppId.CLOCK -> UiCopy.t(lang, "Clock", "ঘড়ি")
        VrAppId.CAMERA -> UiCopy.t(lang, "Camera", "ক্যামেরা")
    }

    fun appAccent(id: VrAppId): Color = when (id) {
        VrAppId.NOTES -> AirCyan
        VrAppId.CALCULATOR -> AuroraViolet
        VrAppId.ONUBAD -> EmeraldLive
        VrAppId.BROWSER -> SkyGlow
        VrAppId.YOUTUBE -> CoralAlert
        VrAppId.PHOTOS, VrAppId.GALLERY -> SunriseGold
        VrAppId.TELEPROMPTER -> EmeraldLive
        VrAppId.MEDIA_PLAYER -> EmeraldLive
        VrAppId.FILE_MANAGER -> SunriseGold
        VrAppId.CLOCK -> AirCyan
        VrAppId.CAMERA -> AuroraViolet
    }

    val visibleWindows = windows.filterNot { it.isMinimized }.sortedBy { it.zIndex }
    val minimizedWindows = windows.filter { it.isMinimized }

    Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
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
                    IconButton(onClick = onResetWindows, modifier = Modifier.testTag("room_reset_layout_btn")) {
                        Icon(Icons.Filled.Refresh, contentDescription = s.roomResetLayout, tint = AirCyan, modifier = Modifier.size(20.dp))
                    }
                }
            },
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (visibleWindows.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.DragHandle, contentDescription = null, tint = AirCyan, modifier = Modifier.size(40.dp))
                    Text(s.roomEmpty, style = MaterialTheme.typography.bodyLarge, color = MistGrey)
                }
            } else {
                visibleWindows.forEach { win ->
                    val title = appTitle(win.appId)
                    val accent = appAccent(win.appId)
                    val worldShiftX = if (win.isPinnedWorld) (win.anchorYaw - headPose.yawDeg) * 5.5f else 0f
                    val worldShiftY = if (win.isPinnedWorld) (headPose.pitchDeg - win.anchorPitch) * 3.8f else 0f

                    val winModifier = if (win.isMaximized) {
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .zIndex(win.zIndex.toFloat() + 100f)
                    } else {
                        Modifier
                            .zIndex(win.zIndex.toFloat())
                            .offset {
                                IntOffset(
                                    x = ((win.offsetX + worldShiftX) * density.density).roundToInt(),
                                    y = ((win.offsetY + worldShiftY) * density.density).roundToInt(),
                                )
                            }
                            .width(win.widthDp.dp)
                            .height(win.heightDp.dp)
                            .graphicsLayer {
                                scaleX = win.depthScale
                                scaleY = win.depthScale
                            }
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = VoidBlack.copy(alpha = 0.86f),
                        border = BorderStroke(1.2.dp, accent.copy(alpha = if (win.isPinnedWorld) 0.9f else 0.55f)),
                        shadowElevation = 16.dp,
                        modifier = winModifier.clickable(interactionSource = null, indication = null) { onBringToFront(win.id) },
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Title bar with Drag + Pin World + Minimize + Maximize + Close
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(GlassSurface.copy(alpha = 0.94f))
                                    .pointerInput(win.id, win.isMaximized) {
                                        if (win.isMaximized) return@pointerInput
                                        detectDragGestures(
                                            onDragStart = { onBringToFront(win.id) },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                onMoveWindow(win.id, dragAmount.x / density.density, dragAmount.y / density.density)
                                            },
                                        )
                                    }
                                    .padding(start = 12.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(8.dp).background(accent, CircleShape))
                                Spacer(Modifier.width(7.dp))
                                Text(title, style = MaterialTheme.typography.labelLarge, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onTogglePinWorld(win.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Filled.PushPin, contentDescription = "Pin", tint = if (win.isPinnedWorld) EmeraldLive else MistGrey, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { onToggleMinimize(win.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Filled.Minimize, contentDescription = "Minimize", tint = MistGrey, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { onToggleMaximize(win.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Filled.Fullscreen, contentDescription = "Maximize", tint = if (win.isMaximized) AirCyan else MistGrey, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { onCloseWindow(win.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Filled.Close, contentDescription = s.close, tint = CoralAlert, modifier = Modifier.size(16.dp))
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                when (win.appId) {
                                    VrAppId.NOTES -> NotesPane(notes, settings.defaultKeyboardBangla, onAddNote, onDeleteNote, compact = true)
                                    VrAppId.CALCULATOR -> CalculatorPane(compact = true)
                                    VrAppId.ONUBAD -> OnubadPane(translationHistory, settings.defaultKeyboardBangla, hasCameraPermission, onCameraGranted, onTranslate, onClearTranslations, compact = true)
                                    VrAppId.BROWSER -> BrowserPane("https://www.wikipedia.org", compact = true)
                                    VrAppId.YOUTUBE -> BrowserPane("https://m.youtube.com", isYoutubeHub = true, compact = true)
                                    VrAppId.PHOTOS, VrAppId.GALLERY -> PhotosPane(selectedPhotoUris, onAddPhotos, compact = true)
                                    VrAppId.TELEPROMPTER -> TeleprompterPane(compact = true)
                                    VrAppId.MEDIA_PLAYER -> MediaPlayerPane(onOpenInCinema = onOpenInCinema, compact = true)
                                    VrAppId.FILE_MANAGER -> FileManagerPane(recordings, onRefreshRecordings, onOpenInCinema, onDeleteRecording, compact = true)
                                    VrAppId.CLOCK -> ClockPane(compact = true)
                                    VrAppId.CAMERA -> CameraPane(hasCameraPermission, onCameraGranted, compact = true)
                                }

                                if (!win.isMaximized) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(44.dp)
                                            .pointerInput(win.id) {
                                                detectDragGestures(
                                                    onDragStart = { onBringToFront(win.id) },
                                                    onDrag = { change, drag ->
                                                        change.consume()
                                                        onResizeWindow(win.id, drag.x / density.density, drag.y / density.density)
                                                    },
                                                )
                                            },
                                    ) {
                                        Icon(Icons.Filled.OpenInFull, contentDescription = "Resize", tint = accent.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Minimized Windows Pill Strip
            if (minimizedWindows.isNotEmpty()) {
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter).horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    minimizedWindows.forEach { mw ->
                        Surface(
                            shape = CircleShape,
                            color = GlassSurfaceHigh,
                            border = BorderStroke(1.dp, appAccent(mw.appId)),
                            modifier = Modifier.height(36.dp).clip(CircleShape).clickable { onToggleMinimize(mw.id) },
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text("▢ ${appTitle(mw.appId)}", style = MaterialTheme.typography.labelSmall, color = IceWhite)
                            }
                        }
                    }
                }
            }
        }

        // Bottom Workspace App Dock (all built-in window apps!)
        Surface(
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = VoidBlack.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth().padding(bottom = 66.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoomDockChip(s.appNotes, Icons.Filled.Description, AirCyan) { onOpenWindow(VrAppId.NOTES) }
                RoomDockChip(s.appCalculator, Icons.Filled.Calculate, AuroraViolet) { onOpenWindow(VrAppId.CALCULATOR) }
                RoomDockChip(UiCopy.t(lang, "Media", "মিডিয়া"), Icons.Filled.MusicNote, EmeraldLive) { onOpenWindow(VrAppId.MEDIA_PLAYER) }
                RoomDockChip(s.appBrowser, Icons.Filled.Public, SkyGlow) { onOpenWindow(VrAppId.BROWSER) }
                RoomDockChip(s.appYoutube, Icons.Filled.SmartDisplay, CoralAlert) { onOpenWindow(VrAppId.YOUTUBE) }
                RoomDockChip(s.appOnubad, Icons.Filled.Translate, EmeraldLive) { onOpenWindow(VrAppId.ONUBAD) }
                RoomDockChip(s.appPhotos, Icons.Filled.PhotoLibrary, SunriseGold) { onOpenWindow(VrAppId.PHOTOS) }
                RoomDockChip(UiCopy.t(lang, "Files", "ফাইলস"), Icons.Filled.Folder, SunriseGold) { onOpenWindow(VrAppId.FILE_MANAGER) }
                RoomDockChip(UiCopy.t(lang, "Clock", "ঘড়ি"), Icons.Filled.AccessTime, AirCyan) { onOpenWindow(VrAppId.CLOCK) }
                RoomDockChip(UiCopy.t(lang, "Camera", "ক্যামেরা"), Icons.Filled.CameraAlt, AuroraViolet) { onOpenWindow(VrAppId.CAMERA) }
                RoomDockChip(s.appTeleprompter, Icons.Filled.PlayArrow, EmeraldLive) { onOpenWindow(VrAppId.TELEPROMPTER) }
            }
        }
    }
}

@Composable
private fun RoomDockChip(label: String, icon: ImageVector, accent: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GlassSurfaceHigh.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = IceWhite, maxLines = 1)
        }
    }
}
