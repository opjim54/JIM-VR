package com.jimvr.xr.ui.home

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jimvr.core.arcade.ArcadeCatalog
import com.jimvr.core.device.DeviceCapabilitiesSnapshot
import com.jimvr.core.places.PlacesCatalog
import com.jimvr.core.spatial.SpatialAppKind
import com.jimvr.core.spatial.WindowAnchorMode
import com.jimvr.core.spatial.WorkspaceLayoutPreset
import com.jimvr.core.spatial.WorkspaceSnapshot
import com.jimvr.core.tracking.HeadTrackingMode
import com.jimvr.xr.R
import com.jimvr.xr.data.AppFolder
import com.jimvr.xr.data.AppLang
import com.jimvr.xr.data.JimVrSettings
import com.jimvr.xr.ui.theme.AssetPreviewImage
import com.jimvr.xr.ui.theme.JimVrBrandMark
import com.jimvr.xr.ui.theme.JimVrColors
import com.jimvr.xr.ui.theme.ScreenHeaderWithHelp
import com.jimvr.xr.ui.theme.SpatialGlassCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class JimVrRoute {
    HOME,
    PLACES,
    CINEMA,
    ARCADE,
    APPS,
    WINDOWS,
    PHONE_LINK,
    RECORDING,
    CALIBRATION,
    CONTROLLERS,
    DEVICE_INFO,
    MANUAL,
    SETTINGS,
    NOTIFICATIONS
}

/**
 * VisionOS + Horizon OS inspired Top Telemetry Pill (Time · Battery · Thermal · Tracking · EN/বাংলা · Quick Settings).
 */
@Composable
fun TopTelemetryBar(
    settings: JimVrSettings,
    trackingMode: HeadTrackingMode,
    batteryPct: Int,
    tempC: Float,
    alertCount: Int,
    onToggleLanguage: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    onOpenNotifications: () -> Unit,
    onTriggerVoice: () -> Unit
) {
    val timeStr = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val trackText = when (trackingMode) {
        HeadTrackingMode.ARCORE_6DOF -> stringResource(R.string.tracking_6dof)
        HeadTrackingMode.GYRO_3DOF -> stringResource(R.string.tracking_3dof)
        HeadTrackingMode.VISUAL_NO_GYRO -> stringResource(R.string.tracking_no_gyro)
        HeadTrackingMode.TOUCH_FALLBACK -> stringResource(R.string.tracking_touch)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JimVrBrandMark(size = 32.dp)
            Column {
                Text("JIM-VR", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary, fontWeight = FontWeight.Bold)
                Text("$timeStr · $batteryPct% · ${tempC.toInt()}°C · $trackText", style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            // Instant EN / বাংলা language switch right in the top bar
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(JimVrColors.OpticCyan.copy(alpha = 0.16f))
                    .border(1.dp, JimVrColors.OpticCyan.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleLanguage)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(stringResource(R.string.action_language_toggle), color = JimVrColors.OpticCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            CircleGlassIcon(Icons.Rounded.Mic, stringResource(R.string.action_voice_command), onClick = onTriggerVoice)
            Box {
                CircleGlassIcon(Icons.Rounded.Notifications, stringResource(R.string.nav_notifications), onClick = onOpenNotifications)
                if (alertCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(JimVrColors.CinemaAmber)
                    )
                }
            }
            CircleGlassIcon(Icons.Rounded.Tune, stringResource(R.string.action_quick_settings), onClick = onOpenQuickSettings)
        }
    }
}

@Composable
private fun CircleGlassIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = JimVrColors.TextPrimary, modifier = Modifier.size(18.dp))
    }
}

/**
 * Floating Bottom Spatial Navigation Dock with clear icons + readable labels (beginner friendly!).
 */
