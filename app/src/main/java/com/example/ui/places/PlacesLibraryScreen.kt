package com.example.ui.places

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.GraphicsQuality
import com.example.core.HeadPose
import com.example.core.LocalLanguage
import com.example.core.PlaceCategory
import com.example.core.PlaceInfo
import com.example.core.PlaceLightingMode
import com.example.core.PlacesCatalog
import com.example.core.UiCopy
import com.example.core.VrEnvironment
import com.example.core.VrSettings
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialDisplayFamily
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.VoidBlack

/**
 * Dedicated Places Library featuring all 20 real-time animated virtual environments
 * with live animated mini-previews, search, favorites, lighting/brightness/audio tuning,
 * quality tiers, auto-switching, preview dialog, and immersive mode launch.
 */
@Composable
fun PlacesLibraryScreen(
    settings: VrSettings,
    headPose: HeadPose,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSelectPlace: (VrEnvironment) -> Unit,
    onEnterImmersive: (VrEnvironment) -> Unit,
    onToggleFavorite: (VrEnvironment) -> Unit,
    onSetLighting: (PlaceLightingMode) -> Unit,
    onSetBrightness: (Float) -> Unit,
    onSetAmbientVolume: (Float) -> Unit,
    onSetQuality: (GraphicsQuality) -> Unit,
    onSetAutoSwitchMinutes: (Int) -> Unit,
) {
    BackHandler(onBack = onBack)
    val lang = LocalLanguage.current
    var category by remember { mutableStateOf(PlaceCategory.ALL) }
    var search by remember { mutableStateOf("") }
    var previewPlace by remember { mutableStateOf<PlaceInfo?>(null) }

    val favorites = remember(settings.favoritePlacesCsv) {
        settings.favoritePlacesCsv.split(',').filter { it.isNotBlank() }.toSet()
    }
    val filtered = remember(category, search, favorites) {
        PlacesCatalog.filter(category, search, favorites)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 820.dp)) {
            VrTopBar(
                title = UiCopy.t(lang, "Virtual Places (${PlacesCatalog.count})", "ভার্চুয়াল প্লেসেস (${PlacesCatalog.count})"),
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Global Environment Controls Card
                item {
                    VrGlassCard(borderColor = AirCyan.copy(alpha = 0.45f)) {
                        Text(
                            text = UiCopy.t(lang, "Atmosphere & Quality", "আলো, সাউন্ড ও গ্রাফিক্স"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = IceWhite,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlaceLightingMode.entries.forEach { mode ->
                                val sel = settings.placeLightingMode == mode
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (sel) AirCyan.copy(alpha = 0.24f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.dp, if (sel) AirCyan else GlassBorder),
                                    modifier = Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable { onSetLighting(mode) },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                        Text(UiCopy.t(lang, mode.labelEn, mode.labelBn), style = MaterialTheme.typography.labelLarge, color = if (sel) AirCyan else IceWhite)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = AirCyan, modifier = Modifier.size(16.dp))
                            Text(UiCopy.t(lang, "Brightness", "উজ্জ্বলতা"), style = MaterialTheme.typography.labelMedium, color = MistGrey, modifier = Modifier.width(76.dp))
                            Slider(value = settings.placeBrightness, onValueChange = onSetBrightness, valueRange = 0.3f..1.15f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = AirCyan, activeTrackColor = AirCyan))
                            Text("${(settings.placeBrightness * 100).toInt()}%", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = AirCyan)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(16.dp))
                            Text(UiCopy.t(lang, "Ambience", "অ্যাম্বিয়েন্স"), style = MaterialTheme.typography.labelMedium, color = MistGrey, modifier = Modifier.width(76.dp))
                            Slider(value = settings.ambientVolume, onValueChange = onSetAmbientVolume, valueRange = 0f..1f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = EmeraldLive, activeTrackColor = EmeraldLive))
                            Text("${(settings.ambientVolume * 100).toInt()}%", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = EmeraldLive)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            GraphicsQuality.entries.forEach { q ->
                                val sel = settings.graphicsQuality == q
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) EmeraldLive.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.dp, if (sel) EmeraldLive else GlassBorder),
                                    modifier = Modifier.height(38.dp).clip(RoundedCornerShape(10.dp)).clickable { onSetQuality(q) },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(UiCopy.t(lang, q.labelEn, q.labelBn), style = MaterialTheme.typography.labelSmall, color = if (sel) EmeraldLive else IceWhite)
                                    }
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            listOf(0 to "Off", 5 to "5m", 15 to "15m", 30 to "30m").forEach { (mins, label) ->
                                val sel = settings.autoSwitchIntervalMin == mins
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) AirCyan.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.dp, if (sel) AirCyan else GlassBorder),
                                    modifier = Modifier.height(38.dp).clip(RoundedCornerShape(10.dp)).clickable { onSetAutoSwitchMinutes(mins) },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                        Text(if (mins == 0) UiCopy.t(lang, "Auto: Off", "অটো: বন্ধ") else "↻ $label", style = MaterialTheme.typography.labelSmall, color = if (sel) AirCyan else MistGrey)
                                    }
                                }
                            }
                        }
                    }
                }

                // Search bar
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = AirCyan) },
                        trailingIcon = {
                            if (search.isNotEmpty()) {
                                IconButton(onClick = { search = "" }) { Icon(Icons.Filled.Clear, contentDescription = null, tint = MistGrey) }
                            }
                        },
                        placeholder = { Text(UiCopy.t(lang, "Search 20 animated places…", "২০টি অ্যানিমেটেড পরিবেশ খুঁজুন…"), color = MistGrey) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AirCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = IceWhite,
                            unfocusedTextColor = IceWhite,
                            focusedContainerColor = GlassSurface.copy(alpha = 0.8f),
                            unfocusedContainerColor = GlassSurface.copy(alpha = 0.55f),
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("places_search_input"),
                    )
                }

                // Category tabs
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlaceCategory.entries.forEach { cat ->
                            val sel = category == cat
                            val count = remember(cat, favorites) { PlacesCatalog.filter(cat, "", favorites).size }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (sel) AirCyan.copy(alpha = 0.24f) else GlassSurfaceHigh,
                                border = BorderStroke(1.dp, if (sel) AirCyan else GlassBorder),
                                modifier = Modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).clickable { category = cat },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                    Text("${UiCopy.t(lang, cat.labelEn, cat.labelBn)} ($count)", style = MaterialTheme.typography.labelLarge, color = if (sel) AirCyan else IceWhite)
                                }
                            }
                        }
                    }
                }

                // 2-Column Live Animated Place Cards
                filtered.chunked(2).forEach { pair ->
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { place ->
                                val isActive = settings.environment == place.env
                                val isFav = place.env.key in favorites
                                val accent = Color(place.accentHex)
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = VoidBlack.copy(alpha = 0.78f),
                                    border = BorderStroke(if (isActive) 2.dp else 1.dp, if (isActive) EmeraldLive else accent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable { previewPlace = place }
                                        .testTag("place_card_${place.env.key}"),
                                ) {
                                    Column {
                                        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f)) {
                                            AnimatedPlaceRenderer(
                                                environment = place.env,
                                                headPose = headPose,
                                                lightingMode = settings.placeLightingMode,
                                                brightness = settings.placeBrightness,
                                                quality = GraphicsQuality.LOW,
                                                animationScale = settings.animationIntensity,
                                            )
                                            Box(
                                                modifier = Modifier.fillMaxSize().background(
                                                    Brush.verticalGradient(listOf(Color.Transparent, VoidBlack.copy(alpha = 0.72f))),
                                                ),
                                            )
                                            IconButton(
                                                onClick = { onToggleFavorite(place.env) },
                                                modifier = Modifier.align(Alignment.TopEnd),
                                            ) {
                                                Icon(
                                                    imageVector = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                    contentDescription = "Favorite",
                                                    tint = if (isFav) CoralAlert else IceWhite,
                                                )
                                            }
                                            if (isActive) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = EmeraldLive.copy(alpha = 0.88f),
                                                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                                                ) {
                                                    Text(
                                                        UiCopy.t(lang, "ACTIVE", "সক্রিয়"),
                                                        fontFamily = SpatialMonoFamily,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = VoidBlack,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(place.title(lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(place.features(lang), style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Spacer(Modifier.height(4.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Button(
                                                    onClick = { onSelectPlace(place.env) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier.weight(1f).height(38.dp),
                                                ) {
                                                    Text(UiCopy.t(lang, "Set Home", "হোম"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                                }
                                                OutlinedButton(
                                                    onClick = { onEnterImmersive(place.env) },
                                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(38.dp),
                                                ) {
                                                    Icon(Icons.Filled.Fullscreen, contentDescription = "Immersive", tint = IceWhite, modifier = Modifier.size(16.dp))
                                                }
                                            }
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

        // Fullscreen Preview Modal Overlay
        val pv = previewPlace
        if (pv != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidBlack.copy(alpha = 0.85f))
                    .clickable { previewPlace = null },
                contentAlignment = Alignment.Center,
            ) {
                VrGlassCard(
                    borderColor = Color(pv.accentHex),
                    modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 600.dp),
                ) {
                    Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp))) {
                        AnimatedPlaceRenderer(
                            environment = pv.env,
                            headPose = headPose,
                            lightingMode = settings.placeLightingMode,
                            brightness = settings.placeBrightness,
                            quality = settings.graphicsQuality,
                            animationScale = settings.animationIntensity,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(pv.title(lang), fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                    Text(pv.subtitle(lang), style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                    Text(pv.features(lang), style = MaterialTheme.typography.labelMedium, color = Color(pv.accentHex))
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onSelectPlace(pv.env); previewPlace = null },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(pv.accentHex), contentColor = VoidBlack),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(UiCopy.t(lang, "Set Home", "হোম করুন"), fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onEnterImmersive(pv.env); previewPlace = null },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(UiCopy.t(lang, "Enter VR", "VR-এ ঢুকুন"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pure unobstructed 360° animated Place view with tap-to-toggle floating controls.
 */
@Composable
fun ImmersivePlaceScreen(
    settings: VrSettings,
    headPose: HeadPose,
    onExitHome: () -> Unit,
    onNextPlace: () -> Unit,
    onSetLighting: (PlaceLightingMode) -> Unit,
    onSetAmbientVolume: (Float) -> Unit,
) {
    BackHandler(onBack = onExitHome)
    val lang = LocalLanguage.current
    val place = remember(settings.environment) { PlacesCatalog.byEnv(settings.environment) }
    var showHud by remember { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize().clickable { showHud = !showHud }) {
        AnimatedVisibility(
            visible = showHud,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
        ) {
            VrGlassCard(borderColor = Color(place.accentHex).copy(alpha = 0.65f), backgroundAlpha = 0.72f) {
                Text(place.title(lang), fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = IceWhite)
                Text(place.features(lang), style = MaterialTheme.typography.labelSmall, color = Color(place.accentHex))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlaceLightingMode.entries.forEach { mode ->
                        val sel = settings.placeLightingMode == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) AirCyan.copy(alpha = 0.25f) else GlassSurfaceHigh,
                            border = BorderStroke(1.dp, if (sel) AirCyan else GlassBorder),
                            modifier = Modifier.height(36.dp).clip(RoundedCornerShape(10.dp)).clickable { onSetLighting(mode) },
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                Text(UiCopy.t(lang, mode.labelEn, mode.labelBn), style = MaterialTheme.typography.labelSmall, color = if (sel) AirCyan else IceWhite)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Slider(value = settings.ambientVolume, onValueChange = onSetAmbientVolume, valueRange = 0f..1f, colors = SliderDefaults.colors(thumbColor = EmeraldLive, activeTrackColor = EmeraldLive))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onNextPlace, modifier = Modifier.weight(1f).height(44.dp)) {
                        Text(UiCopy.t(lang, "Next Place", "পরের পরিবেশ"), color = IceWhite)
                    }
                    Button(onClick = onExitHome, colors = ButtonDefaults.buttonColors(containerColor = AirCyan, contentColor = VoidBlack), modifier = Modifier.weight(1f).height(44.dp)) {
                        Text(UiCopy.t(lang, "Exit to Home", "হোমে ফিরুন"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
