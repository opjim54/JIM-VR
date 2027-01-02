package com.jimvr.xr.ui.system

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jimvr.core.device.DeviceCapabilitiesSnapshot
import com.jimvr.core.device.FeatureSupportLevel
import com.jimvr.core.device.GraphicsQualityProfile
import com.jimvr.core.device.ThermalLevel
import com.jimvr.core.manual.ManualGuide
import com.jimvr.core.manual.ManualSectionGroup
import com.jimvr.core.manual.UserManualCatalog
import com.jimvr.core.optics.ViewerCatalog
import com.jimvr.core.tracking.HandInteractionState
import com.jimvr.core.tracking.HeadPoseState
import com.jimvr.xr.R
import com.jimvr.xr.data.AppLang
import com.jimvr.xr.data.AudioRoomPreset
import com.jimvr.xr.data.JimVrSettings
import com.jimvr.xr.data.RecordOutputMode
import com.jimvr.xr.data.SavedRecording
import com.jimvr.xr.recording.RecordingUiState
import com.jimvr.xr.tracking.ConnectedControllerInfo
import com.jimvr.xr.ui.places.FilterChipPill
import com.jimvr.xr.ui.theme.JimVrBrandMark
import com.jimvr.xr.ui.theme.JimVrColors
import com.jimvr.xr.ui.theme.ScreenHeaderWithHelp
import com.jimvr.xr.ui.theme.SpatialGlassCard
import java.util.Locale

// =====================================================================
//  1. VR Recording Center Screen (Android 14/15 Compliant)
// =====================================================================

