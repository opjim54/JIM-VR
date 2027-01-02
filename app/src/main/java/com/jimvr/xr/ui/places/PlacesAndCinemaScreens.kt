package com.jimvr.xr.ui.places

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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jimvr.core.places.EnvLightingMode
import com.jimvr.core.places.PlaceCategory
import com.jimvr.core.places.PlacesCatalog
import com.jimvr.xr.R
import com.jimvr.xr.data.AppLang
import com.jimvr.xr.data.AudioRoomPreset
import com.jimvr.xr.data.CinemaProjectionMode
import com.jimvr.xr.data.CinemaTheaterStyle
import com.jimvr.xr.data.JimVrSettings
import com.jimvr.xr.ui.theme.AssetPreviewImage
import com.jimvr.xr.ui.theme.JimVrColors
import com.jimvr.xr.ui.theme.ScreenHeaderWithHelp
import com.jimvr.xr.ui.theme.SpatialGlassCard

/**
 * Photorealistic Places Library (26 Worlds across Natural / Luxury / Atmospheric).
 * Uses async static 512x256 real photographic thumbnails — ZERO multi-canvas animation jank!
 */
@Composable
fun PlacesLibraryScreen(
    settings: JimVrSettings,
    onSelectAndEnterPlace: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSetDefaultHome: (String) -> Unit,
    onUpdateSettings: ((JimVrSettings) -> JimVrSettings) -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    var selectedCategory by remember { mutableStateOf<PlaceCategory?>(null) }
    val filtered = remember(selectedCategory) {
        if (selectedCategory == null) PlacesCatalog.all else PlacesCatalog.byCategory(selectedCategory!!)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.places_title),
                subtitle = stringResource(R.string.places_subtitle),
                onOpenManualContext = onOpenManualContext
            )
        }

        // Category filter pills
        item(key = "cats") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChipPill(stringResource(R.string.places_cat_all), selectedCategory == null) { selectedCategory = null }
                FilterChipPill(stringResource(R.string.places_cat_natural), selectedCategory == PlaceCategory.NATURAL) { selectedCategory = PlaceCategory.NATURAL }
                FilterChipPill(stringResource(R.string.places_cat_luxury), selectedCategory == PlaceCategory.LUXURY) { selectedCategory = PlaceCategory.LUXURY }
                FilterChipPill(stringResource(R.string.places_cat_atmospheric), selectedCategory == PlaceCategory.ATMOSPHERIC) { selectedCategory = PlaceCategory.ATMOSPHERIC }
            }
        }

        // Lighting & Ambience Controls Card
        item(key = "controls") {
            SpatialGlassCard {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        EnvLightingMode.DAY to R.string.places_lighting_day,
                        EnvLightingMode.SUNSET to R.string.places_lighting_sunset,
                        EnvLightingMode.NIGHT to R.string.places_lighting_night,
                        EnvLightingMode.AUTO_TIME to R.string.places_lighting_auto
                    ).forEach { (mode, res) ->
                        FilterChipPill(stringResource(res), settings.envLightingMode == mode) {
                            onUpdateSettings { s ->
                                val nextPlace = if (mode == EnvLightingMode.AUTO_TIME) {
                                    PlacesCatalog.recommendedForHour(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)).id
                                } else s.activePlaceId
                                s.copy(envLightingMode = mode, activePlaceId = nextPlace)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("${stringResource(R.string.places_ambience_volume)}: ${(settings.ambienceVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextSecondary)
                Slider(
                    value = settings.ambienceVolume,
                    onValueChange = { v -> onUpdateSettings { it.copy(ambienceVolume = v) } },
                    valueRange = 0f..1f
                )
            }
        }

        // 26 Photorealistic Place Cards
        items(filtered, key = { it.id }) { place ->
            val isActive = place.id == settings.activePlaceId
            val isFav = place.id in settings.favoritePlaceIds
            val isHome = place.id == settings.defaultHomePlaceId

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(174.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        width = if (isActive) 2.dp else 1.dp,
                        color = if (isActive) JimVrColors.OpticCyan else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .clickable { onSelectAndEnterPlace(place.id) }
            ) {
                AssetPreviewImage(place.thumbnailAsset, place.nameEn, modifier = Modifier.fillMaxSize())
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33070B12), Color(0xBB070B12), Color(0xF2070B12)))))

                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { onSetDefaultHome(place.id) },
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xAA0D1526))
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = stringResource(R.string.places_set_home), tint = if (isHome) JimVrColors.CinemaAmber else Color.White, modifier = Modifier.size(17.dp))
                    }
                    IconButton(
                        onClick = { onToggleFavorite(place.id) },
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xAA0D1526))
                    ) {
                        Icon(if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = "Favorite", tint = if (isFav) Color(0xFFF43F5E) else Color.White, modifier = Modifier.size(17.dp))
                    }
                }

                Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp)) {
                    Text(place.category.name, style = MaterialTheme.typography.labelSmall, color = Color(place.ambientTintHex))
                    Text(if (isBn) place.nameBn else place.nameEn, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(if (isBn) place.subtitleBn else place.subtitleEn, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("360° HD · ${place.animationType.name.replace('_', ' ')}", style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(JimVrColors.OpticCyan)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(stringResource(R.string.places_enter), color = Color(0xFF04131E), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Premium JIM-VR Cinema Theater Configuration & Launch Screen.
 */
@Composable
fun CinemaTheaterScreen(
    settings: JimVrSettings,
    selectedVideoUri: String?,
    selectedSubtitleLabel: String?,
    onPickLocalVideo: () -> Unit,
    onPickSubtitle: () -> Unit,
    onLaunchCinemaVr: (String?) -> Unit,
    onUpdateSettings: ((JimVrSettings) -> JimVrSettings) -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    var streamUrl by remember { mutableStateOf("") }
    var playbackSpeed by remember { mutableStateOf(1.0f) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.cinema_title),
                subtitle = stringResource(R.string.cinema_subtitle),
                onOpenManualContext = onOpenManualContext
            )
        }

        // Photorealistic Luxury Cinema Hall Hero Preview
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, JimVrColors.CinemaAmber.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            ) {
                AssetPreviewImage("previews/luxury_cinema.jpg", "Luxury Cinema", modifier = Modifier.fillMaxSize())
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x44070B12), Color(0xE8070B12)))))
                Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    Text(
                        text = if (selectedVideoUri != null) (if (isBn) "ভিডিও প্রস্তুত" else "Media Loaded Ready") else (if (isBn) "লোকাল ভিডিও বা স্ট্রিম বাছুন" else "Select Local Video or Stream"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    if (selectedSubtitleLabel != null) {
                        Text("Subtitles: $selectedSubtitleLabel", style = MaterialTheme.typography.labelSmall, color = JimVrColors.CinemaAmber)
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onLaunchCinemaVr(streamUrl.takeIf { it.isNotBlank() } ?: selectedVideoUri) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = JimVrColors.CinemaAmber, contentColor = Color(0xFF1A0F00))
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cinema_launch_theater), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Media Source Picker
        item {
            SpatialGlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onPickLocalVideo, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cinema_pick_local), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = onPickSubtitle, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Subtitles, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cinema_pick_subtitle), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = streamUrl,
                    onValueChange = { streamUrl = it },
                    placeholder = { Text(stringResource(R.string.cinema_web_url_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Theater Style & 2D / 3D / 180 / 360 Projection Pills
        item {
            SpatialGlassCard {
                Text(if (isBn) "থিয়েটার স্টাইল" else "Theater Style", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipPill(stringResource(R.string.cinema_style_luxury), settings.cinemaStyle == CinemaTheaterStyle.LUXURY_HALL) {
                        onUpdateSettings { it.copy(cinemaStyle = CinemaTheaterStyle.LUXURY_HALL) }
                    }
                    FilterChipPill(stringResource(R.string.cinema_style_curved), settings.cinemaStyle == CinemaTheaterStyle.CURVED_GIANT) {
                        onUpdateSettings { it.copy(cinemaStyle = CinemaTheaterStyle.CURVED_GIANT) }
                    }
                    FilterChipPill(stringResource(R.string.cinema_style_private), settings.cinemaStyle == CinemaTheaterStyle.PRIVATE_DARK) {
                        onUpdateSettings { it.copy(cinemaStyle = CinemaTheaterStyle.PRIVATE_DARK) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(if (isBn) "ভিডিও প্রজেকশন (২ডি / ৩ডি / ১৮০° / ৩৬০°)" else "Video Format (2D / 3D / 180° / 360°)", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CinemaProjectionMode.entries.forEach { proj ->
                        FilterChipPill(proj.name.replace('_', ' '), settings.cinemaProjection == proj) {
                            onUpdateSettings { it.copy(cinemaProjection = proj) }
                        }
                    }
                }
            }
        }

        // Screen Geometry, Lighting & Spatial Acoustics Sliders
        item {
            SpatialGlassCard {
                CinemaSlider("${stringResource(R.string.cinema_screen_size)}: ${(settings.cinemaScreenSize * 100).toInt()}%", settings.cinemaScreenSize, 0.6f..1.8f) { v ->
                    onUpdateSettings { it.copy(cinemaScreenSize = v) }
                }
                CinemaSlider("${stringResource(R.string.cinema_screen_distance)}: ${"%.1f".format(settings.cinemaDistance)}m", settings.cinemaDistance, 1.8f..6.0f) { v ->
                    onUpdateSettings { it.copy(cinemaDistance = v) }
                }
                CinemaSlider("${stringResource(R.string.cinema_screen_curvature)}: ${(settings.cinemaCurvature * 100).toInt()}%", settings.cinemaCurvature, 0f..0.7f) { v ->
                    onUpdateSettings { it.copy(cinemaCurvature = v) }
                }
                CinemaSlider("${stringResource(R.string.cinema_theater_lighting)}: ${(settings.cinemaDimming * 100).toInt()}%", settings.cinemaDimming, 0.1f..1.0f) { v ->
                    onUpdateSettings { it.copy(cinemaDimming = v) }
                }
                CinemaSlider("${stringResource(R.string.cinema_playback_speed)}: ${"%.2f".format(playbackSpeed)}x", playbackSpeed, 0.5f..2.0f) { v ->
                    playbackSpeed = v
                }
                Spacer(Modifier.height(8.dp))
                Text(if (isBn) "থিয়েটার অ্যাকোস্টিকস" else "Cinema Room Acoustics", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioRoomPreset.entries.forEach { preset ->
                        FilterChipPill(preset.name.replace('_', ' '), settings.audioRoomPreset == preset) {
                            onUpdateSettings { it.copy(audioRoomPreset = preset) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CinemaSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextSecondary)
    Slider(value = value, onValueChange = onChange, valueRange = range)
}

@Composable
fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) JimVrColors.OpticCyan else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (selected) JimVrColors.OpticCyan else Color.White.copy(alpha = 0.15f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF04131E) else JimVrColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