@Composable
fun BottomSpatialDock(
    currentRoute: JimVrRoute,
    onNavigate: (JimVrRoute) -> Unit
) {
    val items = listOf(
        Triple(JimVrRoute.HOME, Icons.Rounded.Home, R.string.nav_home),
        Triple(JimVrRoute.PLACES, Icons.Rounded.Public, R.string.nav_places),
        Triple(JimVrRoute.CINEMA, Icons.Rounded.Movie, R.string.nav_cinema),
        Triple(JimVrRoute.ARCADE, Icons.Rounded.SportsEsports, R.string.nav_arcade),
        Triple(JimVrRoute.APPS, Icons.Rounded.Apps, R.string.nav_apps),
        Triple(JimVrRoute.WINDOWS, Icons.Rounded.DesktopWindows, R.string.nav_windows),
        Triple(JimVrRoute.MANUAL, Icons.AutoMirrored.Rounded.MenuBook, R.string.nav_manual)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xEB0E172A))
            .border(1.dp, Brush.verticalGradient(listOf(JimVrColors.SpecularTop, JimVrColors.SpecularBottom)), RoundedCornerShape(26.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (route, icon, labelRes) ->
            val selected = route == currentRoute
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) Color.White else Color.Transparent)
                    .clickable { onNavigate(route) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(labelRes),
                    tint = if (selected) Color(0xFF070B12) else JimVrColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(labelRes),
                    color = if (selected) Color(0xFF070B12) else JimVrColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Brand-New JIM-VR Spatial Home Screen.
 */
@Composable
fun SpatialHomeScreen(
    settings: JimVrSettings,
    capabilities: DeviceCapabilitiesSnapshot,
    workspace: WorkspaceSnapshot,
    folders: List<AppFolder>,
    onEnterStereoVr: () -> Unit,
    onEnterMonoVr: () -> Unit,
    onNavigate: (JimVrRoute) -> Unit,
    onSelectPlace: (String) -> Unit,
    onLaunchGame: (String) -> Unit,
    onCreateFolder: (String, List<String>) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onSearchQuerySubmit: (String) -> Unit,
    onOpenManualContext: (String) -> Unit
) {
    val isBn = settings.language == AppLang.BN
    val activePlace = PlacesCatalog.findById(settings.activePlaceId)
    var searchText by remember { mutableStateOf("") }
    var showFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Photorealistic Active Environment Hero Card with Launch VR CTAs
        item(key = "hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(224.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .border(1.dp, Brush.verticalGradient(listOf(JimVrColors.SpecularTop, JimVrColors.SpecularBottom)), RoundedCornerShape(26.dp))
            ) {
                AssetPreviewImage(
                    assetPath = activePlace.thumbnailAsset,
                    contentDescription = activePlace.nameEn,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x55070B12), Color(0xCC070B12), Color(0xF5070B12))
                            )
                        )
                )
                Column(
                    modifier = Modifier.fillMaxSize().padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(stringResource(R.string.home_active_place), style = MaterialTheme.typography.labelSmall, color = JimVrColors.OpticCyan)
                            Text(if (isBn) activePlace.nameBn else activePlace.nameEn, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(JimVrColors.CinemaAmber.copy(alpha = 0.22f))
                                .border(1.dp, JimVrColors.CinemaAmber.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(stringResource(R.string.home_level_xp, settings.level, settings.xpTotal), color = JimVrColors.CinemaAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = if (isBn) activePlace.subtitleBn else activePlace.subtitleEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = JimVrColors.TextSecondary,
                        maxLines = 2
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onEnterStereoVr,
                            modifier = Modifier.weight(1.2f).height(48.dp),
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = JimVrColors.OpticCyan, contentColor = Color(0xFF04131E))
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_enter_vr), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onEnterMonoVr,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(15.dp)
                        ) {
                            Text(if (isBn) "৩৬০° (বক্স ছাড়া)" else "360° Mono", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // 2. Universal Search Bar
        item(key = "search") {
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = { Text(stringResource(R.string.action_search_hint), color = JimVrColors.TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = JimVrColors.OpticCyan) },
                trailingIcon = {
                    if (searchText.isNotBlank()) {
                        TextButton(onClick = { onSearchQuerySubmit(searchText) }) {
                            Text(if (isBn) "খুঁজুন" else "Go", color = JimVrColors.OpticCyan)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 3. System Hub Tiles (Quick Access to all 20 Required Sections!)
        item(key = "hub") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.home_quick_launch), style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
                Text(
                    text = stringResource(R.string.action_how_to_use),
                    color = JimVrColors.OpticCyan,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clickable { onOpenManualContext("home") }
                )
            }
            Spacer(Modifier.height(10.dp))
            val quickModules = listOf(
                Triple(JimVrRoute.PHONE_LINK, Icons.Rounded.PhoneAndroid, R.string.nav_phone_link),
                Triple(JimVrRoute.RECORDING, Icons.Rounded.FiberManualRecord, R.string.nav_recording),
                Triple(JimVrRoute.CALIBRATION, Icons.Rounded.CenterFocusStrong, R.string.nav_calibration),
                Triple(JimVrRoute.CONTROLLERS, Icons.Rounded.SportsEsports, R.string.nav_controllers),
                Triple(JimVrRoute.DEVICE_INFO, Icons.Rounded.DevicesOther, R.string.nav_device_info),
                Triple(JimVrRoute.SETTINGS, Icons.Rounded.Settings, R.string.nav_settings),
                Triple(JimVrRoute.MANUAL, Icons.AutoMirrored.Rounded.MenuBook, R.string.nav_manual)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(quickModules, key = { it.first.name }) { (route, icon, titleRes) ->
                    SpatialGlassCard(
                        modifier = Modifier.width(122.dp),
                        cornerRadius = 18.dp,
                        onClick = { onNavigate(route) }
                    ) {
                        Icon(icon, contentDescription = null, tint = if (route == JimVrRoute.MANUAL) JimVrColors.CinemaAmber else JimVrColors.OpticCyan, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(titleRes), style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 4. Open Spatial Windows Summary
        item(key = "windows_summary") {
            SpatialGlassCard(onClick = { onNavigate(JimVrRoute.WINDOWS) }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(stringResource(R.string.home_open_windows), style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                        Text(
                            text = if (isBn) "${workspace.windows.size}টি জানালা · লেআউট: ${workspace.layout.name}" else "${workspace.windows.size} windows · Layout: ${workspace.layout.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JimVrColors.TextSecondary
                        )
                    }
                    Icon(Icons.Rounded.DesktopWindows, contentDescription = null, tint = JimVrColors.PrismIndigo)
                }
            }
        }

        // 5. Favorite Places Carousel (Photorealistic Static Thumbnails — Smooth 60/90 FPS!)
        item(key = "fav_places") {
            Text(stringResource(R.string.home_favorites_section), style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            val favPlaces = PlacesCatalog.all.filter { it.id in settings.favoritePlaceIds }.ifEmpty { PlacesCatalog.all.take(4) }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(favPlaces, key = { it.id }) { p ->
                    Box(
                        modifier = Modifier
                            .width(172.dp)
                            .height(106.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                            .clickable { onSelectPlace(p.id) }
                    ) {
                        AssetPreviewImage(p.thumbnailAsset, p.nameEn, modifier = Modifier.fillMaxSize())
                        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD070B12)))))
                        Text(
                            text = if (isBn) p.nameBn else p.nameEn,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                        )
                    }
                }
            }
        }

        // 6. Featured Arcade Games Strip
        item(key = "fav_games") {
            Text(stringResource(R.string.arcade_title), style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            val featured = ArcadeCatalog.all.take(5)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(featured, key = { it.id }) { g ->
                    SpatialGlassCard(
                        modifier = Modifier.width(164.dp),
                        accentBorder = Color(g.accentHex),
                        onClick = { onLaunchGame(g.id) }
                    ) {
                        Text(if (isBn) g.category.labelBn else g.category.labelEn, style = MaterialTheme.typography.labelSmall, color = Color(g.accentHex))
                        Spacer(Modifier.height(4.dp))
                        Text(if (isBn) g.titleBn else g.titleEn, style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text(if (isBn) g.summaryBn else g.summaryEn, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 7. User App Folders (Create / Rearrange / Delete)
        item(key = "folders") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.home_folders_section), style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
                TextButton(onClick = { showFolderDialog = true }) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.home_create_folder))
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                folders.forEach { folder ->
                    SpatialGlassCard(onClick = { onNavigate(JimVrRoute.APPS) }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = JimVrColors.OpticCyan)
                                Column {
                                    Text(folder.name, style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                                    Text("${folder.appIds.size} apps · ${folder.appIds.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = { onDeleteFolder(folder.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete Folder", tint = JimVrColors.TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text(stringResource(R.string.home_create_folder)) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    placeholder = { Text(if (isBn) "ফোল্ডারের নাম…" else "Folder name…") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newFolderName.isNotBlank()) {
                        onCreateFolder(newFolderName.trim(), listOf("browser", "notes", "calculator"))
                        newFolderName = ""
                    }
                    showFolderDialog = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

/**
 * Spatial Window Manager Screen (Single/Dual/Triple/Stacked/Cinema/Custom + Move/Resize/Min/Max/Pin/Follow/Close).
 */
@Composable
fun SpatialWindowManagerScreen(
    settings: JimVrSettings,
    workspace: WorkspaceSnapshot,
    onApplyLayout: (WorkspaceLayoutPreset) -> Unit,
    onOpenWindow: (SpatialAppKind, String) -> Unit,
    onResizeWindow: (String, Float) -> Unit,
    onToggleMin: (String) -> Unit,
    onToggleMax: (String) -> Unit,
    onCycleAnchor: (String, WindowAnchorMode) -> Unit,
    onCloseWindow: (String) -> Unit,
    onToggleHideAll: () -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.wm_title),
                subtitle = stringResource(R.string.wm_subtitle),
                onOpenManualContext = onOpenManualContext
            )
        }

        // Layout preset chips
        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val presets = listOf(
                    WorkspaceLayoutPreset.SINGLE to R.string.wm_layout_single,
                    WorkspaceLayoutPreset.DUAL to R.string.wm_layout_dual,
                    WorkspaceLayoutPreset.TRIPLE to R.string.wm_layout_triple,
                    WorkspaceLayoutPreset.STACKED to R.string.wm_layout_stacked,
                    WorkspaceLayoutPreset.CINEMA to R.string.wm_layout_cinema,
                    WorkspaceLayoutPreset.CUSTOM to R.string.wm_layout_custom
                )
                presets.forEach { (preset, res) ->
                    val sel = workspace.layout == preset
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) JimVrColors.OpticCyan else Color.White.copy(alpha = 0.08f))
                            .clickable { onApplyLayout(preset) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(stringResource(res), color = if (sel) Color(0xFF04131E) else Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Quick Spawn Native Spatial Windows + Hide/Restore toggle
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onOpenWindow(SpatialAppKind.BROWSER, if (isBn) "স্প্যাশাল ব্রাউজার" else "Spatial Browser") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBn) "ব্রাউজার" else "Browser", maxLines = 1)
                }
                Button(
                    onClick = { onOpenWindow(SpatialAppKind.NOTES, if (isBn) "নোটস" else "Notes") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBn) "নোটস" else "Notes", maxLines = 1)
                }
                OutlinedButton(onClick = onToggleHideAll, shape = RoundedCornerShape(14.dp)) {
                    Icon(if (workspace.hiddenAll) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (workspace.windows.isEmpty()) {
            item {
                SpatialGlassCard {
                    Text(stringResource(R.string.wm_empty), style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
                }
            }
        } else {
            items(workspace.windows, key = { it.id }) { win ->
                val anchorLabel = when (win.anchorMode) {
                    WindowAnchorMode.WORLD_PINNED -> stringResource(R.string.wm_anchor_world)
                    WindowAnchorMode.SURFACE_WALL -> stringResource(R.string.wm_anchor_wall)
                    WindowAnchorMode.SURFACE_DESK -> stringResource(R.string.wm_anchor_desk)
                    WindowAnchorMode.HEAD_FOLLOW -> stringResource(R.string.wm_anchor_head)
                }
                SpatialGlassCard(accentBorder = if (win.id == workspace.activeWindowId) JimVrColors.OpticCyan else null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(win.title, style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                            Text(
                                text = "${String.format(Locale.US, "%.2f", win.widthMeters)}m × ${String.format(Locale.US, "%.2f", win.heightMeters)}m · ${String.format(Locale.US, "%.1f", win.distanceMeters)}m · $anchorLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = JimVrColors.TextMuted
                            )
                        }
                        IconButton(onClick = { onCloseWindow(win.id) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = JimVrColors.AlertCrimson)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // VisionOS/Horizon-style Control Bar ornament
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onResizeWindow(win.id, 0.85f) }, shape = RoundedCornerShape(999.dp)) { Text("−") }
                        OutlinedButton(onClick = { onResizeWindow(win.id, 1.18f) }, shape = RoundedCornerShape(999.dp)) { Text("+") }
                        OutlinedButton(onClick = { onToggleMin(win.id) }, shape = RoundedCornerShape(999.dp)) {
                            Icon(Icons.Rounded.Minimize, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        OutlinedButton(onClick = { onToggleMax(win.id) }, shape = RoundedCornerShape(999.dp)) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        OutlinedButton(onClick = {
                            val modes = WindowAnchorMode.entries
                            val next = modes[(modes.indexOf(win.anchorMode) + 1) % modes.size]
                            onCycleAnchor(win.id, next)
                        }, shape = RoundedCornerShape(999.dp)) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(anchorLabel, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Quick Settings Overlay Modal Sheet.
 */
@Composable
fun QuickSettingsDialog(
    settings: JimVrSettings,
    onUpdate: ((JimVrSettings) -> JimVrSettings) -> Unit,
    onRecenter: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E172A),
        title = { Text(stringResource(R.string.action_quick_settings), color = JimVrColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QsToggle(stringResource(R.string.qs_sbs_stereo), settings.sbsStereoEnabled) { v -> onUpdate { it.copy(sbsStereoEnabled = v) } }
                QsToggle(stringResource(R.string.qs_hand_tracking), settings.handTrackingEnabled) { v -> onUpdate { it.copy(handTrackingEnabled = v) } }
                QsToggle(stringResource(R.string.qs_gaze_dwell), settings.gazeDwellEnabled) { v -> onUpdate { it.copy(gazeDwellEnabled = v) } }
                QsToggle(stringResource(R.string.qs_passthrough), settings.passthroughEnabled) { v -> onUpdate { it.copy(passthroughEnabled = v) } }
                QsToggle(stringResource(R.string.qs_spatial_audio), settings.masterSoundEnabled) { v -> onUpdate { it.copy(masterSoundEnabled = v) } }
                QsToggle(stringResource(R.string.qs_reduced_motion), settings.reducedMotion) { v -> onUpdate { it.copy(reducedMotion = v) } }
                Text("${stringResource(R.string.qs_immersion_level)}: ${(settings.envImmersion * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextSecondary)
                Slider(value = settings.envImmersion, onValueChange = { v -> onUpdate { it.copy(envImmersion = v) } }, valueRange = 0.2f..1.0f)
                OutlinedButton(onClick = onRecenter, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_recenter))
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } }
    )
}

@Composable
private fun QsToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextPrimary)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