@Composable
fun RecordingCenterScreen(
    settings: JimVrSettings,
    capabilities: DeviceCapabilitiesSnapshot,
    recordingState: RecordingUiState,
    savedRecordings: List<SavedRecording>,
    onUpdateSettings: ((JimVrSettings) -> JimVrSettings) -> Unit,
    onStartRecording: () -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onRefreshRecordings: () -> Unit,
    onPlayRecording: (Uri) -> Unit,
    onShareRecording: (Uri) -> Unit,
    onDeleteRecording: (Uri) -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    var pendingDelete by remember { mutableStateOf<SavedRecording?>(null) }

    val elapsedSec = recordingState.elapsedActiveMs / 1000L
    val elapsedFormatted = String.format(Locale.US, "%02d:%02d", elapsedSec / 60L, elapsedSec % 60L)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.rec_title),
                subtitle = stringResource(R.string.rec_subtitle),
                onOpenManualContext = onOpenManualContext
            )
        }

        // Live Capture Controls
        item {
            SpatialGlassCard(
                elevated = true,
                accentBorder = if (recordingState.isRecording) JimVrColors.AlertCrimson else JimVrColors.OpticCyan
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(
                            text = if (recordingState.isRecording) (if (recordingState.isPaused) "PAUSED · $elapsedFormatted" else "REC ● $elapsedFormatted") else (if (isBn) "রেকর্ডিং প্রস্তুত" else "Ready to Record"),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (recordingState.isRecording) JimVrColors.AlertCrimson else JimVrColors.TextPrimary
                        )
                        if (recordingState.statusMessage.isNotBlank()) {
                            Text(recordingState.statusMessage, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
                        }
                    }
                    Icon(Icons.Rounded.FiberManualRecord, contentDescription = null, tint = if (recordingState.isRecording) JimVrColors.AlertCrimson else JimVrColors.TextMuted)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!recordingState.isRecording) {
                        Button(
                            onClick = onStartRecording,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = JimVrColors.AlertCrimson, contentColor = Color.White)
                        ) {
                            Icon(Icons.Rounded.FiberManualRecord, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.rec_start), fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { if (recordingState.isPaused) onResumeRecording() else onPauseRecording() },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(if (recordingState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (recordingState.isPaused) stringResource(R.string.action_resume) else stringResource(R.string.action_pause))
                        }
                        Button(
                            onClick = onStopRecording,
                            modifier = Modifier.weight(1.2f).height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = JimVrColors.AlertCrimson)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.rec_stop), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.rec_consent_note), style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted)
            }
        }

        // Format & Encoder-Capped Settings
        item {
            SpatialGlassCard {
                Text(if (isBn) "আউটপুট ফরম্যাট" else "Output Framing Mode", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        RecordOutputMode.UPRIGHT_9_16 to "9:16 Vertical",
                        RecordOutputMode.LANDSCAPE_16_9 to "16:9 Landscape",
                        RecordOutputMode.SINGLE_EYE to "Single Eye",
                        RecordOutputMode.SBS_STEREO to "SBS Stereo"
                    ).forEach { (m, lbl) ->
                        FilterChipPill(lbl, settings.recordMode == m) { onUpdateSettings { it.copy(recordMode = m) } }
                    }
                }
                Spacer(Modifier.height(10.dp))
                val resChoices = listOf(720, 1080, 1440).filter { it <= capabilities.maxEncoderHeight.coerceAtLeast(1080) }
                Text(if (isBn) "রেজোলিউশন (এনকোডার সীমা: ${capabilities.maxEncoderHeight}p)" else "Resolution (Device Encoder Cap: ${capabilities.maxEncoderHeight}p)", style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    resChoices.forEach { h ->
                        FilterChipPill("${h}p", settings.recordResolutionHeight == h) { onUpdateSettings { it.copy(recordResolutionHeight = h) } }
                    }
                    FilterChipPill("30 FPS", settings.recordFps == 30) { onUpdateSettings { it.copy(recordFps = 30) } }
                    if (capabilities.maxEncoderFps >= 60) {
                        FilterChipPill("60 FPS", settings.recordFps == 60) { onUpdateSettings { it.copy(recordFps = 60) } }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Bitrate: ${settings.recordBitrateMbps} Mbps", style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextSecondary)
                Slider(
                    value = settings.recordBitrateMbps.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(recordBitrateMbps = v.toInt()) } },
                    valueRange = 4f..20f
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.rec_mic_audio), style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextPrimary)
                    Switch(checked = settings.recordMicAudio, onCheckedChange = { v -> onUpdateSettings { it.copy(recordMicAudio = v) } })
                }
            }
        }

        // Saved Recordings Library
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.rec_history_title), style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
                IconButton(onClick = onRefreshRecordings) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = JimVrColors.OpticCyan) }
            }
        }

        if (savedRecordings.isEmpty()) {
            item { SpatialGlassCard { Text(stringResource(R.string.rec_empty), color = JimVrColors.TextSecondary) } }
        } else {
            items(savedRecordings, key = { it.id }) { rec ->
                val sizeMb = String.format(Locale.US, "%.1f MB", rec.sizeBytes / (1024f * 1024f))
                SpatialGlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.displayName, style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$sizeMb · ${(rec.durationMs / 1000L)}s", style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted)
                        }
                        Row {
                            IconButton(onClick = { onPlayRecording(rec.uri) }) { Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = JimVrColors.OpticCyan) }
                            IconButton(onClick = { onShareRecording(rec.uri) }) { Icon(Icons.Rounded.Share, contentDescription = "Share", tint = JimVrColors.SignalEmerald) }
                            IconButton(onClick = { pendingDelete = rec }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = JimVrColors.AlertCrimson) }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { rec ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = Color(0xFF0E172A),
            title = { Text(stringResource(R.string.action_delete), color = JimVrColors.TextPrimary) },
            text = { Text("${rec.displayName}\n\n${stringResource(R.string.rec_delete_confirm)}", color = JimVrColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = { val u = rec.uri; pendingDelete = null; onDeleteRecording(u) },
                    colors = ButtonDefaults.buttonColors(containerColor = JimVrColors.AlertCrimson)
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

// =====================================================================
//  2. Calibration Center Screen (All 46 Viewers + Optics + Head/Hand Live Test)
// =====================================================================

@Composable
fun CalibrationCenterScreen(
    settings: JimVrSettings,
    headPose: HeadPoseState,
    handState: HandInteractionState,
    handAccelerator: String,
    onUpdateSettings: ((JimVrSettings) -> JimVrSettings) -> Unit,
    onRecenterHead: () -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    var viewerSearch by remember { mutableStateOf("") }
    val activeViewer = ViewerCatalog.findById(settings.viewerId)
    val matchingViewers = remember(viewerSearch) {
        ViewerCatalog.all.filter {
            viewerSearch.isBlank() || it.name.contains(viewerSearch, true) || it.brand.contains(viewerSearch, true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.calib_title),
                subtitle = stringResource(R.string.calib_subtitle),
                onOpenManualContext = onOpenManualContext
            )
        }

        // Optical Alignment Stereoscopic Crosshair Preview
        item {
            SpatialGlassCard(elevated = true, accentBorder = JimVrColors.OpticCyan) {
                Text("${activeViewer.brand} ${activeViewer.name} · FOV ${activeViewer.fovDeg.toInt()}° · k1=${activeViewer.k1} k2=${activeViewer.k2}", style = MaterialTheme.typography.titleMedium, color = JimVrColors.OpticCyan)
                Spacer(Modifier.height(8.dp))
                Canvas(modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF050811))) {
                    val mid = size.width * 0.5f
                    val ipdOffset = ((settings.ipdMm - 64f) / 20f) * (size.width * 0.08f)
                    val lCx = size.width * 0.25f - ipdOffset
                    val rCx = size.width * 0.75f + ipdOffset
                    val cy = size.height * 0.5f
                    val rad = (size.height * 0.34f * settings.fovScale).coerceIn(22f, size.height * 0.45f)
                    drawLine(Color.White.copy(alpha = 0.35f), Offset(mid, 0f), Offset(mid, size.height), 2f)
                    listOf(lCx, rCx).forEach { cx ->
                        drawCircle(JimVrColors.OpticCyan, rad, Offset(cx, cy), style = Stroke(2.5f))
                        drawCircle(JimVrColors.PrismIndigo, rad * 0.52f, Offset(cx, cy), style = Stroke(1.5f))
                        drawLine(Color.White, Offset(cx - 12f, cy), Offset(cx + 12f, cy), 2f)
                        drawLine(Color.White, Offset(cx, cy - 12f), Offset(cx, cy + 12f), 2f)
                    }
                }
                Spacer(Modifier.height(10.dp))
                CalibSlider("${stringResource(R.string.calib_ipd)}: ${"%.1f".format(settings.ipdMm)} mm", settings.ipdMm, 52f..76f) { v -> onUpdateSettings { it.copy(ipdMm = v) } }
                CalibSlider("${stringResource(R.string.calib_fov)}: ${(settings.fovScale * 100).toInt()}%", settings.fovScale, 0.75f..1.25f) { v -> onUpdateSettings { it.copy(fovScale = v) } }
                CalibSlider("${stringResource(R.string.calib_barrel)}: ${(settings.barrelScale * 100).toInt()}%", settings.barrelScale, 0f..1.6f) { v -> onUpdateSettings { it.copy(barrelScale = v) } }
                CalibSlider("${stringResource(R.string.calib_chromatic)}: ${"%.4f".format(settings.chromaticCorrection)}", settings.chromaticCorrection, 0f..0.02f) { v -> onUpdateSettings { it.copy(chromaticCorrection = v) } }
                CalibSlider("${stringResource(R.string.calib_hand_sens)}: ${"%.2f".format(settings.handSensitivity)}x", settings.handSensitivity, 0.5f..1.8f) { v -> onUpdateSettings { it.copy(handSensitivity = v) } }
            }
        }

        // Live Head & Hand Calibration Telemetry
        item {
            SpatialGlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isBn) "লাইভ হেড ও হ্যান্ড টেস্ট" else "Live Head & Hand Calibration Test", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                        Text("Yaw ${headPose.yawDeg.toInt()}° · Pitch ${headPose.pitchDeg.toInt()}° · Roll ${headPose.rollDeg.toInt()}° (${headPose.driftStatus})", style = MaterialTheme.typography.labelSmall, color = JimVrColors.OpticCyan)
                        Text("Hand: ${if (handState.tracked) "TRACKED (${if (handState.isPinching) "PINCH" else "OPEN"})" else "Waiting"} · $handAccelerator", style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextSecondary)
                    }
                    Button(onClick = onRecenterHead, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "সেন্টার" else "Recenter")
                    }
                }
            }
        }

        // Searchable 46 Headset Presets
        item {
            OutlinedTextField(
                value = viewerSearch,
                onValueChange = { viewerSearch = it },
                placeholder = { Text(if (isBn) "৪৬টি হেডসেট খুঁজুন (Shinecon, VR Box, BOBOVR)…" else "Search all 46 VR headsets (Shinecon, VR Box, BOBOVR)…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = JimVrColors.OpticCyan) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(matchingViewers, key = { it.id }) { viewer ->
            val sel = viewer.id == settings.viewerId
            SpatialGlassCard(
                accentBorder = if (sel) JimVrColors.OpticCyan else null,
                onClick = { onUpdateSettings { it.copy(viewerId = viewer.id, ipdMm = viewer.lensSeparationMm) } }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("${viewer.brand} ${viewer.name}", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                        Text("FOV ${viewer.fovDeg.toInt()}° · IPD ${viewer.lensSeparationMm.toInt()}mm · k1=${viewer.k1} · k2=${viewer.k2}", style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted)
                    }
                    if (sel) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = JimVrColors.OpticCyan)
                }
            }
        }
    }
}

