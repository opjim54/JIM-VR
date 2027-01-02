package com.jimvr.xr.ui.apps

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.jimvr.core.device.DeviceCapabilitiesSnapshot
import com.jimvr.core.phone.AppLaunchStrategy
import com.jimvr.core.phone.InstalledAppEntry
import com.jimvr.core.phone.PhoneLinkProtocol
import com.jimvr.core.spatial.SpatialAppKind
import com.jimvr.xr.R
import com.jimvr.xr.apps.PhoneLinkState
import com.jimvr.xr.apps.ShizukuStatus
import com.jimvr.xr.data.AppLang
import com.jimvr.xr.data.JimVrSettings
import com.jimvr.xr.data.OcrEntry
import com.jimvr.xr.data.SpatialNote
import com.jimvr.xr.ui.places.FilterChipPill
import com.jimvr.xr.ui.theme.JimVrColors
import com.jimvr.xr.ui.theme.ScreenHeaderWithHelp
import com.jimvr.xr.ui.theme.SpatialGlassCard
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class AppsTab { NATIVE, INSTALLED, SHIZUKU }

private enum class NativeTool(val icon: ImageVector, val labelEn: String, val labelBn: String, val kind: SpatialAppKind) {
    BROWSER(Icons.Rounded.Language, "Browser", "ব্রাউজার", SpatialAppKind.BROWSER),
    NOTES(Icons.Rounded.Description, "Notes", "নোটস", SpatialAppKind.NOTES),
    CALCULATOR(Icons.Rounded.Calculate, "Calculator", "ক্যালকুলেটর", SpatialAppKind.CALCULATOR),
    CLOCK(Icons.Rounded.Timer, "Clock", "ঘড়ি", SpatialAppKind.CLOCK),
    CALENDAR(Icons.Rounded.CalendarMonth, "Calendar", "ক্যালেন্ডার", SpatialAppKind.CALENDAR),
    OCR(Icons.Rounded.Translate, "Onubad OCR", "অনুবাদ OCR", SpatialAppKind.CAMERA_OCR),
    GALLERY(Icons.Rounded.PhotoLibrary, "Gallery", "গ্যালারি", SpatialAppKind.GALLERY),
    FILES(Icons.Rounded.FolderOpen, "Files", "ফাইল", SpatialAppKind.FILE_MANAGER),
    MUSIC(Icons.Rounded.MusicNote, "Music", "মিউজিক", SpatialAppKind.MUSIC_PLAYER),
    KEYBOARD(Icons.Rounded.Keyboard, "Keyboard", "কীবোর্ড", SpatialAppKind.NOTES),
    MONITOR(Icons.Rounded.Memory, "System", "সিস্টেম", SpatialAppKind.SYSTEM_MONITOR)
}

/**
 * Complete JIM-VR Spatial Apps & Phone Application Ecosystem Screen:
 * - Tab 1: Built-in Interactive Native Spatial Apps (Browser, Notes, Calculator, Clock, Calendar,
 *          Onubad OCR, Gallery, Files, Music, Floating Keyboard, System Monitor) — ZERO Shizuku needed.
 * - Tab 2: Installed Android Phone Apps via <queries> with honest Compatibility Badges,
 *          one-tap Spatial Web fallback, DRM/FLAG_SECURE warning, and External Launch.
 * - Tab 3: Optional Advanced Shizuku Setup Wizard (strictly opt-in; Zero-Shizuku remains default).
 */
