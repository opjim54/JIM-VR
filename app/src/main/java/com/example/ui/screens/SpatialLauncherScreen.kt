package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.HandCursorState
import com.example.core.HeadPose
import com.example.core.LocalBrandName
import com.example.core.LocalStrings
import com.example.core.PlacesCatalog
import com.example.core.UiCopy
import com.example.core.VrDestination
import com.example.core.VrSettings
import com.example.ui.components.FpsPill
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.StatusChip
import com.example.ui.components.VrGlassCard
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SkyGlow
import com.example.ui.theme.SpatialDisplayFamily
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt

private data class HomeTile(
    val dest: VrDestination,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String,
)

/**
 * Meta Quest Horizon OS-inspired JIM-VR Spatial Home.
 * Showcases the live animated Place portal, Recent Apps strip, Quick Controls,
 * Telemetry, and full categorized platform destinations.
 */
@Composable
fun SpatialLauncherScreen(
    settings: VrSettings,
    headPose: HeadPose,
    handCursor: HandCursorState,
    measuredFps: Int,
    isRecording: Boolean,
    recordingSeconds: Int,
    onNavigate: (VrDestination) -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleSbs: () -> Unit,
    onTogglePassthrough: () -> Unit,
    onToggleSpatialAudio: () -> Unit,
    onToggleRecording: () -> Unit,
    onVoiceCommand: () -> Unit,
    onRecenter: () -> Unit,
) {
    val s = LocalStrings.current
    val brand = LocalBrandName.current
    val lang = settings.language
    val accent = Color(settings.uiThemePreset.accentHex)
    val activePlace = remember(settings.environment) { PlacesCatalog.byEnv(settings.environment) }

    val recentDests = remember(settings.recentAppsCsv) {
        settings.recentAppsCsv.split(',')
            .mapNotNull { key -> VrDestination.entries.firstOrNull { it.name == key.trim() } }
            .take(6)
    }

    val coreTiles = listOf(
        HomeTile(VrDestination.PLACES, UiCopy.t(lang, "Places (${PlacesCatalog.count})", "প্লেসেস (${PlacesCatalog.count})"), activePlace.title(lang), Icons.Filled.Landscape, EmeraldLive, "tile_places"),
        HomeTile(VrDestination.VR_ARCADE, UiCopy.t(lang, "VR Arcade", "VR আর্কেড"), UiCopy.t(lang, "${com.example.core.VrGameCatalog.count} playable games", "${com.example.core.VrGameCatalog.count}টি VR গেম"), Icons.Filled.SportsEsports, SunriseGold, "tile_arcade"),
        HomeTile(VrDestination.CINEMA, s.appCinema, UiCopy.t(lang, "Curved • 3D • 180° • 360°", "কার্ভড • 3D • 360°"), Icons.Filled.Movie, AuroraViolet, "tile_cinema"),
        HomeTile(VrDestination.FLOATING_ROOM, s.appMultitask, UiCopy.t(lang, "Pinned multi-windows", "পিন করা উইন্ডো"), Icons.Filled.Layers, AirCyan, "tile_room"),
        HomeTile(VrDestination.APP_LIBRARY, UiCopy.t(lang, "App Library", "অ্যাপ লাইব্রেরি"), UiCopy.t(lang, "Tools, WebXR & Apps", "টুলস, WebXR ও অ্যাপ"), Icons.Filled.Apps, SkyGlow, "tile_library"),
        HomeTile(VrDestination.RECORDING_DASHBOARD, UiCopy.t(lang, "Recording Studio", "রেকর্ডিং স্টুডিও"), UiCopy.t(lang, "SBS • Single-Eye • 9:16", "SBS • 9:16 রেকর্ডিং"), Icons.Filled.FiberManualRecord, CoralAlert, "tile_recording"),
        HomeTile(VrDestination.CALIBRATION_CENTER, UiCopy.t(lang, "VR Calibration", "VR ক্যালিব্রেশন"), UiCopy.t(lang, "46 headset profiles", "৪৬ হেডসেট প্রোফাইল"), Icons.Filled.Tune, AirCyan, "tile_calibration"),
        HomeTile(VrDestination.HAND_GUIDE, s.appHandGuide, if (handCursor.usingMediaPipe) "MediaPipe 21-Joint" else "Hand & Gaze", Icons.Filled.PanTool, EmeraldLive, "tile_hand"),
        HomeTile(VrDestination.KOPA_GAME, s.appKopa, s.appKopaSub, Icons.Filled.SportsEsports, CoralAlert, "tile_kopa"),
        HomeTile(VrDestination.AIR_DRAW, UiCopy.t(lang, "Air Draw 3D", "এয়ার ড্র 3D"), UiCopy.t(lang, "Neon painting + export", "নিওন পেইন্ট ও সেভ"), Icons.Filled.Brush, Color(0xFFFF59C7), "tile_airdraw"),
        HomeTile(VrDestination.ONUBAD, s.appOnubad, s.appOnubadSub, Icons.Filled.Translate, EmeraldLive, "tile_onubad"),
        HomeTile(VrDestination.COMPANION_CONTROLLER, UiCopy.t(lang, "Phone Remote", "ফোন রিমোট"), UiCopy.t(lang, "2nd phone controller", "২য় ফোন কন্ট্রোলার"), Icons.Filled.PhoneAndroid, SunriseGold, "tile_companion"),
        HomeTile(VrDestination.DEVICE_INFO, UiCopy.t(lang, "Device Info", "ডিভাইস তথ্য"), UiCopy.t(lang, "Sensors • ARCore • Hz", "সেন্সর • ARCore • Hz"), Icons.Filled.Memory, SkyGlow, "tile_device"),
        HomeTile(VrDestination.MISSIONS, UiCopy.t(lang, "Missions & XP", "মিশন ও XP"), "Lv ${(settings.xpPoints / 250) + 1} • ${settings.xpPoints} XP", Icons.Filled.EmojiEvents, SunriseGold, "tile_missions"),
        HomeTile(VrDestination.SETTINGS, s.appSettings, UiCopy.t(lang, "7 XR categories", "৭টি XR ক্যাটাগরি"), Icons.Filled.Settings, MistGrey, "tile_settings"),
    )

    Box(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 820.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 98.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Spatial Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(accent, AuroraViolet))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.ViewInAr, contentDescription = brand, tint = VoidBlack, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text(brand, fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(activePlace.title(lang), style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FpsPill(fps = measuredFps)
                        LanguageTogglePill(onClick = onToggleLanguage)
                    }
                }
            }

            // Hero Spatial Portal Card (transparent glass over the LIVE animated 3D place!)
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
                    color = VoidBlack.copy(alpha = 0.32f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), VoidBlack.copy(alpha = 0.58f))))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            StatusChip(label = UiCopy.t(lang, headPose.capability.labelEn, headPose.capability.labelBn), accent = accent)
                            StatusChip(
                                label = if (handCursor.isDetected) {
                                    if (handCursor.isPinching) s.pinchDetected else "${handCursor.gestureLabel.ifEmpty { s.handActive }} ${(handCursor.confidence * 100).toInt()}%"
                                } else {
                                    if (handCursor.usingMediaPipe) "MediaPipe Ready" else s.handReady
                                },
                                accent = if (handCursor.isDetected) EmeraldLive else AirCyan,
                            )
                            StatusChip(label = "${activePlace.title(lang)}", accent = Color(activePlace.accentHex))
                        }
                        Text(
                            text = UiCopy.t(lang, "Your Spatial XR Horizon", "আপনার স্প্যাশিয়াল XR ওয়ার্কস্পেস"),
                            fontFamily = SpatialDisplayFamily,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = IceWhite,
                        )
                        Text(s.heroSubtitle, style = MaterialTheme.typography.bodyMedium, color = MistGrey, maxLines = 2)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onNavigate(VrDestination.FLOATING_ROOM) },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_floating_room_btn"),
                            ) {
                                Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.enterMultitask, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onNavigate(VrDestination.CINEMA) },
                                border = BorderStroke(1.dp, IceWhite.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_cinema_btn"),
                            ) {
                                Icon(Icons.Filled.Movie, contentDescription = null, tint = IceWhite, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.enterCinema, color = IceWhite, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onNavigate(VrDestination.IMMERSIVE_PLACE) },
                                border = BorderStroke(1.dp, EmeraldLive.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Filled.Fullscreen, contentDescription = "Immersive Place", tint = EmeraldLive, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            // Quick Controls Strip
            item {
                val recTime = "%02d:%02d".format(recordingSeconds / 60, recordingSeconds % 60)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HomeQuickChip(UiCopy.t(lang, "Voice", "ভয়েস"), Icons.Filled.Mic, false, SunriseGold, "quick_voice_cmd", onVoiceCommand)
                    HomeQuickChip(if (isRecording) "REC $recTime" else s.recStart, Icons.Filled.FiberManualRecord, isRecording, CoralAlert, "quick_rec_toggle", onToggleRecording)
                    HomeQuickChip(if (settings.sbsVrMode) s.vrModeOn else s.vrModeOff, Icons.Filled.Visibility, settings.sbsVrMode, accent, "quick_sbs_toggle", onToggleSbs)
                    HomeQuickChip(if (settings.spatialAudioEnabled) s.spatialAudioChipOn else s.spatialAudioChipOff, Icons.Filled.SurroundSound, settings.spatialAudioEnabled, AuroraViolet, "quick_spatial_audio_toggle", onToggleSpatialAudio)
                    HomeQuickChip(if (settings.passthroughEnabled) s.cameraOn else s.cameraOff, if (settings.passthroughEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff, settings.passthroughEnabled, EmeraldLive, "quick_cam_toggle", onTogglePassthrough)
                    HomeQuickChip(s.recenter, Icons.Filled.CenterFocusStrong, false, AuroraViolet, "quick_recenter", onRecenter)
                }
            }

            // Recently Used Strip
            if (recentDests.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(UiCopy.t(lang, "Recently Used", "সাম্প্রতিক ব্যবহৃত"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            recentDests.forEach { dest ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = GlassSurfaceHigh.copy(alpha = 0.80f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                                    modifier = Modifier.height(42.dp).clip(RoundedCornerShape(14.dp)).clickable { onNavigate(dest) },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                        Text(UiCopy.destinationLabel(dest, lang), style = MaterialTheme.typography.labelLarge, color = IceWhite)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Spatial Telemetry Strip
            item {
                VrGlassCard(borderColor = GlassBorder.copy(alpha = 0.72f), backgroundAlpha = 0.65f) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        HomeStat(s.targetFpsLabel, "$measuredFps / ${settings.targetFps}", EmeraldLive)
                        HomeStat(s.trackingModeLabel, if (headPose.usingGyro) "GYRO" else "3DoF", accent)
                        HomeStat("YAW / PITCH", "${headPose.yawDeg.roundToInt()}° / ${headPose.pitchDeg.roundToInt()}°", SkyGlow)
                        HomeStat("DRIFT", headPose.driftStatus, SunriseGold)
                    }
                }
            }

            // All Platform Destinations Grid
            item {
                Text(s.appsSectionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
            }
            coreTiles.chunked(2).forEach { pair ->
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { app ->
                            VrGlassCard(
                                onClick = { onNavigate(app.dest) },
                                borderColor = app.accent.copy(alpha = 0.42f),
                                backgroundAlpha = settings.menuTransparency.coerceIn(0.55f, 0.88f),
                                modifier = Modifier.weight(1f).testTag(app.tag),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier.size(44.dp).clip(CircleShape).background(app.accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(app.icon, contentDescription = app.title, tint = app.accent, modifier = Modifier.size(22.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(app.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(app.subtitle, style = MaterialTheme.typography.bodySmall, color = MistGrey, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeQuickChip(label: String, icon: ImageVector, active: Boolean, accent: Color, tag: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.24f) else GlassSurfaceHigh.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, if (active) accent else GlassBorder.copy(alpha = 0.8f)),
        modifier = Modifier.height(44.dp).testTag(tag).clip(CircleShape).clickable(onClick = onClick),
    ) {
        Row(modifier = Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = label, tint = if (active) accent else IceWhite, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) accent else IceWhite, maxLines = 1)
        }
    }
}

@Composable
private fun HomeStat(label: String, value: String, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MistGrey, maxLines = 1)
        Text(value, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
    }
}
