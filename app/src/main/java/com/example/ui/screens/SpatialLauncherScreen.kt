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
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Translate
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.HandCursorState
import com.example.core.HeadPose
import com.example.core.LocalBrandName
import com.example.core.LocalStrings
import com.example.core.VrAssets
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

private data class LauncherItem(
    val dest: VrDestination,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String,
)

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
    val isBn = settings.language == com.example.core.AppLanguage.BN

    val items = listOf(
        LauncherItem(
            VrDestination.VR_ARCADE,
            if (isBn) "VR আর্কেড (৫০)" else "VR Arcade (50)",
            if (isBn) "কোপা + ৪৯টি বিল্ট-ইন গেম" else "Kopa + 49 built-in games",
            Icons.Filled.SportsEsports,
            SunriseGold,
            "tile_arcade",
        ),
        LauncherItem(VrDestination.FLOATING_ROOM, s.appMultitask, s.appMultitaskSub, Icons.Filled.Layers, AirCyan, "tile_room"),
        LauncherItem(VrDestination.CINEMA, s.appCinema, s.appCinemaSub, Icons.Filled.Movie, AuroraViolet, "tile_cinema"),
        LauncherItem(VrDestination.KOPA_GAME, s.appKopa, s.appKopaSub, Icons.Filled.SportsEsports, CoralAlert, "tile_kopa"),
        LauncherItem(
            VrDestination.AIR_DRAW,
            if (isBn) "এয়ার ড্র 3D" else "Air Draw 3D",
            if (isBn) "নিওন স্প্যাশিয়াল পেইন্ট" else "Neon spatial painting",
            Icons.Filled.Brush,
            Color(0xFFFF59C7),
            "tile_airdraw",
        ),
        LauncherItem(
            VrDestination.MISSIONS,
            if (isBn) "মিশন ও XP" else "Missions & XP",
            if (isBn) "লেভেল ${(settings.xpPoints / 250) + 1} • ${settings.xpPoints} XP" else "Lv ${(settings.xpPoints / 250) + 1} • ${settings.xpPoints} XP",
            Icons.Filled.EmojiEvents,
            SunriseGold,
            "tile_missions",
        ),
        LauncherItem(VrDestination.ONUBAD, s.appOnubad, s.appOnubadSub, Icons.Filled.Translate, EmeraldLive, "tile_onubad"),
        LauncherItem(VrDestination.BROWSER, s.appBrowser, s.appBrowserSub, Icons.Filled.Public, SkyGlow, "tile_browser"),
        LauncherItem(VrDestination.YOUTUBE, s.appYoutube, s.appYoutubeSub, Icons.Filled.SmartDisplay, CoralAlert, "tile_youtube"),
        LauncherItem(VrDestination.NOTES, s.appNotes, s.appNotesSub, Icons.Filled.Description, AirCyan, "tile_notes"),
        LauncherItem(VrDestination.CALCULATOR, s.appCalculator, s.appCalculatorSub, Icons.Filled.Calculate, AuroraViolet, "tile_calc"),
        LauncherItem(VrDestination.PHOTOS, s.appPhotos, s.appPhotosSub, Icons.Filled.PhotoLibrary, SunriseGold, "tile_photos"),
        LauncherItem(VrDestination.TELEPROMPTER, s.appTeleprompter, s.appTeleprompterSub, Icons.Filled.PlayArrow, EmeraldLive, "tile_prompter"),
        LauncherItem(VrDestination.HAND_GUIDE, s.appHandGuide, s.appHandGuideSub, Icons.Filled.PanTool, AirCyan, "tile_hand"),
        LauncherItem(VrDestination.SETTINGS, s.appSettings, s.appSettingsSub, Icons.Filled.Settings, MistGrey, "tile_settings"),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top Brand & Instant Status Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(listOf(AirCyan, AuroraViolet)),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ViewInAr,
                                contentDescription = brand,
                                tint = VoidBlack,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column {
                            Text(
                                text = brand,
                                fontFamily = SpatialDisplayFamily,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = IceWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = s.appTagline,
                                style = MaterialTheme.typography.labelSmall,
                                color = AirCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FpsPill(fps = measuredFps)
                        LanguageTogglePill(onClick = onToggleLanguage)
                    }
                }
            }

            // Immersive Parallax Hero VR Portal
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.45f)),
                    color = VoidBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val previewPainter = if (LocalInspectionMode.current) {
                            painterResource(VrAssets.HeroHorizon)
                        } else {
                            null
                        }
                        AsyncImage(
                            model = VrAssets.HeroHorizon,
                            contentDescription = brand,
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 1.12f
                                    scaleY = 1.12f
                                    translationX = (-headPose.yawDeg * 1.1f).coerceIn(-36f, 36f)
                                    translationY = (headPose.pitchDeg * 0.8f).coerceIn(-22f, 22f)
                                },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            VoidBlack.copy(alpha = 0.16f),
                                            VoidBlack.copy(alpha = 0.50f),
                                            VoidBlack.copy(alpha = 0.90f),
                                        ),
                                    ),
                                ),
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusChip(label = s.noShizukuBadge, accent = EmeraldLive)
                            StatusChip(
                                label = if (handCursor.isDetected) {
                                    if (handCursor.isPinching) s.pinchDetected else s.handActive
                                } else {
                                    s.handReady
                                },
                                accent = if (handCursor.isDetected) EmeraldLive else AirCyan,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = s.heroSubtitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = IceWhite,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { onNavigate(VrDestination.FLOATING_ROOM) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AirCyan,
                                        contentColor = VoidBlack,
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("open_floating_room_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Layers,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = s.enterMultitask,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onNavigate(VrDestination.CINEMA) },
                                    border = BorderStroke(1.dp, IceWhite.copy(alpha = 0.55f)),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = VoidBlack.copy(alpha = 0.45f),
                                        contentColor = IceWhite,
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("open_cinema_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Movie,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = s.enterCinema,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live Quick Controls Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = s.quickControlsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = IceWhite,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val recTime = "%02d:%02d".format(recordingSeconds / 60, recordingSeconds % 60)
                        QuickControlChip(
                            label = if (isBn) "ভয়েস" else "Voice",
                            icon = Icons.Filled.Mic,
                            active = false,
                            accent = SunriseGold,
                            tag = "quick_voice_cmd",
                            onClick = onVoiceCommand,
                        )
                        QuickControlChip(
                            label = if (isRecording) "${s.recLabel} $recTime" else s.recStart,
                            icon = Icons.Filled.FiberManualRecord,
                            active = isRecording,
                            accent = CoralAlert,
                            tag = "quick_rec_toggle",
                            onClick = onToggleRecording,
                        )
                        QuickControlChip(
                            label = if (settings.sbsVrMode) s.vrModeOn else s.vrModeOff,
                            icon = Icons.Filled.Visibility,
                            active = settings.sbsVrMode,
                            accent = AirCyan,
                            tag = "quick_sbs_toggle",
                            onClick = onToggleSbs,
                        )
                        QuickControlChip(
                            label = if (settings.spatialAudioEnabled) s.spatialAudioChipOn else s.spatialAudioChipOff,
                            icon = Icons.Filled.SurroundSound,
                            active = settings.spatialAudioEnabled,
                            accent = AuroraViolet,
                            tag = "quick_spatial_audio_toggle",
                            onClick = onToggleSpatialAudio,
                        )
                        QuickControlChip(
                            label = if (settings.passthroughEnabled) s.cameraOn else s.cameraOff,
                            icon = if (settings.passthroughEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                            active = settings.passthroughEnabled,
                            accent = EmeraldLive,
                            tag = "quick_cam_toggle",
                            onClick = onTogglePassthrough,
                        )
                        QuickControlChip(
                            label = s.recenter,
                            icon = Icons.Filled.CenterFocusStrong,
                            active = false,
                            accent = AuroraViolet,
                            tag = "quick_recenter",
                            onClick = onRecenter,
                        )
                        QuickControlChip(
                            label = s.appHandGuide,
                            icon = Icons.Filled.PanTool,
                            active = settings.handTrackingEnabled,
                            accent = SunriseGold,
                            tag = "quick_hand_guide",
                            onClick = { onNavigate(VrDestination.HAND_GUIDE) },
                        )
                    }
                }
            }

            // Spatial Telemetry Strip
            item {
                VrGlassCard(borderColor = GlassBorder.copy(alpha = 0.8f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TelemetryStat(
                            label = s.targetFpsLabel,
                            value = "$measuredFps ${s.fpsSuffix}",
                            accent = EmeraldLive,
                        )
                        TelemetryStat(
                            label = s.trackingModeLabel,
                            value = if (headPose.usingGyro) s.gyroMode else s.noGyroMode,
                            accent = AirCyan,
                        )
                        TelemetryStat(
                            label = "YAW / PITCH",
                            value = "${headPose.yawDeg.roundToInt()}° / ${headPose.pitchDeg.roundToInt()}°",
                            accent = SkyGlow,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = s.handControlHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistGrey,
                    )
                }
            }

            // Apps Grid Header
            item {
                Text(
                    text = s.appsSectionTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = IceWhite,
                )
            }

            // 2-Column Spatial App Tiles (chunked cleanly inside LazyColumn)
            items.chunked(2).forEach { pair ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { app ->
                            SpatialAppTile(
                                item = app,
                                onClick = { onNavigate(app.dest) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickControlChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) accent.copy(alpha = 0.22f) else GlassSurfaceHigh.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, if (active) accent else GlassBorder.copy(alpha = 0.8f)),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else IceWhite,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) accent else IceWhite,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TelemetryStat(label: String, value: String, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MistGrey,
            maxLines = 1,
        )
        Text(
            text = value,
            fontFamily = SpatialMonoFamily,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun SpatialAppTile(
    item: LauncherItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VrGlassCard(
        onClick = onClick,
        borderColor = item.accent.copy(alpha = 0.42f),
        backgroundAlpha = 0.72f,
        modifier = modifier.testTag(item.tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(item.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = item.accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = IceWhite,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistGrey,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
