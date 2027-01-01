package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DeviceCapabilitiesReport
import com.example.core.LocalLanguage
import com.example.core.RecordingItem
import com.example.core.RecordingMode
import com.example.core.UiCopy
import com.example.core.VrSettings
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.VoidBlack

@Composable
fun RecordingDashboardScreen(
    settings: VrSettings,
    capabilities: DeviceCapabilitiesReport,
    isRecording: Boolean,
    isPaused: Boolean,
    recordingSeconds: Int,
    lastError: String?,
    recordings: List<RecordingItem>,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSetMode: (RecordingMode) -> Unit,
    onSetResolution: (Int) -> Unit,
    onSetFps: (Int) -> Unit,
    onSetBitrate: (Int) -> Unit,
    onToggleMic: () -> Unit,
    onStartOrStop: () -> Unit,
    onPauseOrResume: () -> Unit,
    onRefreshHistory: () -> Unit,
    onPlayRecording: (Uri) -> Unit,
    onDeleteRecording: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lang = LocalLanguage.current
    val timer = "%02d:%02d".format(recordingSeconds / 60, recordingSeconds % 60)

    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 780.dp)) {
            VrTopBar(
                title = UiCopy.t(lang, "Recording Studio", "রেকর্ডিং স্টুডিও"),
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
                trailing = {
                    IconButton(onClick = onRefreshHistory) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = AirCyan)
                    }
                },
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Live Recording Control Card
                item {
                    VrGlassCard(borderColor = if (isRecording) CoralAlert else AirCyan.copy(alpha = 0.55f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(
                                    text = if (isRecording) {
                                        if (isPaused) UiCopy.t(lang, "PAUSED", "বিরতি") else UiCopy.t(lang, "RECORDING LIVE", "লাইভ রেকর্ডিং")
                                    } else {
                                        UiCopy.t(lang, "Ready to Record", "রেকর্ডের জন্য প্রস্তুত")
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isRecording) CoralAlert else IceWhite,
                                )
                                Text(
                                    text = UiCopy.t(lang, "Saved to Movies/JIM VR", "সেভ হবে Movies/JIM VR-এ"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGrey,
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (isRecording) CoralAlert.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                border = BorderStroke(1.dp, if (isRecording) CoralAlert else GlassBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(Modifier.size(8.dp).background(if (isRecording && !isPaused) CoralAlert else MistGrey, CircleShape))
                                    Text(timer, fontFamily = SpatialMonoFamily, fontWeight = FontWeight.Bold, color = IceWhite)
                                }
                            }
                        }
                        if (!lastError.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(lastError, style = MaterialTheme.typography.labelSmall, color = CoralAlert)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onStartOrStop,
                                colors = ButtonDefaults.buttonColors(containerColor = if (isRecording) CoralAlert else EmeraldLive, contentColor = VoidBlack),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(50.dp),
                            ) {
                                Icon(if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isRecording) UiCopy.t(lang, "Stop & Save", "বন্ধ ও সেভ") else UiCopy.t(lang, "Start Recording", "রেকর্ডিং শুরু"),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (isRecording) {
                                OutlinedButton(
                                    onClick = onPauseOrResume,
                                    border = BorderStroke(1.dp, AirCyan),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(50.dp),
                                ) {
                                    Icon(if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null, tint = AirCyan)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isPaused) UiCopy.t(lang, "Resume", "চালু") else UiCopy.t(lang, "Pause", "বিরতি"), color = AirCyan)
                                }
                            }
                        }
                    }
                }

                // 5 Recording Modes
                item {
                    VrGlassCard(borderColor = GlassBorder) {
                        Text(UiCopy.t(lang, "Capture Mode (GPU Cropped)", "ক্যাপচার মোড"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(8.dp))
                        RecordingMode.entries.forEach { mode ->
                            val sel = settings.recMode == mode
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (sel) AirCyan.copy(alpha = 0.2f) else GlassSurfaceHigh.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, if (sel) AirCyan else GlassBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSetMode(mode) },
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(UiCopy.t(lang, mode.labelEn, mode.labelBn), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (sel) AirCyan else IceWhite)
                                    Text(UiCopy.t(lang, mode.descEn, mode.descBn), style = MaterialTheme.typography.bodySmall, color = MistGrey)
                                }
                            }
                        }
                    }
                }

                // Quality, FPS, Bitrate & Audio
                item {
                    VrGlassCard(borderColor = GlassBorder) {
                        Text(UiCopy.t(lang, "Encoding Quality", "ভিডিও কোয়ালিটি"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val resList = buildList {
                                add(720 to "720p")
                                if (capabilities.supports1080pRec) add(1080 to "1080p")
                                if (capabilities.supports1440pRec) add(1440 to "1440p")
                            }
                            resList.forEach { (h, label) ->
                                val sel = settings.recResolutionHeight == h
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) AirCyan.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.dp, if (sel) AirCyan else GlassBorder),
                                    modifier = Modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).clickable { onSetResolution(h) },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                        Text(label, fontFamily = SpatialMonoFamily, color = if (sel) AirCyan else IceWhite)
                                    }
                                }
                            }
                            listOf(30, 60).forEach { fps ->
                                if (fps == 60 && !capabilities.supports60FpsRec) return@forEach
                                val sel = settings.recFps == fps
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) EmeraldLive.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.dp, if (sel) EmeraldLive else GlassBorder),
                                    modifier = Modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).clickable { onSetFps(fps) },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                        Text("${fps} FPS", fontFamily = SpatialMonoFamily, color = if (sel) EmeraldLive else IceWhite)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(4, 8, 12, 16).forEach { mbps ->
                                val sel = settings.recBitrateMbps == mbps
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) AirCyan.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.dp, if (sel) AirCyan else GlassBorder),
                                    modifier = Modifier.height(38.dp).clip(RoundedCornerShape(10.dp)).clickable { onSetBitrate(mbps) },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text("$mbps Mbps", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = if (sel) AirCyan else IceWhite)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(UiCopy.t(lang, "Microphone Audio", "মাইক্রোফোন অডিও"), color = IceWhite, style = MaterialTheme.typography.bodyLarge)
                                Text(UiCopy.t(lang, "Records voice commentary (AAC 44.1 kHz)", "ভয়েস রেকর্ড হবে (AAC)"), color = MistGrey, style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(checked = settings.recMicAudio, onCheckedChange = { onToggleMic() }, colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = EmeraldLive))
                        }
                    }
                }

                // Recording History
                item {
                    Text(
                        UiCopy.t(lang, "Saved Recordings (${recordings.size})", "সেভ করা রেকর্ডিং (${recordings.size})"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = IceWhite,
                    )
                }

                if (recordings.isEmpty()) {
                    item {
                        VrGlassCard(borderColor = GlassBorder) {
                            Text(UiCopy.t(lang, "No recordings yet. Tap Start Recording above.", "এখনও কোনো রেকর্ডিং নেই। উপরে শুরু করুন।"), color = MistGrey)
                        }
                    }
                } else {
                    items(recordings, key = { it.id }) { item ->
                        VrGlassCard(borderColor = AirCyan.copy(alpha = 0.35f)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.displayName, style = MaterialTheme.typography.titleSmall, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val sizeMb = item.sizeBytes / (1024f * 1024f)
                                    val durSec = (item.durationMs / 1000L).toInt()
                                    Text(
                                        "${item.width}x${item.height} • %02d:%02d • %.1f MB".format(durSec / 60, durSec % 60, sizeMb),
                                        fontFamily = SpatialMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistGrey,
                                    )
                                }
                                IconButton(onClick = { onPlayRecording(Uri.parse(item.uriString)) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = EmeraldLive)
                                }
                                IconButton(onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/mp4"
                                        putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uriString))
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(share, "Share VR Video")) }
                                }) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share", tint = AirCyan)
                                }
                                IconButton(onClick = { onDeleteRecording(item.uriString) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = CoralAlert)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
