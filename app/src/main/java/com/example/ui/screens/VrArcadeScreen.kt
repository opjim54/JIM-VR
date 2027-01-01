package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.ArcadeDifficulty
import com.example.core.GameCategory
import com.example.core.LocalLanguage
import com.example.core.UiCopy
import com.example.core.VrGameCatalog
import com.example.core.VrGameInfo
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
import com.example.ui.theme.SpatialDisplayFamily
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

@Composable
fun VrArcadeScreen(
    settings: VrSettings,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onPlayGame: (VrGameInfo) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenMissions: () -> Unit,
    onSetDifficulty: (ArcadeDifficulty) -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val lang = LocalLanguage.current
    val isBn = lang == AppLanguage.BN
    var selectedCategory by remember { mutableStateOf(GameCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }

    val favorites = remember(settings.favoriteGameIdsCsv) {
        settings.favoriteGameIdsCsv.split(',').filter { it.isNotBlank() }.toSet()
    }
    val recentGames = remember(settings.recentGamesCsv) {
        settings.recentGamesCsv.split(',').filter { it.isNotBlank() }.map { VrGameCatalog.byId(it) }.distinctBy { it.id }.take(8)
    }
    val bestScores = remember(settings.gameBestScoresCsv, settings.kopaBestScore) {
        val map = mutableMapOf<String, Int>("kopa" to settings.kopaBestScore)
        settings.gameBestScoresCsv.split(',').forEach { entry ->
            val parts = entry.split(':')
            if (parts.size == 2) {
                parts[1].toIntOrNull()?.let { map[parts[0]] = it }
            }
        }
        map
    }
    val historyEntries = remember(settings.gameHistoryCsv) {
        settings.gameHistoryCsv.split('|').filter { it.isNotBlank() }.take(20)
    }

    val filteredGames = remember(selectedCategory, searchQuery, favorites) {
        VrGameCatalog.filter(selectedCategory, searchQuery, favorites)
    }
    val level = (settings.xpPoints / 250) + 1

    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            containerColor = Color(0xFF101829),
            title = { Text(UiCopy.t(lang, "Recent Game History", "খেলার ইতিহাস"), color = IceWhite) },
            text = {
                if (historyEntries.isEmpty()) {
                    Text(UiCopy.t(lang, "No sessions recorded yet.", "এখনও কোনো গেম খেলা হয়নি।"), color = MistGrey)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        historyEntries.forEach { entry ->
                            val p = entry.split(':')
                            val g = VrGameCatalog.byId(p.getOrElse(0) { "kopa" })
                            val sc = p.getOrElse(1) { "0" }
                            Text("• ${g.title(lang)} — $sc pts", color = IceWhite, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistory = false }) {
                    Text(UiCopy.t(lang, "Close", "বন্ধ করুন"), color = AirCyan)
                }
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 780.dp)) {
            VrTopBar(
                title = if (isBn) "VR আর্কেড (${VrGameCatalog.count} গেম)" else "VR Arcade (${VrGameCatalog.count} Games)",
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Hero Stats & XP Card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.45f)),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(AirCyan.copy(alpha = 0.22f), AuroraViolet.copy(alpha = 0.24f), VoidBlack.copy(alpha = 0.85f)),
                                ),
                            )
                            .clickable { onOpenMissions() }
                            .testTag("arcade_missions_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "${VrGameCatalog.count}টি খেলার উপযোগী VR গেম" else "${VrGameCatalog.count} Built-In Playable VR Games",
                                    fontFamily = SpatialDisplayFamily,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = IceWhite,
                                )
                                Text(
                                    text = if (isBn) "লেভেল $level • ${settings.xpPoints} XP • ${settings.totalGamesPlayed} সেশন"
                                    else "Level $level • ${settings.xpPoints} XP • ${settings.totalGamesPlayed} sessions",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AirCyan,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { showHistory = true }) {
                                    Icon(Icons.Filled.History, contentDescription = "History", tint = IceWhite)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = SunriseGold.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, SunriseGold),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = SunriseGold, modifier = Modifier.size(16.dp))
                                        Text(UiCopy.t(lang, "Missions", "মিশন"), style = MaterialTheme.typography.labelLarge, color = SunriseGold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Difficulty selector strip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(UiCopy.t(lang, "Difficulty:", "কঠিনতা:"), style = MaterialTheme.typography.labelMedium, color = MistGrey)
                        ArcadeDifficulty.entries.forEach { d ->
                            val selected = settings.arcadeDifficulty == d
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) AirCyan.copy(alpha = 0.24f) else GlassSurfaceHigh,
                                border = BorderStroke(1.dp, if (selected) AirCyan else GlassBorder),
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onSetDifficulty(d) },
                            ) {
                                Text(
                                    text = if (isBn) d.labelBn else d.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) AirCyan else IceWhite,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                // Recently Played horizontal strip
                if (recentGames.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = UiCopy.t(lang, "Featured & Recent", "জনপ্রিয় ও সাম্প্রতিক"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = IceWhite,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                recentGames.forEach { g ->
                                    val accent = Color(g.accentHex)
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = accent.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .width(156.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onPlayGame(g) },
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(g.title(lang), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(g.tag(lang), fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = accent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Search bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = AirCyan) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear", tint = MistGrey)
                                }
                            }
                        },
                        placeholder = {
                            Text(
                                if (isBn) "গেম খুঁজুন (Bowling, Chess, Rhythm...)" else "Search ${VrGameCatalog.count} games (Bowling, Chess, Rhythm...)",
                                color = MistGrey,
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AirCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = IceWhite,
                            unfocusedTextColor = IceWhite,
                            focusedContainerColor = GlassSurface.copy(alpha = 0.8f),
                            unfocusedContainerColor = GlassSurface.copy(alpha = 0.55f),
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("arcade_search_input"),
                    )
                }

                // Category filter chips
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GameCategory.entries.forEach { cat ->
                            val selected = selectedCategory == cat
                            val count = remember(cat, favorites) { VrGameCatalog.filter(cat, "", favorites).size }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) AirCyan.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                border = BorderStroke(1.dp, if (selected) AirCyan else GlassBorder),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("arcade_cat_${cat.name.lowercase()}")
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedCategory = cat },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                    Text(
                                        text = "${if (isBn) cat.labelBn else cat.labelEn} ($count)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) AirCyan else IceWhite,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredGames.isEmpty()) {
                    item {
                        VrGlassCard(borderColor = GlassBorder) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = MistGrey, modifier = Modifier.size(36.dp))
                                Text(UiCopy.t(lang, "No matching games found.", "কোনো গেম পাওয়া যায়নি।"), style = MaterialTheme.typography.bodyLarge, color = MistGrey)
                            }
                        }
                    }
                } else {
                    filteredGames.chunked(2).forEach { pair ->
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                pair.forEach { game ->
                                    ArcadeGameCard(
                                        game = game,
                                        lang = lang,
                                        isFavorite = game.id in favorites,
                                        bestScore = bestScores[game.id] ?: 0,
                                        onPlay = { onPlayGame(game) },
                                        onToggleFav = { onToggleFavorite(game.id) },
                                        modifier = Modifier.weight(1f),
                                    )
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

@Composable
private fun ArcadeGameCard(
    game: VrGameInfo,
    lang: AppLanguage,
    isFavorite: Boolean,
    bestScore: Int,
    onPlay: () -> Unit,
    onToggleFav: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = Color(game.accentHex)
    val secondary = Color(game.secondaryHex)
    val icon: ImageVector = when (game.category) {
        GameCategory.RHYTHM -> Icons.Filled.MusicNote
        GameCategory.ACTION -> Icons.Filled.CenterFocusStrong
        GameCategory.SPORTS -> Icons.Filled.SportsScore
        GameCategory.ADVENTURE -> Icons.Filled.Terrain
        GameCategory.PUZZLE -> Icons.Filled.Extension
        GameCategory.CREATIVE -> Icons.Filled.Brush
        else -> Icons.Filled.SportsEsports
    }

    VrGlassCard(
        onClick = onPlay,
        borderColor = accent.copy(alpha = 0.45f),
        backgroundAlpha = 0.78f,
        modifier = modifier.testTag("game_card_${game.id}"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Stylized preview banner with geometric depth glow
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), secondary.copy(alpha = 0.22f), VoidBlack.copy(alpha = 0.65f)))),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(accent.copy(alpha = 0.25f), radius = 32f, center = Offset(size.width * 0.85f, size.height * 0.2f))
                    drawLine(accent.copy(alpha = 0.35f), Offset(0f, size.height * 0.82f), Offset(size.width, size.height * 0.30f), strokeWidth = 2f)
                }
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(24.dp))
                IconButton(onClick = onToggleFav, modifier = Modifier.align(Alignment.CenterEnd).testTag("fav_${game.id}")) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) CoralAlert else IceWhite.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Text(
                text = game.title(lang),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = IceWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = game.howTo(lang),
                style = MaterialTheme.typography.bodySmall,
                color = MistGrey,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = accent.copy(alpha = 0.16f)) {
                    Text(
                        text = game.tag(lang),
                        fontFamily = SpatialMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                if (bestScore > 0) {
                    Text("★ $bestScore", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = EmeraldLive)
                } else {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
