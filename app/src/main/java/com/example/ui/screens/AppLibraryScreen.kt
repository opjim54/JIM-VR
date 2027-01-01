package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalLanguage
import com.example.core.UiCopy
import com.example.core.VrDestination
import com.example.core.VrSettings
import com.example.ui.components.VrGlassCard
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

private enum class AppLibCategory(val en: String, val bn: String) {
    ALL("All", "সব"),
    FAVORITES("Favorites", "পছন্দ"),
    MEDIA("Media", "মিডিয়া"),
    TOOLS("Tools", "টুলস"),
    WEBXR("Web Apps", "ওয়েব অ্যাপ"),
    PHONE("Phone Apps", "ফোন অ্যাপ"),
}

private data class LibraryAppEntry(
    val dest: VrDestination,
    val titleEn: String,
    val titleBn: String,
    val category: AppLibCategory,
    val icon: ImageVector,
    val accent: Color,
)

private data class WebShortcut(val name: String, val url: String, val accent: Color)

@Composable
fun AppLibraryScreen(
    settings: VrSettings,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onNavigate: (VrDestination) -> Unit,
    onToggleFavoriteApp: (VrDestination) -> Unit,
    onOpenWebUrl: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lang = LocalLanguage.current
    var category by remember { mutableStateOf(AppLibCategory.ALL) }
    var search by remember { mutableStateOf("") }

    val favorites = remember(settings.favoriteAppsCsv) {
        settings.favoriteAppsCsv.split(',').filter { it.isNotBlank() }.toSet()
    }

    val builtIn = remember {
        listOf(
            LibraryAppEntry(VrDestination.CINEMA, "VR Cinema", "VR সিনেমা", AppLibCategory.MEDIA, Icons.Filled.Movie, AuroraViolet),
            LibraryAppEntry(VrDestination.MEDIA_PLAYER, "Media Player", "মিডিয়া প্লেয়ার", AppLibCategory.MEDIA, Icons.Filled.MusicNote, EmeraldLive),
            LibraryAppEntry(VrDestination.PHOTOS, "Gallery", "গ্যালারি", AppLibCategory.MEDIA, Icons.Filled.PhotoLibrary, SunriseGold),
            LibraryAppEntry(VrDestination.YOUTUBE, "YouTube VR", "ইউটিউব VR", AppLibCategory.MEDIA, Icons.Filled.SmartDisplay, CoralAlert),
            LibraryAppEntry(VrDestination.CAMERA_APP, "VR Camera", "VR ক্যামেরা", AppLibCategory.MEDIA, Icons.Filled.CameraAlt, AirCyan),
            LibraryAppEntry(VrDestination.PLACES, "Places (20)", "প্লেসেস (২০)", AppLibCategory.MEDIA, Icons.Filled.Landscape, EmeraldLive),
            LibraryAppEntry(VrDestination.VR_ARCADE, "VR Arcade", "VR আর্কেড", AppLibCategory.MEDIA, Icons.Filled.SportsEsports, SunriseGold),
            LibraryAppEntry(VrDestination.AIR_DRAW, "Air Draw 3D", "এয়ার ড্র 3D", AppLibCategory.TOOLS, Icons.Filled.Brush, Color(0xFFFF59C7)),
            LibraryAppEntry(VrDestination.FLOATING_ROOM, "Floating Room", "ফ্লোটিং রুম", AppLibCategory.TOOLS, Icons.Filled.Layers, AirCyan),
            LibraryAppEntry(VrDestination.BROWSER, "WebXR Browser", "WebXR ব্রাউজার", AppLibCategory.TOOLS, Icons.Filled.Public, SkyGlow),
            LibraryAppEntry(VrDestination.FILE_MANAGER, "File Manager", "ফাইল ম্যানেজার", AppLibCategory.TOOLS, Icons.Filled.Folder, SunriseGold),
            LibraryAppEntry(VrDestination.NOTES, "Notes", "নোটস", AppLibCategory.TOOLS, Icons.Filled.Description, AirCyan),
            LibraryAppEntry(VrDestination.CALCULATOR, "Calculator", "ক্যালকুলেটর", AppLibCategory.TOOLS, Icons.Filled.Calculate, AuroraViolet),
            LibraryAppEntry(VrDestination.CLOCK, "Clock & Timer", "ঘড়ি ও টাইমার", AppLibCategory.TOOLS, Icons.Filled.AccessTime, EmeraldLive),
            LibraryAppEntry(VrDestination.TELEPROMPTER, "Teleprompter", "টেলিপ্রম্পটার", AppLibCategory.TOOLS, Icons.Filled.PlayArrow, EmeraldLive),
            LibraryAppEntry(VrDestination.ONUBAD, "Onubad OCR", "অনুবাদ OCR", AppLibCategory.TOOLS, Icons.Filled.Translate, EmeraldLive),
            LibraryAppEntry(VrDestination.DOWNLOADS, "Downloads", "ডাউনলোডস", AppLibCategory.TOOLS, Icons.Filled.Download, SkyGlow),
            LibraryAppEntry(VrDestination.HAND_GUIDE, "Hand Tracking", "হ্যান্ড ট্র্যাকিং", AppLibCategory.TOOLS, Icons.Filled.PanTool, AirCyan),
            LibraryAppEntry(VrDestination.CALIBRATION_CENTER, "Calibration", "ক্যালিব্রেশন", AppLibCategory.TOOLS, Icons.Filled.Tune, AirCyan),
            LibraryAppEntry(VrDestination.COMPANION_CONTROLLER, "Phone Remote", "ফোন রিমোট", AppLibCategory.TOOLS, Icons.Filled.PhoneAndroid, SunriseGold),
            LibraryAppEntry(VrDestination.DEVICE_INFO, "Device Info", "ডিভাইস তথ্য", AppLibCategory.TOOLS, Icons.Filled.Memory, SkyGlow),
            LibraryAppEntry(VrDestination.SETTINGS, "Settings", "সেটিংস", AppLibCategory.TOOLS, Icons.Filled.Settings, MistGrey),
        )
    }

    val webShortcuts = remember {
        listOf(
            WebShortcut("Three.js WebXR", "https://threejs.org/examples/?q=webxr", AirCyan),
            WebShortcut("A-Frame VR", "https://aframe.io/examples/", EmeraldLive),
            WebShortcut("YouTube", "https://m.youtube.com", CoralAlert),
            WebShortcut("Wikipedia", "https://www.wikipedia.org", SkyGlow),
            WebShortcut("Facebook", "https://m.facebook.com", Color(0xFF42A5F5)),
            WebShortcut("Instagram", "https://www.instagram.com", Color(0xFFFF59C7)),
            WebShortcut("WhatsApp Web", "https://web.whatsapp.com", EmeraldLive),
            WebShortcut("Telegram Web", "https://web.telegram.org", AirCyan),
        )
    }

    val installedApps = remember {
        runCatching {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .map { ri -> ri.loadLabel(pm).toString() to ri.activityInfo.packageName }
                .filter { it.second != context.packageName }
                .distinctBy { it.second }
                .sortedBy { it.first.lowercase() }
                .take(36)
        }.getOrDefault(emptyList())
    }

    val filteredBuiltIn = remember(category, search, favorites) {
        val q = search.trim().lowercase()
        builtIn.filter { app ->
            val catOk = when (category) {
                AppLibCategory.ALL -> true
                AppLibCategory.FAVORITES -> app.dest.name in favorites
                AppLibCategory.MEDIA, AppLibCategory.TOOLS -> app.category == category
                else -> false
            }
            catOk && (q.isEmpty() || app.titleEn.lowercase().contains(q) || app.titleBn.contains(q))
        }
    }

    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 820.dp)) {
            VrTopBar(
                title = UiCopy.t(lang, "App Library", "অ্যাপ লাইব্রেরি"),
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 98.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = AirCyan) },
                        placeholder = { Text(UiCopy.t(lang, "Search apps & shortcuts…", "অ্যাপ বা শর্টকাট খুঁজুন…"), color = MistGrey) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AirCyan, unfocusedBorderColor = GlassBorder,
                            focusedTextColor = IceWhite, unfocusedTextColor = IceWhite,
                            focusedContainerColor = GlassSurface.copy(alpha = 0.8f),
                            unfocusedContainerColor = GlassSurface.copy(alpha = 0.5f),
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLibCategory.entries.forEach { c ->
                            val sel = category == c
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) AirCyan.copy(alpha = 0.24f) else GlassSurfaceHigh,
                                border = BorderStroke(1.dp, if (sel) AirCyan else GlassBorder),
                                modifier = Modifier.height(42.dp).clip(RoundedCornerShape(12.dp)).clickable { category = c },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                    Text(UiCopy.t(lang, c.en, c.bn), style = MaterialTheme.typography.labelLarge, color = if (sel) AirCyan else IceWhite)
                                }
                            }
                        }
                    }
                }

                if (filteredBuiltIn.isNotEmpty()) {
                    filteredBuiltIn.chunked(2).forEach { pair ->
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { app ->
                                    val isFav = app.dest.name in favorites
                                    VrGlassCard(
                                        onClick = { onNavigate(app.dest) },
                                        borderColor = app.accent.copy(alpha = 0.42f),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(Modifier.size(38.dp).clip(CircleShape).background(app.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                                Icon(app.icon, contentDescription = null, tint = app.accent, modifier = Modifier.size(20.dp))
                                            }
                                            Text(UiCopy.t(lang, app.titleEn, app.titleBn), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { onToggleFavoriteApp(app.dest) }, modifier = Modifier.size(32.dp)) {
                                                Icon(if (isFav) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = "Pin", tint = if (isFav) SunriseGold else MistGrey, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (category == AppLibCategory.ALL || category == AppLibCategory.WEBXR) {
                    item {
                        Text(UiCopy.t(lang, "Web & WebXR Shortcuts", "ওয়েব ও WebXR শর্টকাট"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                    }
                    webShortcuts.filter { search.isBlank() || it.name.lowercase().contains(search.lowercase()) }.chunked(2).forEach { pair ->
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { w ->
                                    VrGlassCard(onClick = { onOpenWebUrl(w.url) }, borderColor = w.accent.copy(alpha = 0.45f), modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Filled.Public, contentDescription = null, tint = w.accent, modifier = Modifier.size(20.dp))
                                            Text(w.name, style = MaterialTheme.typography.labelLarge, color = IceWhite, maxLines = 1, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (category == AppLibCategory.PHONE || category == AppLibCategory.ALL) {
                    item {
                        VrGlassCard(borderColor = SunriseGold.copy(alpha = 0.45f)) {
                            Text(UiCopy.t(lang, "Installed Android Apps", "ফোনের ইনস্টল করা অ্যাপ"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                            Text(
                                UiCopy.t(lang, "Note: Android sandboxing opens external apps natively outside VR rather than embedding unrestricted third-party surfaces.", "নোট: Android সিকিউরিটির কারণে বাইরের অ্যাপগুলো সরাসরি ফোনের মোডে চালু হবে।"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MistGrey,
                            )
                        }
                    }
                    installedApps.filter { search.isBlank() || it.first.lowercase().contains(search.lowercase()) }.chunked(2).forEach { pair ->
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { (label, pkg) ->
                                    VrGlassCard(
                                        onClick = {
                                            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                                            if (launch != null) runCatching { context.startActivity(launch) }
                                        },
                                        borderColor = GlassBorder,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Filled.OpenInNew, contentDescription = null, tint = AirCyan, modifier = Modifier.size(16.dp))
                                            Text(label, style = MaterialTheme.typography.labelMedium, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    }
}
