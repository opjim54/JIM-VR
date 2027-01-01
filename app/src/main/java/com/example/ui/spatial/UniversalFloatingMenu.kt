package com.example.ui.spatial

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalLanguage
import com.example.core.ThermalLevel
import com.example.core.ThermalStatus
import com.example.core.UiCopy
import com.example.core.VrDestination
import com.example.core.VrSettings
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Meta Quest Horizon OS-inspired floating frosted-glass Universal Navigation Dock,
 * plus slide-up Quick Settings panel. Works seamlessly with touch, gaze, hand pinch & controllers.
 */
@Composable
fun UniversalFloatingDock(
    currentDest: VrDestination,
    settings: VrSettings,
    thermalStatus: ThermalStatus,
    measuredFps: Int,
    unreadNotifications: Int,
    isRecording: Boolean,
    visible: Boolean,
    onNavigate: (VrDestination) -> Unit,
    onToggleQuickSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = Color(settings.uiThemePreset.accentHex)
    val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date())
    val thermalColor = when (thermalStatus.level) {
        ThermalLevel.COOL -> EmeraldLive
        ThermalLevel.WARM -> SunriseGold
        ThermalLevel.HOT, ThermalLevel.CRITICAL -> CoralAlert
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = GlassSurface.copy(alpha = settings.menuTransparency.coerceIn(0.60f, 0.94f)),
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.horizontalGradient(listOf(accent.copy(alpha = 0.55f), GlassBorder.copy(alpha = 0.8f), accent.copy(alpha = 0.45f))),
            ),
            shadowElevation = 18.dp,
            modifier = Modifier.widthIn(max = 760.dp),
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Status Pill (Time / Battery / Thermal dot / FPS)
                Surface(
                    shape = CircleShape,
                    color = VoidBlack.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleQuickSettings),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(7.dp).background(thermalColor, CircleShape))
                        Text(timeStr, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = IceWhite)
                        if (thermalStatus.batteryPercent >= 0) {
                            Text("${thermalStatus.batteryPercent}%", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        }
                        Text("${measuredFps}fps", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = accent)
                    }
                }

                DockIconPill(Icons.Filled.Home, currentDest == VrDestination.LAUNCHER, accent) { onNavigate(VrDestination.LAUNCHER) }
                DockIconPill(Icons.Filled.Apps, currentDest == VrDestination.APP_LIBRARY, accent) { onNavigate(VrDestination.APP_LIBRARY) }
                DockIconPill(Icons.Filled.Landscape, currentDest == VrDestination.PLACES, EmeraldLive) { onNavigate(VrDestination.PLACES) }
                DockIconPill(Icons.Filled.Movie, currentDest == VrDestination.CINEMA, AuroraViolet) { onNavigate(VrDestination.CINEMA) }
                DockIconPill(Icons.Filled.SportsEsports, currentDest == VrDestination.VR_ARCADE, SunriseGold) { onNavigate(VrDestination.VR_ARCADE) }
                DockIconPill(Icons.Filled.Layers, currentDest == VrDestination.FLOATING_ROOM, AirCyan) { onNavigate(VrDestination.FLOATING_ROOM) }
                DockIconPill(
                    icon = Icons.Filled.FiberManualRecord,
                    active = isRecording || currentDest == VrDestination.RECORDING_DASHBOARD,
                    accent = CoralAlert,
                ) { onNavigate(VrDestination.RECORDING_DASHBOARD) }
                DockIconPill(Icons.Filled.Tune, currentDest == VrDestination.SETTINGS || currentDest == VrDestination.CALIBRATION_CENTER, accent) { onToggleQuickSettings() }

                Box {
                    DockIconPill(Icons.Filled.Notifications, currentDest == VrDestination.NOTIFICATIONS, SunriseGold) { onNavigate(VrDestination.NOTIFICATIONS) }
                    if (unreadNotifications > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(9.dp)
                                .background(CoralAlert, CircleShape),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockIconPill(
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.25f) else VoidBlack.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, if (active) accent else Color.Transparent),
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = if (active) accent else IceWhite, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun QuickSettingsSheet(
    visible: Boolean,
    settings: VrSettings,
    isRecording: Boolean,
    onDismiss: () -> Unit,
    onToggleSbs: () -> Unit,
    onTogglePassthrough: () -> Unit,
    onToggleHandTracking: () -> Unit,
    onToggleSpatialAudio: () -> Unit,
    onRecenter: () -> Unit,
    onSetBrightness: (Float) -> Unit,
    onSetMasterVolume: (Float) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenRecording: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalLanguage.current
    val accent = Color(settings.uiThemePreset.accentHex)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 3 },
        exit = fadeOut() + slideOutVertically { it / 3 },
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 78.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = GlassSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                shadowElevation = 24.dp,
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(UiCopy.t(lang, "Quick Settings", "কুইক সেটিংস"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Text(
                            UiCopy.t(lang, "Close", "বন্ধ"),
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            modifier = Modifier.clickable(onClick = onDismiss).padding(6.dp),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickToggleTile("SBS VR", Icons.Filled.Visibility, settings.sbsVrMode, AirCyan, Modifier.weight(1f), onToggleSbs)
                        QuickToggleTile(UiCopy.t(lang, "Passthrough", "ক্যামেরা"), Icons.Filled.Videocam, settings.passthroughEnabled, EmeraldLive, Modifier.weight(1f), onTogglePassthrough)
                        QuickToggleTile(UiCopy.t(lang, "Hands", "হাত"), Icons.Filled.PanTool, settings.handTrackingEnabled, SunriseGold, Modifier.weight(1f), onToggleHandTracking)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickToggleTile(UiCopy.t(lang, "3D Audio", "3D অডিও"), Icons.Filled.SurroundSound, settings.spatialAudioEnabled, AuroraViolet, Modifier.weight(1f), onToggleSpatialAudio)
                        QuickToggleTile(UiCopy.t(lang, "Recenter", "সেন্টার"), Icons.Filled.CenterFocusStrong, false, AirCyan, Modifier.weight(1f), onRecenter)
                        QuickToggleTile(if (isRecording) "REC…" else UiCopy.t(lang, "Record", "রেকর্ড"), Icons.Filled.FiberManualRecord, isRecording, CoralAlert, Modifier.weight(1f), onOpenRecording)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(UiCopy.t(lang, "Brightness", "আলো"), style = MaterialTheme.typography.labelSmall, color = MistGrey, modifier = Modifier.width(68.dp))
                        Slider(value = settings.placeBrightness, onValueChange = onSetBrightness, valueRange = 0.3f..1.15f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(UiCopy.t(lang, "Volume", "সাউন্ড"), style = MaterialTheme.typography.labelSmall, color = MistGrey, modifier = Modifier.width(68.dp))
                        Slider(value = settings.masterVolume, onValueChange = onSetMasterVolume, valueRange = 0f..1f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = EmeraldLive, activeTrackColor = EmeraldLive))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = GlassSurfaceHigh,
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).clickable { onDismiss(); onOpenCalibration() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(UiCopy.t(lang, "VR Calibration", "ক্যালিব্রেশন"), style = MaterialTheme.typography.labelLarge, color = IceWhite)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, accent),
                            modifier = Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).clickable { onDismiss(); onOpenSettings() },
                        ) {
                            Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Settings, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(UiCopy.t(lang, "All Settings", "সব সেটিংস"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickToggleTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) accent.copy(alpha = 0.24f) else VoidBlack.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, if (active) accent else GlassBorder),
        modifier = modifier.height(62.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(4.dp)) {
            Icon(icon, contentDescription = label, tint = if (active) accent else IceWhite, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(3.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) accent else MistGrey, maxLines = 1)
        }
    }
}