@Composable
fun PhoneEcosystemScreen(
    settings: JimVrSettings,
    capabilities: DeviceCapabilitiesSnapshot,
    installedApps: List<InstalledAppEntry>,
    shizukuStatus: ShizukuStatus,
    notes: List<SpatialNote>,
    ocrHistory: List<OcrEntry>,
    selectedPhotoUris: List<Uri>,
    batteryPct: Int,
    tempC: Float,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onTranslateText: (String) -> String,
    onPickOcrImage: () -> Unit,
    onPickGalleryPhotos: () -> Unit,
    onOpenSpatialWindow: (SpatialAppKind, String, String?) -> Unit,
    onLaunchExternalApp: (String) -> Unit,
    onRefreshInstalledApps: () -> Unit,
    onToggleShizukuOptIn: (Boolean) -> Unit,
    onRefreshShizuku: () -> Unit,
    onAuthorizeShizuku: () -> Unit,
    onOpenPhoneLink: () -> Unit,
    onPlayAmbientTrack: (String) -> Unit,
    onStopAmbientTrack: () -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    var tab by remember { mutableStateOf(AppsTab.NATIVE) }
    var activeTool by remember { mutableStateOf(NativeTool.BROWSER) }
    var browserUrl by remember { mutableStateOf("https://m.youtube.com") }
    var appSearch by remember { mutableStateOf("") }
    var drmDialogApp by remember { mutableStateOf<InstalledAppEntry?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.apps_title),
                subtitle = stringResource(R.string.apps_subtitle),
                onOpenManualContext = onOpenManualContext
            )
        }

        // Top 3-tab selector
        item(key = "tabs") {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChipPill(stringResource(R.string.apps_tab_native), tab == AppsTab.NATIVE) { tab = AppsTab.NATIVE }
                FilterChipPill("${stringResource(R.string.apps_tab_installed)} (${installedApps.size})", tab == AppsTab.INSTALLED) { tab = AppsTab.INSTALLED }
                FilterChipPill(stringResource(R.string.apps_tab_shizuku), tab == AppsTab.SHIZUKU) { tab = AppsTab.SHIZUKU }
                FilterChipPill(stringResource(R.string.nav_phone_link), false) { onOpenPhoneLink() }
            }
        }

        when (tab) {
            AppsTab.NATIVE -> {
                // Native spatial app strip
                item(key = "native_strip") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NativeTool.entries, key = { it.name }) { tool ->
                            val sel = activeTool == tool
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (sel) JimVrColors.OpticCyan else Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, if (sel) JimVrColors.OpticCyan else Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                    .clickable { activeTool = tool }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(tool.icon, contentDescription = null, tint = if (sel) Color(0xFF04131E) else JimVrColors.OpticCyan, modifier = Modifier.size(17.dp))
                                Text(if (isBn) tool.labelBn else tool.labelEn, color = if (sel) Color(0xFF04131E) else JimVrColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Active Native Spatial Tool Pane
                item(key = "active_tool_${activeTool.name}") {
                    when (activeTool) {
                        NativeTool.BROWSER -> SpatialBrowserPane(
                            initialUrl = browserUrl,
                            isBn = isBn,
                            onUrlChanged = { browserUrl = it },
                            onPinAsWindow = { url -> onOpenSpatialWindow(SpatialAppKind.BROWSER, if (isBn) "ব্রাউজার" else "Spatial Browser", url) }
                        )
                        NativeTool.NOTES -> SpatialNotesPane(
                            notes = notes,
                            isBn = isBn,
                            onAddNote = onAddNote,
                            onDeleteNote = onDeleteNote
                        )
                        NativeTool.CALCULATOR -> SpatialCalculatorPane(isBn = isBn)
                        NativeTool.CLOCK -> SpatialClockPane(isBn = isBn)
                        NativeTool.CALENDAR -> SpatialCalendarPane(isBn = isBn)
                        NativeTool.OCR -> SpatialOcrPane(
                            isBn = isBn,
                            history = ocrHistory,
                            onTranslateText = onTranslateText,
                            onPickImage = onPickOcrImage
                        )
                        NativeTool.GALLERY -> SpatialGalleryPane(
                            isBn = isBn,
                            photos = selectedPhotoUris,
                            onPickPhotos = onPickGalleryPhotos
                        )
                        NativeTool.FILES -> SpatialFilesPane(isBn = isBn)
                        NativeTool.MUSIC -> SpatialMusicPane(
                            isBn = isBn,
                            onPlayTrack = onPlayAmbientTrack,
                            onStopTrack = onStopAmbientTrack
                        )
                        NativeTool.KEYBOARD -> SpatialKeyboardPane(isBn = isBn)
                        NativeTool.MONITOR -> SpatialSystemMonitorPane(
                            isBn = isBn,
                            capabilities = capabilities,
                            batteryPct = batteryPct,
                            tempC = tempC
                        )
                    }
                }
            }

            AppsTab.INSTALLED -> {
                item(key = "installed_search") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = appSearch,
                            onValueChange = { appSearch = it },
                            placeholder = { Text(if (isBn) "ইনস্টল করা অ্যাপ খুঁজুন…" else "Search installed apps…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = JimVrColors.OpticCyan) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onRefreshInstalledApps,
                            modifier = Modifier.size(46.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = JimVrColors.OpticCyan)
                        }
                    }
                }

                val filteredApps = installedApps.filter {
                    appSearch.isBlank() || it.label.contains(appSearch, ignoreCase = true) || it.packageName.contains(appSearch, ignoreCase = true)
                }

                if (filteredApps.isEmpty()) {
                    item(key = "no_apps") {
                        SpatialGlassCard {
                            Text(
                                text = if (isBn) "কোনো অ্যাপ পাওয়া যায়নি। রিফ্রেশ বাটনে ট্যাপ করুন।" else "No matching apps found. Tap Refresh to scan installed launcher apps.",
                                color = JimVrColors.TextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val (badgeRes, badgeColor) = when (app.strategy) {
                            AppLaunchStrategy.NATIVE_SPATIAL -> R.string.apps_badge_native to JimVrColors.SignalEmerald
                            AppLaunchStrategy.SPATIAL_WEB_APP -> R.string.apps_badge_web to JimVrColors.OpticCyan
                            AppLaunchStrategy.SHIZUKU_EMBEDDED_WINDOW -> R.string.apps_badge_shizuku to JimVrColors.PrismIndigo
                            AppLaunchStrategy.DRM_RESTRICTED_EXTERNAL -> R.string.apps_badge_drm to JimVrColors.CinemaAmber
                            AppLaunchStrategy.PHONE_LINK_MIRROR -> R.string.nav_phone_link to JimVrColors.OpticCyan
                            AppLaunchStrategy.EXTERNAL_WITH_RETURN -> R.string.apps_badge_external to JimVrColors.TextMuted
                        }
                        SpatialGlassCard(
                            onClick = {
                                when {
                                    app.drmWarning -> drmDialogApp = app
                                    app.webFallbackUrl != null -> {
                                        browserUrl = app.webFallbackUrl!!
                                        activeTool = NativeTool.BROWSER
                                        tab = AppsTab.NATIVE
                                        onOpenSpatialWindow(SpatialAppKind.YOUTUBE_WEB, app.label, app.webFallbackUrl)
                                    }
                                    else -> onLaunchExternalApp(app.packageName)
                                }
                            }
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(badgeColor.copy(alpha = 0.16f))
                                        .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(stringResource(badgeRes), color = badgeColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (app.webFallbackUrl != null) {
                                    Button(
                                        onClick = {
                                            browserUrl = app.webFallbackUrl!!
                                            activeTool = NativeTool.BROWSER
                                            tab = AppsTab.NATIVE
                                            onOpenSpatialWindow(SpatialAppKind.BROWSER, app.label, app.webFallbackUrl)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = JimVrColors.OpticCyan, contentColor = Color(0xFF04131E))
                                    ) {
                                        Text(if (isBn) "স্প্যাশাল ওয়েব উইন্ডো" else "Spatial Web Window", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { if (app.drmWarning) drmDialogApp = app else onLaunchExternalApp(app.packageName) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "অ্যাপ খুলুন" else "Open App", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }

            AppsTab.SHIZUKU -> {
                item(key = "shizuku_wizard") {
                    SpatialGlassCard(
                        elevated = true,
                        accentBorder = if (shizukuStatus.permissionGranted) JimVrColors.SignalEmerald else JimVrColors.PrismIndigo
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (shizukuStatus.permissionGranted) Icons.Rounded.CheckCircle else Icons.Rounded.Security,
                                contentDescription = null,
                                tint = if (shizukuStatus.permissionGranted) JimVrColors.SignalEmerald else JimVrColors.PrismIndigo
                            )
                            Text(stringResource(R.string.shizuku_wizard_title), style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.shizuku_wizard_desc), style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (settings.shizukuOptInEnabled) stringResource(R.string.shizuku_status_ready) else stringResource(R.string.shizuku_status_off),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (settings.shizukuOptInEnabled) JimVrColors.SignalEmerald else JimVrColors.OpticCyan
                            )
                            Switch(checked = settings.shizukuOptInEnabled, onCheckedChange = onToggleShizukuOptIn)
                        }
                        Spacer(Modifier.height(10.dp))
                        StatusPillLine(if (isBn) "অবস্থা" else "Live Status", shizukuStatus.statusDetail)
                        StatusPillLine(if (isBn) "Shizuku ইনস্টল" else "Shizuku Installed", if (shizukuStatus.installed) "Yes" else "No")
                        StatusPillLine(if (isBn) "বাইন্ডার সক্রিয়" else "Binder Running", if (shizukuStatus.binderAlive) "Active" else "Stopped")
                        StatusPillLine(if (isBn) "অনুমতি" else "Authorized", if (shizukuStatus.permissionGranted) "Granted" else "Not Granted")

                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onRefreshShizuku, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "চেক করুন" else "Check")
                            }
                            Button(
                                onClick = onAuthorizeShizuku,
                                enabled = shizukuStatus.binderAlive,
                                modifier = Modifier.weight(1.2f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (isBn) "অনুমতি দিন" else "Authorize Shizuku")
                            }
                        }
                    }
                }

                item(key = "shizuku_steps") {
                    SpatialGlassCard {
                        Text(if (isBn) "ধাপে ধাপে সেটআপ (ঐচ্ছিক)" else "Step-by-Step Optional Setup", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                        Spacer(Modifier.height(8.dp))
                        val steps = if (isBn) listOf(
                            "১. মূল JIM-VR চালাতে Shizuku লাগে না — এটি কেবল উন্নত ব্যবহারকারীদের জন্য।",
                            "২. প্লে স্টোর বা অফিসিয়াল উৎস থেকে Shizuku ইনস্টল করুন (Android 11+)।",
                            "৩. ফোনের Developer Options → Wireless Debugging দিয়ে Shizuku চালু করুন।",
                            "৪. এখানে ফিরে এসে 'চেক করুন' ও 'অনুমতি দিন' ট্যাপ করুন। DRM অ্যাপ তবুও কালো দেখাবে।"
                        ) else listOf(
                            "1. Standard JIM-VR never requires Shizuku — Native Apps, Web Apps & Phone Link work without it.",
                            "2. Install Shizuku from official sources on Android 11–16.",
                            "3. Start Shizuku using Android Developer Options → Wireless Debugging.",
                            "4. Return here, tap Check, then Authorize. DRM / FLAG_SECURE apps remain black per Android security."
                        )
                        steps.forEach { s ->
                            Text(s, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary, modifier = Modifier.padding(vertical = 3.dp))
                        }
                    }
                }

                item(key = "shizuku_alt") {
                    SpatialGlassCard(accentBorder = JimVrColors.OpticCyan, onClick = onOpenPhoneLink) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = JimVrColors.OpticCyan)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isBn) "Shizuku ছাড়াই চান? Phone Link ব্যবহার করুন" else "Prefer Zero-Shizuku? Use Phone Link", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                                Text(stringResource(R.string.phone_link_subtitle), style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    drmDialogApp?.let { drmApp ->
        AlertDialog(
            onDismissRequest = { drmDialogApp = null },
            containerColor = Color(0xFF0E172A),
            icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = JimVrColors.CinemaAmber) },
            title = { Text(drmApp.label, color = JimVrColors.TextPrimary) },
            text = { Text(stringResource(R.string.apps_drm_notice), color = JimVrColors.TextSecondary) },
            confirmButton = {
                Button(onClick = {
                    val pkg = drmApp.packageName
                    drmDialogApp = null
                    onLaunchExternalApp(pkg)
                }) { Text(if (isBn) "বাইরে খুলুন" else "Open Externally") }
            },
            dismissButton = {
                TextButton(onClick = { drmDialogApp = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun StatusPillLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextMuted)
        Text(value, style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// =====================================================================
//  Built-in Interactive Spatial Native App Panes
// =====================================================================

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SpatialBrowserPane(
    initialUrl: String,
    isBn: Boolean,
    onUrlChanged: (String) -> Unit,
    onPinAsWindow: (String) -> Unit
) {
    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var activeUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val quickSites = listOf(
        "YouTube" to "https://m.youtube.com",
        "Google" to "https://www.google.com",
        "Wikipedia" to "https://en.m.wikipedia.org",
        "WhatsApp" to "https://web.whatsapp.com",
        "Telegram" to "https://web.telegram.org",
        "Facebook" to "https://m.facebook.com",
        "Instagram" to "https://www.instagram.com"
    )

    DisposableEffect(Unit) {
        onDispose {
            runCatching { webViewRef?.destroy() }
            webViewRef = null
        }
    }

    SpatialGlassCard {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            quickSites.forEach { (label, site) ->
                FilterChipPill(label, activeUrl.startsWith(site)) {
                    urlInput = site; activeUrl = site; onUrlChanged(site)
                    webViewRef?.loadUrl(site)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = { webViewRef?.goBack() }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = JimVrColors.TextPrimary)
            }
            IconButton(onClick = { webViewRef?.goForward() }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward", tint = JimVrColors.TextPrimary)
            }
            IconButton(onClick = { webViewRef?.reload() }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = JimVrColors.OpticCyan)
            }
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val normalized = when {
                        urlInput.startsWith("http://") || urlInput.startsWith("https://") -> urlInput.trim()
                        urlInput.contains(".") && !urlInput.contains(" ") -> "https://${urlInput.trim()}"
                        else -> "https://www.google.com/search?q=${Uri.encode(urlInput.trim())}"
                    }
                    activeUrl = normalized
                    urlInput = normalized
                    onUrlChanged(normalized)
                    webViewRef?.loadUrl(normalized)
                },
                shape = RoundedCornerShape(12.dp)
            ) { Text(if (isBn) "যান" else "Go") }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val u = request?.url?.toString() ?: return false
                                return !(u.startsWith("https://") || u.startsWith("http://"))
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) urlInput = url
                            }
                        }
                        loadUrl(activeUrl)
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { onPinAsWindow(activeUrl) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Text(if (isBn) "উইন্ডো ম্যানেজারে পিন করুন" else "Pin to Spatial Window Manager")
        }
    }
}

@Composable
private fun SpatialNotesPane(
    notes: List<SpatialNote>,
    isBn: Boolean,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    SpatialGlassCard {
        Text(if (isBn) "স্প্যাশাল নোটস (SQLite সংরক্ষিত)" else "Spatial Notes (SQLite Persisted)", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            placeholder = { Text(if (isBn) "শিরোনাম…" else "Note title…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            placeholder = { Text(if (isBn) "এখানে লিখুন…" else "Write your note here…") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (title.isNotBlank() || body.isNotBlank()) {
                    onAddNote(title.trim(), body.trim())
                    title = ""; body = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.action_save))
        }
        Spacer(Modifier.height(12.dp))
        if (notes.isEmpty()) {
            Text(if (isBn) "এখনও কোনো নোট নেই।" else "No notes saved yet.", color = JimVrColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
        } else {
            notes.forEach { n ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(n.title, style = MaterialTheme.typography.titleMedium, color = JimVrColors.OpticCyan)
                        Text(n.body, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
                    }
                    IconButton(onClick = { onDeleteNote(n.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = JimVrColors.TextMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpatialCalculatorPane(isBn: Boolean) {
    var display by remember { mutableStateOf("0") }
    var acc by remember { mutableDoubleStateOf(0.0) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetOnNext by remember { mutableStateOf(false) }

    fun applyPending(currentVal: Double): Double = when (pendingOp) {
        "+" -> acc + currentVal
        "−" -> acc - currentVal
        "×" -> acc * currentVal
        "÷" -> if (currentVal != 0.0) acc / currentVal else 0.0
        else -> currentVal
    }

    fun formatNum(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')

    fun press(key: String) {
        when (key) {
            "C" -> { display = "0"; acc = 0.0; pendingOp = null; resetOnNext = false }
            "⌫" -> display = if (display.length > 1) display.dropLast(1) else "0"
            "+", "−", "×", "÷" -> {
                val cur = display.toDoubleOrNull() ?: 0.0
                acc = if (pendingOp != null && !resetOnNext) applyPending(cur) else cur
                display = formatNum(acc)
                pendingOp = key
                resetOnNext = true
            }
            "=" -> {
                val cur = display.toDoubleOrNull() ?: 0.0
                val res = applyPending(cur)
                display = formatNum(res)
                acc = res
                pendingOp = null
                resetOnNext = true
            }
            "." -> {
                if (resetOnNext) { display = "0."; resetOnNext = false }
                else if (!display.contains(".")) display += "."
            }
            else -> {
                display = if (resetOnNext || display == "0") { resetOnNext = false; key } else display + key
            }
        }
    }

    val rows = listOf(
        listOf("C", "⌫", "÷", "×"),
        listOf("7", "8", "9", "−"),
        listOf("4", "5", "6", "+"),
        listOf("1", "2", "3", "="),
        listOf("0", ".")
    )

    SpatialGlassCard {
        Text(if (isBn) "স্প্যাশাল ক্যালকুলেটর" else "Spatial Calculator", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextSecondary)
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF070B12))
                .padding(16.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Column(horizontalAlignment = Alignment.End) {
                if (pendingOp != null) Text("${formatNum(acc)} $pendingOp", color = JimVrColors.OpticCyan, fontSize = 13.sp)
                Text(display, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Spacer(Modifier.height(10.dp))
        rows.forEach { r ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { key ->
                    val isOp = key in listOf("+", "−", "×", "÷", "=")
                    Box(
                        modifier = Modifier
                            .weight(if (key == "0") 2f else 1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                when {
                                    key == "=" -> JimVrColors.OpticCyan
                                    isOp -> JimVrColors.PrismIndigo.copy(alpha = 0.28f)
                                    else -> Color.White.copy(alpha = 0.08f)
                                }
                            )
                            .clickable { press(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(key, color = if (key == "=") Color(0xFF04131E) else Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpatialClockPane(isBn: Boolean) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var swRunning by remember { mutableStateOf(false) }
    var swMs by remember { mutableLongStateOf(0L) }
    var timerSec by remember { mutableIntStateOf(60) }
    var timerRunning by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(100L)
            nowMs = System.currentTimeMillis()
            if (swRunning) swMs += 100L
        }
    }
    LaunchedEffect(timerRunning) {
        while (timerRunning && timerSec > 0) {
            delay(1000L)
            timerSec--
            if (timerSec <= 0) timerRunning = false
        }
    }

    val clockStr = remember(nowMs / 1000L) { SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(nowMs)) }
    val dateStr = remember(nowMs / 60000L) { SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date(nowMs)) }

    SpatialGlassCard {
        Text(clockStr, style = MaterialTheme.typography.displaySmall, color = JimVrColors.OpticCyan)
        Text(dateStr, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
        Spacer(Modifier.height(14.dp))
        Text(if (isBn) "স্টপওয়াচ" else "Stopwatch", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
        val mins = (swMs / 60000L)
        val secs = (swMs / 1000L) % 60L
        val tenths = (swMs / 100L) % 10L
        Text(String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { swRunning = !swRunning }) { Text(if (swRunning) stringResource(R.string.action_pause) else stringResource(R.string.action_play)) }
            OutlinedButton(onClick = { swRunning = false; swMs = 0L }) { Text(stringResource(R.string.action_reset)) }
        }
        Spacer(Modifier.height(14.dp))
        Text(if (isBn) "কাউন্টডাউন টাইমার" else "Countdown Timer", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
        Text(String.format(Locale.US, "%02d:%02d", timerSec / 60, timerSec % 60), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = JimVrColors.CinemaAmber)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { timerRunning = !timerRunning }) { Text(if (timerRunning) stringResource(R.string.action_pause) else stringResource(R.string.action_play)) }
            OutlinedButton(onClick = { timerSec += 30 }) { Text("+30s") }
            OutlinedButton(onClick = { timerRunning = false; timerSec = 60 }) { Text("1m") }
        }
    }
}

@Composable
private fun SpatialCalendarPane(isBn: Boolean) {
    var monthOffset by remember { mutableIntStateOf(0) }
    val cal = remember(monthOffset) {
        Calendar.getInstance().apply { add(Calendar.MONTH, monthOffset); set(Calendar.DAY_OF_MONTH, 1) }
    }
    val today = remember { Calendar.getInstance() }
    val monthTitle = remember(monthOffset) { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time) }
    val firstDow = cal.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val isCurrentMonth = cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) && cal.get(Calendar.MONTH) == today.get(Calendar.MONTH)
    val todayDay = today.get(Calendar.DAY_OF_MONTH)

    SpatialGlassCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { monthOffset-- }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Prev", tint = JimVrColors.OpticCyan) }
            Text(monthTitle, style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
            IconButton(onClick = { monthOffset++ }) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next", tint = JimVrColors.OpticCyan) }
        }
        val headers = if (isBn) listOf("রবি", "সোম", "মঙ্গল", "বুধ", "বৃহ", "শুক্র", "শনি") else listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
        Row(modifier = Modifier.fillMaxWidth()) {
            headers.forEach { h ->
                Box(modifier = Modifier.weight(1f).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                    Text(h, style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted)
                }
            }
        }
        val cells = List(firstDow) { 0 } + (1..daysInMonth).toList()
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val d = week.getOrNull(i) ?: 0
                    val isToday = isCurrentMonth && d == todayDay
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(2.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isToday) JimVrColors.OpticCyan else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        if (d > 0) {
                            Text(
                                text = d.toString(),
                                color = if (isToday) Color(0xFF04131E) else JimVrColors.TextPrimary,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpatialOcrPane(
    isBn: Boolean,
    history: List<OcrEntry>,
    onTranslateText: (String) -> String,
    onPickImage: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var translated by remember { mutableStateOf("") }

    SpatialGlassCard {
        Text(if (isBn) "অনুবাদ OCR ও অফলাইন ইংরেজি → বাংলা" else "Onubad OCR & Offline EN → বাংলা", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
        Spacer(Modifier.height(8.dp))
        Button(onClick = onPickImage, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isBn) "ছবি থেকে লেখা স্ক্যান ও অনুবাদ করুন (ML Kit)" else "Scan Text from Image (On-Device ML Kit)")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            placeholder = { Text(if (isBn) "ইংরেজি লেখা লিখুন (যেমন Good morning, thank you)…" else "Type English text (e.g., Welcome, open door, menu)…") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { translated = onTranslateText(inputText) }, modifier = Modifier.fillMaxWidth()) {
            Text(if (isBn) "অফলাইনে অনুবাদ করুন" else "Translate Offline to বাংলা")
        }
        if (translated.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(JimVrColors.OpticCyan.copy(alpha = 0.14f)).padding(12.dp)) {
                Text(translated, style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
        }
        if (history.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(if (isBn) "সাম্প্রতিক অনুবাদ" else "Recent Scans", style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextMuted)
            history.take(5).forEach { e ->
                Text("${e.sourceText}  →  ${e.translatedText}", style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

@Composable
private fun SpatialGalleryPane(
    isBn: Boolean,
    photos: List<Uri>,
    onPickPhotos: () -> Unit
) {
    SpatialGlassCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (isBn) "স্প্যাশাল গ্যালারি (Android Photo Picker)" else "Spatial Gallery (Scoped Photo Picker)", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
            Button(onClick = onPickPhotos, shape = RoundedCornerShape(12.dp)) {
                Text(if (isBn) "ছবি বাছুন" else "Pick Photos")
            }
        }
        Spacer(Modifier.height(10.dp))
        if (photos.isEmpty()) {
            Text(if (isBn) "কোনো ফাইল পারমিশন ছাড়াই নিরাপদে ছবি দেখতে 'ছবি বাছুন' চাপুন।" else "Tap Pick Photos to view gallery images safely using Android's privacy-preserving Photo Picker.", color = JimVrColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(photos, key = { it.toString() }) { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected photo",
                        modifier = Modifier.size(160.dp).clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }
    }
}

@Composable
private fun SpatialFilesPane(isBn: Boolean) {
    val ctx = LocalContext.current
    val files = remember {
        val dirs = listOfNotNull(
            ctx.getExternalFilesDir(Environment.DIRECTORY_MOVIES),
            ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
            ctx.filesDir
        )
        dirs.flatMap { d -> d.walkTopDown().maxDepth(2).filter { it.isFile }.toList() }.take(30)
    }
    SpatialGlassCard {
        Text(if (isBn) "ফাইল ম্যানেজার ও ডাউনলোডস" else "Spatial File Manager & Downloads", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
        Spacer(Modifier.height(8.dp))
        if (files.isEmpty()) {
            Text(if (isBn) "JIM-VR অ্যাপ স্টোরেজে এখনো কোনো এক্সপোর্ট করা ফাইল নেই।" else "No local JIM-VR exported files yet. Drawings and recordings appear here automatically.", color = JimVrColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        } else {
            files.forEach { f ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(f.name, color = JimVrColors.TextPrimary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${(f.length() / 1024L).coerceAtLeast(1)} KB", color = JimVrColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun SpatialMusicPane(
    isBn: Boolean,
    onPlayTrack: (String) -> Unit,
    onStopTrack: () -> Unit
) {
    val tracks = listOf(
        "ocean_waves" to (if (isBn) "সমুদ্রের ঢেউ (৩ডি)" else "Ocean Waves (Spatial 3D)"),
        "rain_thunder" to (if (isBn) "বৃষ্টির রাত ও বজ্রপাত" else "Rainy Night & Distant Thunder"),
        "fireplace_crackle" to (if (isBn) "উষ্ণ ফায়ারপ্লেস লাউঞ্জ" else "Warm Fireplace Lounge"),
        "arctic_aurora" to (if (isBn) "অরোরা সিন্থ অ্যাম্বিয়েন্স" else "Aurora Ambient Synth"),
        "deep_space" to (if (isBn) "গভীর মহাকাশ শান্ত ধ্বনি" else "Deep Space Calm Drone"),
        "zen_garden" to (if (isBn) "জেন বাগান ও পাখির ডাক" else "Zen Garden & Birds")
    )
    var playing by remember { mutableStateOf<String?>(null) }

    SpatialGlassCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (isBn) "স্প্যাশাল অ্যাম্বিয়েন্ট মিউজিক প্লেয়ার" else "Spatial Ambient Sound Player", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
            if (playing != null) {
                OutlinedButton(onClick = { playing = null; onStopTrack() }) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_stop))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        tracks.forEach { (id, title) ->
            val isSel = playing == id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSel) JimVrColors.OpticCyan.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f))
                    .clickable { playing = id; onPlayTrack(id) }
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = if (isSel) JimVrColors.OpticCyan else JimVrColors.TextPrimary, style = MaterialTheme.typography.bodyLarge)
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (isSel) JimVrColors.OpticCyan else JimVrColors.TextMuted)
            }
        }
    }
}

@Composable
private fun SpatialKeyboardPane(isBn: Boolean) {
    val ctx = LocalContext.current
    var buffer by remember { mutableStateOf("") }
    var banglaRow by remember { mutableStateOf(isBn) }
    val keyRows = if (banglaRow) {
        listOf(
            listOf("অ", "আ", "ই", "ঈ", "উ", "এ", "ও", "ক", "খ", "গ"),
            listOf("চ", "জ", "ত", "দ", "ন", "প", "ব", "ম", "র", "ল"),
            listOf("স", "হ", "া", "ি", "ু", "ে", "ো", "্", "।", "⌫")
        )
    } else {
        listOf(
            listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"),
            listOf("A", "S", "D", "F", "G", "H", "J", "K", "L"),
            listOf("Z", "X", "C", "V", "B", "N", "M", ".", "⌫")
        )
    }

    SpatialGlassCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (isBn) "ভাসমান স্প্যাশাল কীবোর্ড" else "Floating Spatial Keyboard", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
            FilterChipPill(if (banglaRow) "বাংলা" else "EN", true) { banglaRow = !banglaRow }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF070B12)).padding(12.dp)
        ) {
            Text(buffer.ifEmpty { if (isBn) "এখানে টাইপ হবে…" else "Typed spatial text appears here…" }, color = if (buffer.isEmpty()) JimVrColors.TextMuted else Color.White)
        }
        Spacer(Modifier.height(10.dp))
        keyRows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { k ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.09f))
                            .clickable {
                                buffer = if (k == "⌫") buffer.dropLast(1) else buffer + k
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(k, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { buffer += " " }, modifier = Modifier.weight(1.6f)) { Text("SPACE") }
            Button(
                onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("JIM-VR", buffer))
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "কপি" else "Copy")
            }
        }
    }
}

@Composable
private fun SpatialSystemMonitorPane(
    isBn: Boolean,
    capabilities: DeviceCapabilitiesSnapshot,
    batteryPct: Int,
    tempC: Float
) {
    SpatialGlassCard {
        Text(if (isBn) "লাইভ ডিভাইস সিস্টেম মনিটর" else "Live Device System Monitor", style = MaterialTheme.typography.titleMedium, color = JimVrColors.OpticCyan)
        Spacer(Modifier.height(8.dp))
        StatusPillLine(if (isBn) "মডেল" else "Device", "${capabilities.manufacturer} ${capabilities.model}")
        StatusPillLine("Android API", "API ${capabilities.apiLevel} · GLES ${capabilities.glesMajorVersion}.0")
        StatusPillLine(if (isBn) "র‍্যাম ও সিপিইউ" else "RAM / CPU", "${capabilities.totalRamMb} MB · ${capabilities.cpuCores} Cores")
        StatusPillLine(if (isBn) "ডিসপ্লে" else "Max Display Hz", "${capabilities.maxRefreshRateHz.toInt()} Hz")
        StatusPillLine(if (isBn) "ব্যাটারি ও তাপমাত্রা" else "Battery & Thermal", "$batteryPct% · ${String.format(Locale.US, "%.1f", tempC)}°C")
        StatusPillLine(if (isBn) "ভিডিও এনকোডার" else "H.264 Encoder", "${capabilities.maxEncoderHeight}p @ ${capabilities.maxEncoderFps}fps")
    }
}

// =====================================================================
//  JIM-VR Phone Link Screen (VR Receiver + Companion Sender)
// =====================================================================

@Composable
fun PhoneLinkScreen(
    settings: JimVrSettings,
    receiverState: PhoneLinkState,
    senderStatus: String,
    onStartReceiver: () -> Unit,
    onStopReceiver: () -> Unit,
    onStartSender: (host: String, port: Int, pin: String) -> Unit,
    onStopSender: () -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    var receiverTab by remember { mutableStateOf(true) }
    var targetHost by remember { mutableStateOf("192.168.1.") }
    var targetPin by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var forceLandscapeFrame by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.phone_link_title),
                subtitle = stringResource(R.string.phone_link_subtitle),
                onOpenManualContext = onOpenManualContext
            )
        }

        item {
            SpatialGlassCard(accentBorder = JimVrColors.CinemaAmber) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = JimVrColors.CinemaAmber)
                    Text(stringResource(R.string.phone_link_disclaimer), style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChipPill(if (isBn) "ভিআর রিসিভার" else "VR Receiver", receiverTab) { receiverTab = true }
                FilterChipPill(if (isBn) "কম্প্যানিয়ন সেন্ডার (২য় ফোন)" else "Companion Sender (2nd Phone)", !receiverTab) { receiverTab = false }
            }
        }

        if (receiverTab) {
            item {
                SpatialGlassCard(elevated = true, accentBorder = if (receiverState.connectedPeer != null) JimVrColors.SignalEmerald else JimVrColors.OpticCyan) {
                    Text(stringResource(R.string.phone_link_receiver), style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    StatusPillLine("LAN IP", "${receiverState.localIp}:${receiverState.port}")
                    StatusPillLine(if (isBn) "পেয়ারিং পিন" else "Pairing PIN", receiverState.pairingPin)
                    StatusPillLine(if (isBn) "অবস্থা" else "Status", receiverState.statusText)
                    if (receiverState.connectedPeer != null) {
                        StatusPillLine("Stream", "${receiverState.fps} FPS · ${if (receiverState.landscape) "Landscape" else "Portrait"}")
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { if (receiverState.receiverRunning) onStopReceiver() else onStartReceiver() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (receiverState.receiverRunning) JimVrColors.AlertCrimson else JimVrColors.OpticCyan,
                                contentColor = if (receiverState.receiverRunning) Color.White else Color(0xFF04131E)
                            )
                        ) {
                            Text(if (receiverState.receiverRunning) stringResource(R.string.action_stop) else (if (isBn) "রিসিভার চালু করুন" else "Start Receiver"), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { forceLandscapeFrame = !forceLandscapeFrame }, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.ScreenRotation, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            item {
                val frameBmp: Bitmap? = receiverState.latestFrame
                SpatialGlassCard {
                    Text(if (isBn) "লাইভ মিররড স্ক্রিন উইন্ডো" else "Live Mirrored Spatial Window", style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (forceLandscapeFrame || receiverState.landscape) 16f / 9f else 9f / 14f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF070B12))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (frameBmp != null) {
                            Image(
                                bitmap = frameBmp.asImageBitmap(),
                                contentDescription = "Mirrored phone screen",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Text(
                                text = if (isBn) "দ্বিতীয় ফোনে JIM-VR → Phone Link → Sender খুলে উপরের IP ও PIN দিন।" else "On your 2nd phone, open JIM-VR → Phone Link → Companion Sender and enter the LAN IP & PIN above.",
                                color = JimVrColors.TextMuted,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }
            }
        } else {
            item {
                SpatialGlassCard(elevated = true, accentBorder = JimVrColors.PrismIndigo) {
                    Text(stringResource(R.string.phone_link_sender), style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = targetHost,
                        onValueChange = { targetHost = it; validationError = null },
                        label = { Text(if (isBn) "রিসিভার IP বা 'usb'" else "Receiver LAN IP or 'usb'") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = targetPin,
                        onValueChange = { targetPin = it.take(4); validationError = null },
                        label = { Text(if (isBn) "৪-সংখ্যার পেয়ারিং পিন" else "4-Digit Pairing PIN") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    validationError?.let { err ->
                        Spacer(Modifier.height(6.dp))
                        Text(err, color = JimVrColors.AlertCrimson, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    StatusPillLine(if (isBn) "সেন্ডার অবস্থা" else "Sender Status", senderStatus)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val parsed = PhoneLinkProtocol.parseHostPort(targetHost)
                                when {
                                    parsed == null || !PhoneLinkProtocol.isPrivateOrLoopbackIp(parsed.first) ->
                                        validationError = if (isBn) "সঠিক লোকাল LAN IP (যেমন 192.168.x.x) বা 'usb' লিখুন।" else "Enter a valid local LAN IP (192.168.x.x / 10.x.x.x) or 'usb'."
                                    !PhoneLinkProtocol.isValidPin(targetPin) ->
                                        validationError = if (isBn) "৪-সংখ্যার পিন দিন।" else "Enter the 4-digit PIN shown on the VR headset phone."
                                    else -> onStartSender(parsed.first, parsed.second, targetPin)
                                }
                            },
                            modifier = Modifier.weight(1.3f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(if (isBn) "মিররিং শুরু করুন" else "Start Mirroring")
                        }
                        OutlinedButton(onClick = onStopSender, modifier = Modifier.weight(0.8f), shape = RoundedCornerShape(14.dp)) {
                            Text(stringResource(R.string.action_stop))
                        }
                    }
                }
            }
        }
    }
}