@Composable
private fun CalibSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextSecondary)
    Slider(value = value, onValueChange = onChange, valueRange = range)
}

// =====================================================================
//  3. Controller Center Screen
// =====================================================================

@Composable
fun ControllerCenterScreen(
    settings: JimVrSettings,
    controllers: List<ConnectedControllerInfo>,
    lastInputLabel: String,
    onRefreshControllers: () -> Unit,
    onTogglePauseHandOnController: (Boolean) -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.nav_controllers),
                subtitle = if (isBn) "ব্লুটুথ গেমপ্যাড, ইউএসবি কন্ট্রোলার ও ভিআর রিমোট" else "Bluetooth Gamepads, USB Controllers & VR Box Remotes",
                onOpenManualContext = onOpenManualContext
            )
        }
        item {
            SpatialGlassCard(elevated = true, accentBorder = JimVrColors.PrismIndigo) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(if (isBn) "সংযুক্ত কন্ট্রোলার: ${controllers.size}" else "Connected Controllers: ${controllers.size}", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                        Text("${if (isBn) "সর্বশেষ ইনপুট" else "Live Input Test"}: $lastInputLabel", style = MaterialTheme.typography.labelLarge, color = JimVrColors.OpticCyan)
                    }
                    IconButton(onClick = onRefreshControllers) { Icon(Icons.Rounded.Refresh, contentDescription = "Scan", tint = JimVrColors.OpticCyan) }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isBn) "কন্ট্রোলার থাকলে হ্যান্ড ট্র্যাকিং পজ করুন" else "Auto-pause Hand Tracking while controller active", style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary, modifier = Modifier.weight(1f))
                    Switch(checked = settings.pauseHandOnController, onCheckedChange = onTogglePauseHandOnController)
                }
            }
        }
        if (controllers.isEmpty()) {
            item {
                SpatialGlassCard {
                    Text(
                        text = if (isBn) "কোনো গেমপ্যাড সংযুক্ত নেই। অ্যান্ড্রয়েড ব্লুটুথ সেটিংস থেকে Xbox, PlayStation বা VR Remote পেয়ার করে রিফ্রেশ চাপুন।" else "No HID gamepad connected yet. Pair an Xbox, PlayStation, Nintendo, or VR Box Bluetooth remote in Android Settings, then tap Refresh.",
                        color = JimVrColors.TextSecondary
                    )
                }
            }
        } else {
            items(controllers, key = { it.deviceId }) { c ->
                SpatialGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = JimVrColors.SignalEmerald)
                        Column {
                            Text(c.name, style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                            Text(c.profile, style = MaterialTheme.typography.labelSmall, color = JimVrColors.OpticCyan)
                        }
                    }
                }
            }
        }
        item {
            SpatialGlassCard {
                Text(if (isBn) "ডিফল্ট বাটন ম্যাপ" else "Standard Button Mapping", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text("• A / Enter / Volume Up → Select / Click", color = JimVrColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                Text("• B / Back → Back / Exit VR", color = JimVrColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                Text("• Start / Y / Menu → Toggle HUD / Navigator", color = JimVrColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                Text("• X / Volume Down → Recenter Head View", color = JimVrColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// =====================================================================
//  4. Device Compatibility Center Screen (Honest Capability Report)
// =====================================================================

@Composable
fun DeviceCompatibilityScreen(
    settings: JimVrSettings,
    capabilities: DeviceCapabilitiesSnapshot,
    thermalLevel: ThermalLevel,
    tempC: Float,
    batteryPct: Int,
    onApplyRecommendedProfile: (GraphicsQualityProfile) -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.device_title),
                subtitle = stringResource(R.string.device_subtitle),
                onOpenManualContext = onOpenManualContext
            )
        }
        item {
            SpatialGlassCard(elevated = true, accentBorder = JimVrColors.SignalEmerald) {
                Text("${capabilities.manufacturer} ${capabilities.model}", style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
                Text("Android API ${capabilities.apiLevel} · ${capabilities.totalRamMb} MB RAM · ${capabilities.cpuCores} Cores · ${capabilities.maxRefreshRateHz.toInt()} Hz · GLES ${capabilities.glesMajorVersion}.0", style = MaterialTheme.typography.labelSmall, color = JimVrColors.OpticCyan)
                Spacer(Modifier.height(6.dp))
                Text("Thermal: ${if (isBn) thermalLevel.labelBn else thermalLevel.labelEn} (${String.format(Locale.US, "%.1f", tempC)}°C) · Battery $batteryPct%", style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onApplyRecommendedProfile(capabilities.recommendedProfile) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JimVrColors.SignalEmerald, contentColor = Color(0xFF04131E))
                ) {
                    Text("${stringResource(R.string.device_apply_rec)} (${capabilities.recommendedProfile.name})", fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            SpatialGlassCard {
                CapabilityRow(if (isBn) "6DoF ট্র্যাকিং (ARCore)" else "6DoF Positional Tracking (ARCore)", capabilities.sixDofSupport)
                CapabilityRow(if (isBn) "3DoF জাইরোস্কোপ" else "3DoF Hardware Gyroscope", if (capabilities.hasGyroscope) FeatureSupportLevel.SUPPORTED else FeatureSupportLevel.LIMITED_FALLBACK)
                CapabilityRow(if (isBn) "হ্যান্ড ট্র্যাকিং (MediaPipe)" else "Bare-Hand Tracking (MediaPipe)", capabilities.handTrackingSupport)
                CapabilityRow(if (isBn) "৯০Hz স্মুথ ডিসপ্লে" else "90Hz High Refresh Rate", if (capabilities.maxRefreshRateHz >= 89.5f) FeatureSupportLevel.SUPPORTED else FeatureSupportLevel.LIMITED_FALLBACK)
                CapabilityRow(if (isBn) "তৃতীয় পক্ষের অ্যাপ এম্বেডিং" else "Third-Party App Embedding (Shizuku)", capabilities.thirdPartyWindowSupport)
                CapabilityRow(if (isBn) "ভিআর স্ক্রিন রেকর্ডিং (H.264)" else "VR Video Recording (${capabilities.maxEncoderHeight}p)", FeatureSupportLevel.SUPPORTED)
                CapabilityRow(if (isBn) "মাইক্রোফোন ও ভয়েস কমান্ড" else "Microphone & Voice Commands", if (capabilities.hasMicrophone) FeatureSupportLevel.SUPPORTED else FeatureSupportLevel.UNAVAILABLE)
            }
        }
    }
}

@Composable
private fun CapabilityRow(label: String, level: FeatureSupportLevel) {
    val (res, col) = when (level) {
        FeatureSupportLevel.SUPPORTED -> R.string.support_supported to JimVrColors.SignalEmerald
        FeatureSupportLevel.LIMITED_FALLBACK -> R.string.support_fallback to JimVrColors.CinemaAmber
        FeatureSupportLevel.UNAVAILABLE -> R.string.support_unavailable to JimVrColors.TextMuted
    }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextPrimary, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(col.copy(alpha = 0.16f))
                .border(1.dp, col.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            Text(stringResource(res), color = col, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// =====================================================================
//  5. Dedicated Offline Searchable Bilingual USER MANUAL (All 27 Guides)
// =====================================================================

@Composable
fun UserManualScreen(
    settings: JimVrSettings,
    initialGuideId: String?,
    onClearInitialGuide: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    var search by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<ManualSectionGroup?>(null) }
    var openedGuide by remember(initialGuideId) {
        mutableStateOf<ManualGuide?>(initialGuideId?.let { UserManualCatalog.findById(it) })
    }

    if (openedGuide != null) {
        val g = openedGuide!!
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        onClick = { openedGuide = null; onClearInitialGuide() },
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f))
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text("${if (isBn) "গাইড" else "Guide"} #${g.number} · ${if (isBn) g.group.labelBn else g.group.labelEn}", style = MaterialTheme.typography.labelSmall, color = JimVrColors.OpticCyan)
                        Text(if (isBn) g.titleBn else g.titleEn, style = MaterialTheme.typography.headlineSmall, color = JimVrColors.TextPrimary)
                    }
                }
            }
            item {
                SpatialGlassCard(elevated = true, accentBorder = JimVrColors.OpticCyan) {
                    Text(if (isBn) g.summaryBn else g.summaryEn, style = MaterialTheme.typography.bodyLarge, color = JimVrColors.TextPrimary)
                }
            }
            item {
                ManualDetailCard(stringResource(R.string.manual_when_to_use), if (isBn) g.whenToUseBn else g.whenToUseEn)
            }
            item {
                SpatialGlassCard {
                    Text(stringResource(R.string.manual_steps), style = MaterialTheme.typography.titleMedium, color = JimVrColors.OpticCyan)
                    Spacer(Modifier.height(8.dp))
                    val steps = if (isBn) g.stepsBn else g.stepsEn
                    steps.forEachIndexed { idx, s ->
                        Text("${idx + 1}. $s", style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextPrimary, modifier = Modifier.padding(vertical = 4.dp))
                    }
                }
            }
            item { ManualDetailCard(stringResource(R.string.manual_controls), if (isBn) g.controlsBn else g.controlsEn) }
            item { ManualDetailCard(stringResource(R.string.manual_example), if (isBn) g.exampleBn else g.exampleEn) }
            item { ManualDetailCard(stringResource(R.string.manual_mistakes), if (isBn) g.mistakesBn else g.mistakesEn, accent = JimVrColors.CinemaAmber) }
            item { ManualDetailCard(stringResource(R.string.manual_requirements), if (isBn) g.requirementsBn else g.requirementsEn) }
        }
        return
    }

    val results = remember(search, selectedGroup) {
        UserManualCatalog.search(search).filter { selectedGroup == null || it.group == selectedGroup }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column {
                Text(stringResource(R.string.manual_title), style = MaterialTheme.typography.headlineSmall, color = JimVrColors.CinemaAmber)
                Text(stringResource(R.string.manual_subtitle), style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(stringResource(R.string.manual_search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = JimVrColors.CinemaAmber) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChipPill(if (isBn) "সব (২৭)" else "All (27)", selectedGroup == null) { selectedGroup = null }
                ManualSectionGroup.entries.forEach { grp ->
                    FilterChipPill(if (isBn) grp.labelBn else grp.labelEn, selectedGroup == grp) { selectedGroup = grp }
                }
            }
        }
        items(results, key = { it.id }) { guide ->
            SpatialGlassCard(onClick = { openedGuide = guide }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("#${guide.number} · ${if (isBn) guide.group.labelBn else guide.group.labelEn}", style = MaterialTheme.typography.labelSmall, color = JimVrColors.CinemaAmber)
                }
                Spacer(Modifier.height(3.dp))
                Text(if (isBn) guide.titleBn else guide.titleEn, style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                Spacer(Modifier.height(3.dp))
                Text(if (isBn) guide.summaryBn else guide.summaryEn, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ManualDetailCard(heading: String, body: String, accent: Color? = null) {
    SpatialGlassCard(accentBorder = accent) {
        Text(heading, style = MaterialTheme.typography.titleMedium, color = accent ?: JimVrColors.OpticCyan)
        Spacer(Modifier.height(5.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
    }
}

// =====================================================================
//  6. Settings, Audio, Tracking, Reset & About Screen
// =====================================================================

@Composable
fun SettingsScreen(
    settings: JimVrSettings,
    capabilities: DeviceCapabilitiesSnapshot,
    onUpdateSettings: ((JimVrSettings) -> JimVrSettings) -> Unit,
    onTestSpatialAudio: () -> Unit,
    onResetSettingsConfirmed: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenManualContext: () -> Unit
) {
    val ctx = LocalContext.current
    val isBn = settings.language == AppLang.BN
    var showResetDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var copiedDiag by remember { mutableStateOf(false) }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_version_label),
                onOpenManualContext = onOpenManualContext
            )
        }

        // Language
        item {
            SpatialGlassCard(accentBorder = JimVrColors.OpticCyan) {
                Text(stringResource(R.string.settings_language_section), style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChipPill("English", settings.language == AppLang.EN) { onUpdateSettings { it.copy(language = AppLang.EN) } }
                    FilterChipPill("বাংলা (Bangla)", settings.language == AppLang.BN) { onUpdateSettings { it.copy(language = AppLang.BN) } }
                }
            }
        }

        // Graphics & Performance
        item {
            SpatialGlassCard {
                Text(stringResource(R.string.settings_graphics_section), style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GraphicsQualityProfile.entries.forEach { p ->
                        FilterChipPill(p.name, settings.graphicsProfile == p) { onUpdateSettings { it.copy(graphicsProfile = p, autoGraphicsProfile = false) } }
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingsSwitch(if (isBn) "৯০Hz স্মুথ মোড (ডিসপ্লে সমর্থিত হলে)" else "Prefer 90Hz Refresh (Display-gated: ${capabilities.maxRefreshRateHz.toInt()}Hz)", settings.prefer90Fps, enabled = capabilities.maxRefreshRateHz >= 89.5f) { v ->
                    onUpdateSettings { it.copy(prefer90Fps = v) }
                }
                SettingsSwitch(stringResource(R.string.qs_reduced_motion), settings.reducedMotion) { v ->
                    onUpdateSettings { it.copy(reducedMotion = v) }
                }
            }
        }

        // Spatial Audio & Acoustics
        item {
            SpatialGlassCard {
                Text(stringResource(R.string.settings_audio_section), style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                SettingsSwitch(stringResource(R.string.qs_spatial_audio), settings.masterSoundEnabled) { v -> onUpdateSettings { it.copy(masterSoundEnabled = v) } }
                SettingsSwitch(if (isBn) "সিনেমা রুম অ্যাকোস্টিক রিভার্ব" else "Cinema Room Acoustics Reverb", settings.spatialReverbEnabled) { v -> onUpdateSettings { it.copy(spatialReverbEnabled = v) } }
                CalibSlider("Master Volume: ${(settings.masterVolume * 100).toInt()}%", settings.masterVolume, 0f..1f) { v -> onUpdateSettings { it.copy(masterVolume = v) } }
                CalibSlider("Ambience: ${(settings.ambienceVolume * 100).toInt()}%", settings.ambienceVolume, 0f..1f) { v -> onUpdateSettings { it.copy(ambienceVolume = v) } }
                CalibSlider("SFX: ${(settings.sfxVolume * 100).toInt()}%", settings.sfxVolume, 0f..1f) { v -> onUpdateSettings { it.copy(sfxVolume = v) } }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioRoomPreset.entries.forEach { preset ->
                        FilterChipPill(preset.name.replace('_', ' '), settings.audioRoomPreset == preset) { onUpdateSettings { it.copy(audioRoomPreset = preset) } }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onTestSpatialAudio, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "৩ডি স্প্যাশাল অডিও টেস্ট করুন" else "Play 3D Spatial Audio Sweep Test")
                }
            }
        }

        // Tracking Controls
        item {
            SpatialGlassCard {
                Text(stringResource(R.string.settings_tracking_section), style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                SettingsSwitch("ARCore 6DoF (${if (capabilities.arCoreSupported) "Supported" else "Unavailable"})", settings.arCore6DofEnabled, enabled = capabilities.arCoreSupported) { v ->
                    onUpdateSettings { it.copy(arCore6DofEnabled = v) }
                }
                SettingsSwitch(stringResource(R.string.qs_hand_tracking), settings.handTrackingEnabled) { v -> onUpdateSettings { it.copy(handTrackingEnabled = v) } }
                SettingsSwitch(stringResource(R.string.qs_gaze_dwell), settings.gazeDwellEnabled) { v -> onUpdateSettings { it.copy(gazeDwellEnabled = v) } }
                SettingsSwitch(if (isBn) "পাম মেনু জেসচার" else "Open-Palm Floating Menu Gesture", settings.palmMenuEnabled) { v -> onUpdateSettings { it.copy(palmMenuEnabled = v) } }
            }
        }

        // Reset, Diagnostics & About
        item {
            SpatialGlassCard {
                Text(stringResource(R.string.settings_reset_section), style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onReplayOnboarding, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Text(if (isBn) "সেটআপ আবার দেখুন" else "Replay Setup", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val summary = "JIM-VR v2.0.0 | ${capabilities.manufacturer} ${capabilities.model} | API ${capabilities.apiLevel} | RAM ${capabilities.totalRamMb}MB | Gyro=${capabilities.hasGyroscope} | ARCore=${capabilities.arCoreSupported} | Tier=${settings.graphicsProfile}"
                            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("JIM-VR Diag", summary))
                            copiedDiag = true
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (copiedDiag) "Copied!" else (if (isBn) "ডায়াগনস্টিক" else "Copy Diag"), fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showAboutDialog = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_about_title))
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JimVrColors.AlertCrimson.copy(alpha = 0.85f))
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_reset_btn))
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = Color(0xFF0E172A),
            icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = JimVrColors.CinemaAmber) },
            title = { Text(stringResource(R.string.settings_reset_btn), color = JimVrColors.TextPrimary) },
            text = { Text(stringResource(R.string.settings_reset_confirm), color = JimVrColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = { showResetDialog = false; onResetSettingsConfirmed() },
                    colors = ButtonDefaults.buttonColors(containerColor = JimVrColors.AlertCrimson)
                ) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = Color(0xFF0E172A),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    JimVrBrandMark(size = 36.dp)
                    Text("JIM-VR v2.0.0", color = JimVrColors.TextPrimary)
                }
            },
            text = {
                Text(
                    text = "JIM-VR Clean-Slate Android Spatial XR Platform.\n\n" +
                        "Open-Source & Asset Licenses:\n" +
                        "• AndroidX, Jetpack Compose, CameraX, Media3 ExoPlayer, ARCore, MediaPipe Hand Landmarker — Apache 2.0\n" +
                        "• Shizuku API (optional) — Apache 2.0 / MIT\n" +
                        "• Poly Haven Photographed 360° HDRIs & 3D Photogrammetry Models — CC0 1.0 Public Domain\n" +
                        "• Space Grotesk, Hind Siliguri, JetBrains Mono — SIL OFL 1.1\n" +
                        "• Google ML Kit On-Device Text Recognition — Google ML Kit Terms\n\n" +
                        "Zero GPL-3.0 or closed-source third-party code included.",
                    color = JimVrColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = { Button(onClick = { showAboutDialog = false }) { Text(stringResource(R.string.action_close)) } }
        )
    }
}

@Composable
private fun SettingsSwitch(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (enabled) JimVrColors.TextPrimary else JimVrColors.TextMuted, modifier = Modifier.weight(1f))
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}

// =====================================================================
//  7. Notifications & System Alerts Center (100% Real Telemetry)
// =====================================================================

@Composable
fun NotificationsCenterScreen(
    settings: JimVrSettings,
    alerts: List<Pair<String, String>>,
    onClearAlerts: () -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.nav_notifications),
                subtitle = if (isBn) "সিস্টেম, থার্মাল ও সেশন সতর্কতা" else "Live system, thermal & recording session notices",
                onOpenManualContext = onOpenManualContext
            )
        }
        if (alerts.isNotEmpty()) {
            item {
                OutlinedButton(onClick = onClearAlerts) { Text(if (isBn) "সব মুছুন" else "Clear Notices") }
            }
            items(alerts) { (title, msg) ->
                SpatialGlassCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = JimVrColors.OpticCyan)
                        Column {
                            Text(title, style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                            Text(msg, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
                        }
                    }
                }
            }
        } else {
            item {
                SpatialGlassCard {
                    Text(if (isBn) "কোনো সক্রিয় সতর্কতা নেই — JIM-VR স্বাভাবিকভাবে চলছে।" else "All systems nominal — no active warnings or unread notices.", color = JimVrColors.TextSecondary)
                }
            }
        }
    }
}
