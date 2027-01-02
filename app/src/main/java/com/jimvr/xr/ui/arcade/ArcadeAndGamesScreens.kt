package com.jimvr.xr.ui.arcade

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.os.Environment
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jimvr.core.arcade.ArcadeCatalog
import com.jimvr.core.arcade.ArcadeCategory
import com.jimvr.core.arcade.ArcadeGameSpec
import com.jimvr.core.arcade.ArcheryMath
import com.jimvr.core.arcade.BowlingScoreEngine
import com.jimvr.core.arcade.ChessCore
import com.jimvr.core.arcade.FallingBlocksEngine
import com.jimvr.core.arcade.GameDifficulty
import com.jimvr.xr.R
import com.jimvr.xr.audio.SpatialSfx
import com.jimvr.xr.data.AppLang
import com.jimvr.xr.data.GameHistoryRecord
import com.jimvr.xr.data.JimVrSettings
import com.jimvr.xr.ui.places.FilterChipPill
import com.jimvr.xr.ui.theme.JimVrColors
import com.jimvr.xr.ui.theme.ScreenHeaderWithHelp
import com.jimvr.xr.ui.theme.SpatialGlassCard
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Complete JIM-VR Arcade Hub + Embedded Playable Arena for ALL 16 Distinct Games.
 */
@Composable
fun ArcadeHubScreen(
    settings: JimVrSettings,
    activeGameId: String?,
    bestScores: Map<String, Int>,
    achievements: Set<String>,
    history: List<GameHistoryRecord>,
    onSelectGame: (String?) -> Unit,
    onToggleFavoriteGame: (String) -> Unit,
    onRecordScore: (gameId: String, score: Int, difficulty: GameDifficulty) -> Unit,
    onPlaySfx: (SpatialSfx) -> Unit,
    onOpenManualContext: () -> Unit
) {
    val isBn = settings.language == AppLang.BN
    var difficulty by remember { mutableStateOf(GameDifficulty.NORMAL) }

    if (activeGameId != null) {
        val spec = ArcadeCatalog.findById(activeGameId)
        PlayableGameArena(
            spec = spec,
            isBn = isBn,
            difficulty = difficulty,
            bestScore = bestScores[spec.id] ?: 0,
            onChangeDifficulty = { difficulty = it },
            onScoreFinished = { score -> onRecordScore(spec.id, score, difficulty) },
            onPlaySfx = onPlaySfx,
            onBack = { onSelectGame(null) }
        )
        return
    }

    var selectedCat by remember { mutableStateOf<ArcadeCategory?>(null) }
    var search by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }

    val filtered = remember(selectedCat, search) {
        ArcadeCatalog.all.filter { g ->
            (selectedCat == null || g.category == selectedCat) &&
                (search.isBlank() || g.titleEn.contains(search, true) || g.titleBn.contains(search, true) || g.summaryEn.contains(search, true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            ScreenHeaderWithHelp(
                title = stringResource(R.string.arcade_title),
                subtitle = stringResource(R.string.arcade_subtitle),
                onOpenManualContext = onOpenManualContext
            )
        }

        // XP, Achievements & History Summary Bar
        item(key = "stats") {
            SpatialGlassCard(accentBorder = JimVrColors.CinemaAmber) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(stringResource(R.string.home_level_xp, settings.level, settings.xpTotal), style = MaterialTheme.typography.titleMedium, color = JimVrColors.CinemaAmber)
                        Text("${stringResource(R.string.arcade_achievements)}: ${achievements.size}/8 · ${stringResource(R.string.arcade_history)}: ${history.size}", style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextSecondary)
                    }
                    OutlinedButton(onClick = { showHistory = !showHistory }, shape = RoundedCornerShape(12.dp)) {
                        Icon(if (showHistory) Icons.Rounded.EmojiEvents else Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showHistory) (if (isBn) "গেম তালিকা" else "Games") else stringResource(R.string.arcade_history), fontSize = 11.sp)
                    }
                }
            }
        }

        if (showHistory) {
            item(key = "ach_list") {
                SpatialGlassCard {
                    Text(stringResource(R.string.arcade_achievements), style = MaterialTheme.typography.titleMedium, color = JimVrColors.OpticCyan)
                    Spacer(Modifier.height(6.dp))
                    val allAch = listOf(
                        "first_game" to (if (isBn) "প্রথম ম্যাচ সম্পন্ন" else "First Match Completed"),
                        "score_500" to (if (isBn) "৫০০+ স্কোর অর্জন" else "500+ Single-Game Score"),
                        "katana_master" to (if (isBn) "কোপা কাতানা স্লাইসার" else "Kopa Katana Slicer"),
                        "chess_thinker" to (if (isBn) "গ্র্যান্ডমাস্টার চাল" else "Grandmaster Chess Match"),
                        "air_artist" to (if (isBn) "এয়ার ড্র শিল্পী" else "Air Draw 3D Artist"),
                        "multi_genre" to (if (isBn) "মাল্টি-জেনার এক্সপ্লোরার" else "Multi-Genre Explorer (3+ games)")
                    )
                    allAch.forEach { (id, label) ->
                        val ok = id in achievements
                        Text(
                            text = "${if (ok) "★" else "☆"}  $label",
                            color = if (ok) JimVrColors.CinemaAmber else JimVrColors.TextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
            if (history.isEmpty()) {
                item { SpatialGlassCard { Text(if (isBn) "কোনো গেম ইতিহাস নেই—যেকোনো গেম খেলুন!" else "No match history yet — launch any game below!", color = JimVrColors.TextSecondary) } }
            } else {
                items(history, key = { it.id }) { h ->
                    val g = ArcadeCatalog.findById(h.gameId)
                    SpatialGlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (isBn) g.titleBn else g.titleEn, color = JimVrColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                            Text("${h.score} pts · ${h.difficulty}", color = JimVrColors.OpticCyan, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else {
            // Search & Difficulty bar
            item(key = "search_diff") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(if (isBn) "১৬টি গেম খুঁজুন…" else "Search all 16 playable VR games…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = JimVrColors.OpticCyan) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameDifficulty.entries.forEach { d ->
                            FilterChipPill(if (isBn) d.labelBn else d.labelEn, difficulty == d) { difficulty = d }
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChipPill(if (isBn) "সব (১৬)" else "All (16)", selectedCat == null) { selectedCat = null }
                        ArcadeCategory.entries.forEach { cat ->
                            FilterChipPill(if (isBn) cat.labelBn else cat.labelEn, selectedCat == cat) { selectedCat = cat }
                        }
                    }
                }
            }

            items(filtered, key = { it.id }) { game ->
                val isFav = game.id in settings.favoriteGameIds
                val best = bestScores[game.id] ?: 0
                SpatialGlassCard(
                    accentBorder = Color(game.accentHex),
                    onClick = { onPlaySfx(SpatialSfx.WINDOW_OPEN); onSelectGame(game.id) }
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isBn) game.category.labelBn else game.category.labelEn, style = MaterialTheme.typography.labelSmall, color = Color(game.accentHex))
                            Text(if (isBn) game.titleBn else game.titleEn, style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
                            Text(if (isBn) game.summaryBn else game.summaryEn, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onToggleFavoriteGame(game.id) }) {
                            Icon(if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = "Favorite", tint = if (isFav) Color(0xFFF43F5E) else JimVrColors.TextMuted)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${stringResource(R.string.arcade_best_score, best)} · +${game.xpReward} XP", style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted)
                        Button(
                            onClick = { onPlaySfx(SpatialSfx.WINDOW_OPEN); onSelectGame(game.id) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(game.accentHex), contentColor = Color(0xFF04131E))
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.action_play), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared Playable Game Shell with Top HUD (Back, Title, Difficulty, Pause, Restart) + Tutorial Strip
 * hosting each of the 16 bespoke interactive games cleanly.
 */
@Composable
private fun PlayableGameArena(
    spec: ArcadeGameSpec,
    isBn: Boolean,
    difficulty: GameDifficulty,
    bestScore: Int,
    onChangeDifficulty: (GameDifficulty) -> Unit,
    onScoreFinished: (Int) -> Unit,
    onPlaySfx: (SpatialSfx) -> Unit,
    onBack: () -> Unit
) {
    var paused by remember { mutableStateOf(false) }
    var restartSignal by remember { mutableIntStateOf(0) }
    var liveScore by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header bar
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f))) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column {
                    Text(if (isBn) spec.titleBn else spec.titleEn, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Score: $liveScore · Best: ${maxOf(bestScore, liveScore)}", style = MaterialTheme.typography.labelSmall, color = Color(spec.accentHex))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = { paused = !paused }, modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f))) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White)
                }
                IconButton(onClick = { paused = false; liveScore = 0; restartSignal++ }, modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f))) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Restart", tint = JimVrColors.OpticCyan)
                }
            }
        }

        // Concise Tutorial & Difficulty Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isBn) spec.tutorialBn else spec.tutorialEn,
                style = MaterialTheme.typography.bodyMedium,
                color = JimVrColors.TextSecondary,
                modifier = Modifier.weight(1f),
                maxLines = 2
            )
            Spacer(Modifier.width(8.dp))
            FilterChipPill(if (isBn) difficulty.labelBn else difficulty.labelEn, true) {
                val vals = GameDifficulty.entries
                onChangeDifficulty(vals[(vals.indexOf(difficulty) + 1) % vals.size])
            }
        }

        // Actual interactive game canvas / logic for all 16 distinct games
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF070C17))
                .border(1.dp, Color(spec.accentHex).copy(alpha = 0.45f), RoundedCornerShape(22.dp))
        ) {
            val reportScore: (Int, Boolean) -> Unit = { s, ended ->
                liveScore = s
                if (ended) onScoreFinished(s)
            }
            when (spec.id) {
                "kopa_katana" -> KopaKatanaGame(paused, restartSignal, difficulty, reportScore, onPlaySfx)
                "rhythm_prism" -> RhythmPrismGame(paused, restartSignal, difficulty, reportScore, onPlaySfx)
                "archery_wind" -> AlpineArcheryGame(paused, restartSignal, difficulty, reportScore, onPlaySfx)
                "bowling_strike" -> SpatialBowlingGame(paused, restartSignal, difficulty, reportScore, onPlaySfx)
                "mini_golf" -> SkylineMiniGolfGame(paused, restartSignal, difficulty, reportScore, onPlaySfx)
                "table_tennis" -> TableTennisGame(paused, restartSignal, difficulty, reportScore, onPlaySfx)
                "star_defender" -> OrbitalDefenderGame(paused, restartSignal, difficulty, reportScore, onPlaySfx)
                "canyon_wingsuit" -> CanyonFlightGame(paused, restartSignal, difficulty, reportScore, onPlaySfx)
                "spatial_chess" -> GrandmasterChessGame(restartSignal, isBn, reportScore, onPlaySfx)
                "block_stacker" -> PrismBlocksGame(paused, restartSignal, difficulty, isBn, reportScore, onPlaySfx)
                "brick_breaker" -> PrismBreakerGame(paused, restartSignal, difficulty, reportScore, onPlaySfx)
                "memory_constellation" -> StarMemoryGame(restartSignal, isBn, reportScore, onPlaySfx)
                "pulse_dodge" -> CardioPulseGame(paused, restartSignal, difficulty, reportScore, onPlaySfx)
                "temple_maze" -> LabyrinthEscapeGame(restartSignal, isBn, reportScore, onPlaySfx)
                "river_fishing" -> CalmRiverFishingGame(paused, restartSignal, isBn, reportScore, onPlaySfx)
                else -> AirDraw3DStudioGame(restartSignal, isBn, reportScore, onPlaySfx)
            }

            if (paused) {
                Box(modifier = Modifier.fillMaxSize().background(Color(0xBB070B12)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (isBn) "বিরতি" else "PAUSED", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Button(onClick = { paused = false }) { Text(stringResource(R.string.action_resume)) }
                    }
                }
            }
        }
    }
}

// =====================================================================
//  1. Kopa Katana (Action Slicing with Bombs & Katana Trail)
// =====================================================================
private data class KatanaOrb(val id: Int, var x: Float, var y: Float, var vx: Float, var vy: Float, val isBomb: Boolean, val color: Color)

@Composable
private fun KopaKatanaGame(
    paused: Boolean,
    restart: Int,
    diff: GameDifficulty,
    onScore: (Int, Boolean) -> Unit,
    onSfx: (SpatialSfx) -> Unit
) {
    val orbs = remember(restart) { mutableStateListOf<KatanaOrb>() }
    val trail = remember(restart) { mutableStateListOf<Offset>() }
    var score by remember(restart) { mutableIntStateOf(0) }
    var combo by remember(restart) { mutableIntStateOf(1) }
    var lives by remember(restart) { mutableIntStateOf(3) }
    var gameOver by remember(restart) { mutableStateOf(false) }
    var tick by remember(restart) { mutableIntStateOf(0) }

    LaunchedEffect(paused, restart, gameOver) {
        var nextId = 1
        var spawnCounter = 0
        while (!paused && !gameOver) {
            delay(16L)
            tick++
            spawnCounter++
            val spawnRate = (42 / diff.speedMultiplier).toInt().coerceAtLeast(18)
            if (spawnCounter >= spawnRate) {
                spawnCounter = 0
                val isBomb = Random.nextFloat() < 0.22f
                val x = Random.nextFloat() * 0.72f + 0.14f
                orbs.add(
                    KatanaOrb(
                        id = nextId++,
                        x = x,
                        y = 1.05f,
                        vx = (0.5f - x) * Random.nextFloat() * 0.012f,
                        vy = -(0.025f + Random.nextFloat() * 0.010f) * diff.speedMultiplier,
                        isBomb = isBomb,
                        color = if (isBomb) Color(0xFFEF4444) else listOf(Color(0xFF38BDF8), Color(0xFFEC4899), Color(0xFFF59E0B), Color(0xFF10B981)).random()
                    )
                )
            }
            val iter = orbs.listIterator()
            while (iter.hasNext()) {
                val o = iter.next()
                o.x += o.vx; o.y += o.vy; o.vy += 0.00062f
                if (o.y > 1.15f) {
                    iter.remove()
                    if (!o.isBomb) {
                        combo = 1
                        lives--
                        if (lives <= 0) { gameOver = true; onScore(score, true) }
                    }
                }
            }
            if (trail.size > 14) trail.removeAt(0)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier.fillMaxSize().pointerInput(restart, paused, gameOver) {
                detectDragGestures(
                    onDragEnd = { trail.clear() },
                    onDrag = { change, _ ->
                        if (paused || gameOver) return@detectDragGestures
                        val p = change.position
                        trail.add(p)
                        val nx = p.x / size.width
                        val ny = p.y / size.height
                        val hit = orbs.firstOrNull { hypot(it.x - nx, it.y - ny) < 0.085f }
                        if (hit != null) {
                            orbs.remove(hit)
                            if (hit.isBomb) {
                                lives--
                                combo = 1
                                onSfx(SpatialSfx.ERROR_BUZZ)
                                if (lives <= 0) { gameOver = true; onScore(score, true) }
                            } else {
                                score += 25 * combo
                                combo = (combo + 1).coerceAtMost(8)
                                onScore(score, false)
                                onSfx(SpatialSfx.KATANA_SLICE)
                            }
                        }
                    }
                )
            }
        ) {
            val _t = tick
            drawRect(Brush.verticalGradient(listOf(Color(0xFF120B24), Color(0xFF07111F))))
            orbs.forEach { o ->
                val cx = o.x * size.width; val cy = o.y * size.height
                drawCircle(o.color.copy(alpha = 0.25f), radius = 38f, center = Offset(cx, cy))
                drawCircle(o.color, radius = 24f, center = Offset(cx, cy))
                if (o.isBomb) {
                    drawLine(Color.White, Offset(cx - 12f, cy - 12f), Offset(cx + 12f, cy + 12f), strokeWidth = 4f)
                    drawLine(Color.White, Offset(cx + 12f, cy - 12f), Offset(cx - 12f, cy + 12f), strokeWidth = 4f)
                }
            }
            if (trail.size >= 2) {
                for (i in 1 until trail.size) {
                    drawLine(Color(0xFF38BDF8), trail[i - 1], trail[i], strokeWidth = (i * 0.9f), cap = StrokeCap.Round)
                }
            }
        }
        GameHudCorner("Combo x$combo · ♥ $lives", gameOver, score)
    }
}

// =====================================================================
//  2. Rhythm Prism (4-Lane Beat Cube Timing)
// =====================================================================
private data class BeatNote(val lane: Int, var y: Float)

@Composable
private fun RhythmPrismGame(paused: Boolean, restart: Int, diff: GameDifficulty, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    val notes = remember(restart) { mutableStateListOf<BeatNote>() }
    var score by remember(restart) { mutableIntStateOf(0) }
    var streak by remember(restart) { mutableIntStateOf(0) }
    var misses by remember(restart) { mutableIntStateOf(0) }
    var gameOver by remember(restart) { mutableStateOf(false) }
    var tick by remember(restart) { mutableIntStateOf(0) }

    LaunchedEffect(paused, restart, gameOver) {
        var timer = 0
        while (!paused && !gameOver) {
            delay(16L)
            tick++
            timer++
            val beatTicks = (32 / diff.speedMultiplier).toInt().coerceAtLeast(14)
            if (timer >= beatTicks) {
                timer = 0
                notes.add(BeatNote(Random.nextInt(4), -0.05f))
            }
            val it = notes.listIterator()
            while (it.hasNext()) {
                val n = it.next()
                n.y += 0.011f * diff.speedMultiplier
                if (n.y > 1.02f) {
                    it.remove(); streak = 0; misses++
                    if (misses >= 8) { gameOver = true; onScore(score, true) }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize().pointerInput(restart, paused, gameOver) {
            detectTapGestures { pos ->
                if (paused || gameOver) return@detectTapGestures
                val lane = ((pos.x / size.width) * 4f).toInt().coerceIn(0, 3)
                val target = notes.firstOrNull { it.lane == lane && abs(it.y - 0.82f) < 0.13f }
                if (target != null) {
                    val perfect = abs(target.y - 0.82f) < 0.055f
                    notes.remove(target)
                    streak++
                    score += if (perfect) 100 else 50
                    onScore(score, false)
                    onSfx(if (perfect) SpatialSfx.GOAL_SCORE else SpatialSfx.PINCH_CONFIRM)
                } else {
                    streak = 0
                    onSfx(SpatialSfx.ERROR_BUZZ)
                }
            }
        }) {
            val _t = tick
            val laneW = size.width / 4f
            for (i in 0..3) {
                drawLine(Color.White.copy(alpha = 0.12f), Offset(i * laneW, 0f), Offset(i * laneW, size.height), 2f)
            }
            drawLine(JimVrColors.OpticCyan, Offset(0f, size.height * 0.82f), Offset(size.width, size.height * 0.82f), 5f)
            notes.forEach { n ->
                val c = if (n.lane < 2) JimVrColors.OpticCyan else JimVrColors.PrismIndigo
                drawRoundRect(
                    color = c,
                    topLeft = Offset(n.lane * laneW + 14f, n.y * size.height - 20f),
                    size = Size(laneW - 28f, 40f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
        }
        GameHudCorner("Streak $streak · Miss $misses/8", gameOver, score)
    }
}

// =====================================================================
//  3. Alpine Archery (10 Arrows + Live Wind + ArcheryMath)
// =====================================================================
@Composable
private fun AlpineArcheryGame(paused: Boolean, restart: Int, diff: GameDifficulty, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    var arrowsLeft by remember(restart) { mutableIntStateOf(10) }
    var score by remember(restart) { mutableIntStateOf(0) }
    var targetX by remember(restart) { mutableFloatStateOf(0.5f) }
    var wind by remember(restart) { mutableFloatStateOf(0.06f) }
    var drawPower by remember(restart) { mutableFloatStateOf(0f) }
    var aimX by remember(restart) { mutableFloatStateOf(0.5f) }
    var aimY by remember(restart) { mutableFloatStateOf(0.42f) }
    var lastHit by remember(restart) { mutableStateOf<Offset?>(null) }
    var lastPts by remember(restart) { mutableIntStateOf(0) }

    LaunchedEffect(paused, restart) {
        var t = 0f
        while (!paused) {
            delay(20L)
            t += 0.03f * diff.speedMultiplier
            targetX = 0.5f + sin(t) * 0.25f
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize().pointerInput(restart, paused) {
            detectDragGestures(
                onDragStart = { p -> aimX = p.x / size.width; aimY = p.y / size.height; drawPower = 0.2f },
                onDrag = { change, _ ->
                    aimX = (change.position.x / size.width).coerceIn(0.1f, 0.9f)
                    aimY = (change.position.y / size.height).coerceIn(0.15f, 0.78f)
                    drawPower = (drawPower + 0.03f).coerceAtMost(1f)
                },
                onDragEnd = {
                    if (arrowsLeft <= 0 || paused) return@detectDragGestures
                    val hitX = (aimX + wind * (1.2f - drawPower * 0.4f)).coerceIn(0.05f, 0.95f)
                    val hitY = (aimY + (1f - drawPower) * 0.09f).coerceIn(0.1f, 0.9f)
                    val pts = ArcheryMath.scoreShot(hitX, hitY, targetX, 0.36f, 0.14f)
                    score += pts; lastPts = pts; lastHit = Offset(hitX, hitY); arrowsLeft--
                    wind = (Random.nextFloat() * 0.16f - 0.08f) * diff.speedMultiplier
                    drawPower = 0f
                    onSfx(if (pts >= 75) SpatialSfx.GOAL_SCORE else if (pts > 0) SpatialSfx.PINCH_CONFIRM else SpatialSfx.ERROR_BUZZ)
                    onScore(score, arrowsLeft == 0)
                }
            )
        }) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0A2438), Color(0xFF091B18))))
            val tx = targetX * size.width; val ty = size.height * 0.36f; val r = size.minDimension * 0.14f
            drawCircle(Color.White, r, Offset(tx, ty))
            drawCircle(Color(0xFF0EA5E9), r * 0.76f, Offset(tx, ty))
            drawCircle(Color(0xFFEF4444), r * 0.48f, Offset(tx, ty))
            drawCircle(Color(0xFFFACC15), r * 0.22f, Offset(tx, ty))
            // Reticle
            val ax = aimX * size.width; val ay = aimY * size.height
            drawCircle(JimVrColors.OpticCyan, radius = 26f - drawPower * 12f, center = Offset(ax, ay), style = Stroke(3f))
            lastHit?.let { h -> drawCircle(Color(0xFF10B981), 8f, Offset(h.x * size.width, h.y * size.height)) }
        }
        GameHudCorner("Arrows: $arrowsLeft · Wind: ${"%.0f".format(wind * 100)} · Last: +$lastPts", arrowsLeft == 0, score)
    }
}

// =====================================================================
//  4. Spatial Bowling 10 (Backed by BowlingScoreEngine)
// =====================================================================
@Composable
private fun SpatialBowlingGame(paused: Boolean, restart: Int, diff: GameDifficulty, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    val engine = remember(restart) { BowlingScoreEngine() }
    val pinsUp = remember(restart) { mutableStateListOf<Boolean>().apply { repeat(10) { add(true) } } }
    var ballX by remember(restart) { mutableFloatStateOf(0.5f) }
    var ballY by remember(restart) { mutableFloatStateOf(0.86f) }
    var rolling by remember(restart) { mutableStateOf(false) }
    var rollInFrame by remember(restart) { mutableIntStateOf(1) }
    var frameLabel by remember(restart) { mutableStateOf("Frame 1 · Roll 1") }
    var score by remember(restart) { mutableIntStateOf(0) }

    val pinCoords = remember {
        listOf(
            0.50f to 0.28f,
            0.44f to 0.23f, 0.56f to 0.23f,
            0.38f to 0.18f, 0.50f to 0.18f, 0.62f to 0.18f,
            0.32f to 0.13f, 0.44f to 0.13f, 0.56f to 0.13f, 0.68f to 0.13f
        )
    }

    var vx by remember(restart) { mutableFloatStateOf(0f) }
    var spin by remember(restart) { mutableFloatStateOf(0f) }

    LaunchedEffect(rolling, paused) {
        while (rolling && !paused) {
            delay(16L)
            ballY -= 0.024f
            ballX = (ballX + vx + spin).coerceIn(0.22f, 0.78f)
            if (ballY <= 0.12f) {
                rolling = false
                var knocked = 0
                pinCoords.forEachIndexed { idx, (px, _) ->
                    if (pinsUp[idx] && abs(px - ballX) < 0.145f) {
                        pinsUp[idx] = false
                        knocked++
                    }
                }
                engine.recordRoll(knocked)
                score = engine.totalScore()
                onSfx(if (knocked >= 8) SpatialSfx.GOAL_SCORE else SpatialSfx.KATANA_SLICE)
                val done = engine.isGameComplete()
                onScore(score, done)
                if (pinsUp.none { it } || rollInFrame == 2) {
                    for (i in 0 until 10) pinsUp[i] = true
                    rollInFrame = 1
                } else rollInFrame = 2
                frameLabel = "Frame ${engine.currentFrame()} · Roll $rollInFrame"
                ballX = 0.5f; ballY = 0.86f
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize().pointerInput(restart, rolling, paused) {
            detectDragGestures(
                onDrag = { change, drag ->
                    if (rolling || paused || engine.isGameComplete()) return@detectDragGestures
                    ballX = (change.position.x / size.width).coerceIn(0.26f, 0.74f)
                    if (drag.y < -18f) {
                        vx = (drag.x / size.width) * 0.45f
                        spin = ((0.5f - ballX) * 0.004f) * diff.speedMultiplier
                        rolling = true
                    }
                }
            )
        }) {
            // Bowling lane wood perspective
            drawRect(Color(0xFF2B1E14), topLeft = Offset(size.width * 0.22f, size.height * 0.08f), size = Size(size.width * 0.56f, size.height * 0.86f))
            pinCoords.forEachIndexed { idx, (px, py) ->
                if (pinsUp[idx]) {
                    drawCircle(Color.White, 12f, Offset(px * size.width, py * size.height))
                    drawCircle(Color(0xFFEF4444), 5f, Offset(px * size.width, py * size.height))
                }
            }
            drawCircle(JimVrColors.OpticCyan, 22f, Offset(ballX * size.width, ballY * size.height))
        }
        GameHudCorner(frameLabel, engine.isGameComplete(), score)
    }
}

// =====================================================================
//  5. Skyline Mini Golf (3-Hole Physics Putter)
// =====================================================================
@Composable
private fun SkylineMiniGolfGame(paused: Boolean, restart: Int, diff: GameDifficulty, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    var holeIdx by remember(restart) { mutableIntStateOf(0) }
    var strokes by remember(restart) { mutableIntStateOf(0) }
    var score by remember(restart) { mutableIntStateOf(0) }
    var bx by remember(restart) { mutableFloatStateOf(0.5f) }
    var by by remember(restart) { mutableFloatStateOf(0.84f) }
    var vx by remember(restart) { mutableFloatStateOf(0f) }
    var vy by remember(restart) { mutableFloatStateOf(0f) }
    var dragEnd by remember(restart) { mutableStateOf<Offset?>(null) }
    var finished by remember(restart) { mutableStateOf(false) }

    val holes = listOf(0.50f to 0.16f, 0.72f to 0.18f, 0.28f to 0.16f)
    val (hx, hy) = holes[holeIdx]

    LaunchedEffect(paused, restart, finished) {
        while (!paused && !finished) {
            delay(16L)
            if (hypot(vx, vy) > 0.0008f) {
                bx += vx; by += vy
                vx *= 0.965f; vy *= 0.965f
                if (bx < 0.15f || bx > 0.85f) { vx = -vx * 0.85f; bx = bx.coerceIn(0.15f, 0.85f); onSfx(SpatialSfx.UI_CLICK) }
                if (by < 0.10f || by > 0.90f) { vy = -vy * 0.85f; by = by.coerceIn(0.10f, 0.90f); onSfx(SpatialSfx.UI_CLICK) }
                // Center bumper obstacle on hole 1 & 2
                if (holeIdx > 0 && by in 0.44f..0.52f && bx in 0.32f..0.68f) {
                    vy = -vy * 0.85f; onSfx(SpatialSfx.UI_CLICK)
                }
                if (hypot(bx - hx, by - hy) < 0.055f) {
                    val holePts = (150 - strokes * 18).coerceAtLeast(30)
                    score += holePts
                    onSfx(SpatialSfx.GOAL_SCORE)
                    if (holeIdx < 2) {
                        holeIdx++; strokes = 0; bx = 0.5f; by = 0.84f; vx = 0f; vy = 0f
                        onScore(score, false)
                    } else {
                        finished = true; vx = 0f; vy = 0f
                        onScore(score, true)
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize().pointerInput(restart, paused, finished) {
            detectDragGestures(
                onDrag = { change, _ -> if (!paused && !finished && hypot(vx, vy) < 0.002f) dragEnd = change.position },
                onDragEnd = {
                    val d = dragEnd ?: return@detectDragGestures
                    val dx = (bx * size.width - d.x) / size.width
                    val dy = (by * size.height - d.y) / size.height
                    vx = (dx * 0.11f).coerceIn(-0.04f, 0.04f)
                    vy = (dy * 0.11f).coerceIn(-0.04f, 0.04f)
                    strokes++; dragEnd = null
                    onSfx(SpatialSfx.PINCH_CONFIRM)
                }
            )
        }) {
            drawRoundRect(Color(0xFF0E4D2E), Offset(size.width * 0.13f, size.height * 0.08f), Size(size.width * 0.74f, size.height * 0.84f), CornerRadius(24f, 24f))
            if (holeIdx > 0) {
                drawRoundRect(Color(0xFF94A3B8), Offset(size.width * 0.32f, size.height * 0.46f), Size(size.width * 0.36f, size.height * 0.05f), CornerRadius(8f, 8f))
            }
            drawCircle(Color(0xFF070B12), 18f, Offset(hx * size.width, hy * size.height))
            dragEnd?.let { d -> drawLine(JimVrColors.CinemaAmber, Offset(bx * size.width, by * size.height), d, strokeWidth = 4f) }
            drawCircle(Color.White, 12f, Offset(bx * size.width, by * size.height))
        }
        GameHudCorner("Hole ${holeIdx + 1}/3 · Strokes $strokes", finished, score)
    }
}

// =====================================================================
//  6. Cyber Table Tennis (Adaptive AI to 11 Points)
// =====================================================================
@Composable
private fun TableTennisGame(paused: Boolean, restart: Int, diff: GameDifficulty, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    var px by remember(restart) { mutableFloatStateOf(0.5f) }
    var aiX by remember(restart) { mutableFloatStateOf(0.5f) }
    var bx by remember(restart) { mutableFloatStateOf(0.5f) }
    var by by remember(restart) { mutableFloatStateOf(0.5f) }
    var vx by remember(restart) { mutableFloatStateOf(0.011f) }
    var vy by remember(restart) { mutableFloatStateOf(0.015f) }
    var playerPts by remember(restart) { mutableIntStateOf(0) }
    var aiPts by remember(restart) { mutableIntStateOf(0) }
    var done by remember(restart) { mutableStateOf(false) }

    LaunchedEffect(paused, restart, done) {
        while (!paused && !done) {
            delay(16L)
            bx += vx; by += vy
            if (bx < 0.06f || bx > 0.94f) { vx = -vx; onSfx(SpatialSfx.UI_HOVER) }
            val aiSpeed = 0.013f * diff.speedMultiplier
            aiX = (aiX + (bx - aiX).coerceIn(-aiSpeed, aiSpeed)).coerceIn(0.14f, 0.86f)
            if (by > 0.86f && abs(bx - px) < 0.14f && vy > 0f) {
                vy = -abs(vy) * 1.03f; vx = ((bx - px) * 0.14f).coerceIn(-0.025f, 0.025f); onSfx(SpatialSfx.PINCH_CONFIRM)
            }
            if (by < 0.14f && abs(bx - aiX) < 0.14f && vy < 0f) {
                vy = abs(vy) * 1.02f; onSfx(SpatialSfx.UI_CLICK)
            }
            if (by < 0.02f) {
                playerPts++; bx = 0.5f; by = 0.5f; vy = 0.014f; vx = (Random.nextFloat() - 0.5f) * 0.02f
                onSfx(SpatialSfx.GOAL_SCORE)
                done = playerPts >= 11
                onScore(playerPts * 50, done)
            } else if (by > 0.98f) {
                aiPts++; bx = 0.5f; by = 0.5f; vy = -0.014f; vx = (Random.nextFloat() - 0.5f) * 0.02f
                onSfx(SpatialSfx.ERROR_BUZZ)
                if (aiPts >= 11) { done = true; onScore(playerPts * 50, true) }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize().pointerInput(restart) {
            detectDragGestures { change, _ -> px = (change.position.x / size.width).coerceIn(0.12f, 0.88f) }
        }) {
            drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 3f)
            drawRoundRect(JimVrColors.PrismIndigo, Offset((aiX - 0.12f) * size.width, size.height * 0.10f), Size(size.width * 0.24f, 16f), CornerRadius(8f, 8f))
            drawRoundRect(JimVrColors.OpticCyan, Offset((px - 0.12f) * size.width, size.height * 0.88f), Size(size.width * 0.24f, 16f), CornerRadius(8f, 8f))
            drawCircle(Color.White, 12f, Offset(bx * size.width, by * size.height))
        }
        GameHudCorner("You $playerPts — $aiPts AI", done, playerPts * 50)
    }
}

// =====================================================================
//  7. Orbital Defender (Space Laser Waves)
// =====================================================================
private data class Drone(var x: Float, var y: Float, var hp: Int)
private data class Laser(var x: Float, var y: Float)

@Composable
private fun OrbitalDefenderGame(paused: Boolean, restart: Int, diff: GameDifficulty, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    var shipX by remember(restart) { mutableFloatStateOf(0.5f) }
    val drones = remember(restart) { mutableStateListOf<Drone>() }
    val lasers = remember(restart) { mutableStateListOf<Laser>() }
    var shield by remember(restart) { mutableIntStateOf(4) }
    var score by remember(restart) { mutableIntStateOf(0) }
    var over by remember(restart) { mutableStateOf(false) }
    var tick by remember(restart) { mutableIntStateOf(0) }

    LaunchedEffect(paused, restart, over) {
        while (!paused && !over) {
            delay(18L)
            tick++
            if (tick % 12 == 0) lasers.add(Laser(shipX, 0.84f))
            if (tick % (46 / diff.speedMultiplier).toInt().coerceAtLeast(18) == 0) {
                drones.add(Drone(Random.nextFloat() * 0.8f + 0.1f, -0.04f, if (Random.nextFloat() < 0.3f) 2 else 1))
            }
            val lIt = lasers.listIterator()
            while (lIt.hasNext()) {
                val l = lIt.next(); l.y -= 0.032f
                val hit = drones.firstOrNull { hypot(it.x - l.x, it.y - l.y) < 0.065f }
                if (hit != null) {
                    lIt.remove(); hit.hp--
                    if (hit.hp <= 0) { drones.remove(hit); score += 40; onScore(score, false); onSfx(SpatialSfx.KATANA_SLICE) }
                } else if (l.y < -0.05f) lIt.remove()
            }
            val dIt = drones.listIterator()
            while (dIt.hasNext()) {
                val d = dIt.next(); d.y += 0.0065f * diff.speedMultiplier
                if (d.y > 0.90f) {
                    dIt.remove(); shield--; onSfx(SpatialSfx.ERROR_BUZZ)
                    if (shield <= 0) { over = true; onScore(score, true) }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize().pointerInput(restart) {
            detectDragGestures { change, _ -> shipX = (change.position.x / size.width).coerceIn(0.08f, 0.92f) }
        }) {
            val _t = tick
            lasers.forEach { l -> drawLine(JimVrColors.OpticCyan, Offset(l.x * size.width, l.y * size.height), Offset(l.x * size.width, (l.y - 0.04f) * size.height), 5f) }
            drones.forEach { d -> drawCircle(if (d.hp > 1) JimVrColors.CinemaAmber else Color(0xFF818CF8), 20f, Offset(d.x * size.width, d.y * size.height)) }
            val sx = shipX * size.width; val sy = size.height * 0.88f
            val ship = Path().apply { moveTo(sx, sy - 24f); lineTo(sx - 22f, sy + 18f); lineTo(sx + 22f, sy + 18f); close() }
            drawPath(ship, JimVrColors.SignalEmerald)
        }
        GameHudCorner("Shields: $shield", over, score)
    }
}

// =====================================================================
//  8. Canyon Flight Sim (3D Perspective Boost Rings)
// =====================================================================
private data class FlightRing(val x: Float, val y: Float, var z: Float)

@Composable
private fun CanyonFlightGame(paused: Boolean, restart: Int, diff: GameDifficulty, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    var px by remember(restart) { mutableFloatStateOf(0.5f) }
    var py by remember(restart) { mutableFloatStateOf(0.55f) }
    val rings = remember(restart) { mutableStateListOf(FlightRing(0.5f, 0.5f, 1.0f), FlightRing(0.35f, 0.45f, 1.8f), FlightRing(0.65f, 0.55f, 2.6f)) }
    var score by remember(restart) { mutableIntStateOf(0) }
    var misses by remember(restart) { mutableIntStateOf(0) }
    var over by remember(restart) { mutableStateOf(false) }
    var tick by remember(restart) { mutableIntStateOf(0) }

    LaunchedEffect(paused, restart, over) {
        while (!paused && !over) {
            delay(18L); tick++
            rings.forEachIndexed { idx, r ->
                r.z -= 0.022f * diff.speedMultiplier
                if (r.z <= 0.14f) {
                    if (hypot(px - r.x, py - r.y) < 0.16f) {
                        score += 60; onScore(score, false); onSfx(SpatialSfx.GOAL_SCORE)
                    } else {
                        misses++; onSfx(SpatialSfx.ERROR_BUZZ)
                        if (misses >= 5) { over = true; onScore(score, true) }
                    }
                    rings[idx] = FlightRing(Random.nextFloat() * 0.54f + 0.23f, Random.nextFloat() * 0.44f + 0.28f, 2.5f)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize().pointerInput(restart) {
            detectDragGestures { change, _ ->
                px = (change.position.x / size.width).coerceIn(0.14f, 0.86f)
                py = (change.position.y / size.height).coerceIn(0.18f, 0.84f)
            }
        }) {
            val _t = tick
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0C2442), Color(0xFF2B1B15))))
            rings.sortedByDescending { it.z }.forEach { r ->
                val scale = (1f / r.z.coerceAtLeast(0.15f)).coerceIn(0.25f, 3.2f)
                val cx = size.width * (0.5f + (r.x - 0.5f) * scale * 0.55f)
                val cy = size.height * (0.5f + (r.y - 0.5f) * scale * 0.55f)
                drawCircle(JimVrColors.CinemaAmber, radius = 34f * scale, center = Offset(cx, cy), style = Stroke(6f))
            }
            drawCircle(JimVrColors.OpticCyan, 16f, Offset(px * size.width, py * size.height), style = Stroke(4f))
        }
        GameHudCorner("Missed Rings: $misses/5", over, score)
    }
}

// =====================================================================
//  9. Grandmaster Chess (Complete 8x8 Board + ChessCore AI)
// =====================================================================
@Composable
private fun GrandmasterChessGame(restart: Int, isBn: Boolean, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    val chess = remember(restart) { ChessCore() }
    var selected by remember(restart) { mutableStateOf<Pair<Int, Int>?>(null) }
    var legalTargets by remember(restart) { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }
    var moveCounter by remember(restart) { mutableIntStateOf(0) }

    fun pieceGlyph(p: Int): String = when (p) {
        1 -> "♙"; 2 -> "♘"; 3 -> "♗"; 4 -> "♖"; 5 -> "♕"; 6 -> "♔"
        -1 -> "♟"; -2 -> "♞"; -3 -> "♝"; -4 -> "♜"; -5 -> "♛"; -6 -> "♚"
        else -> ""
    }

    Column(modifier = Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("${chess.status} · Moves: $moveCounter", color = JimVrColors.OpticCyan, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Column(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))) {
            for (r in 0 until 8) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (c in 0 until 8) {
                        val isLight = (r + c) % 2 == 0
                        val isSel = selected == (r to c)
                        val isLegal = (r to c) in legalTargets
                        val bg = when {
                            isSel -> JimVrColors.OpticCyan
                            isLegal -> JimVrColors.SignalEmerald.copy(alpha = 0.65f)
                            isLight -> Color(0xFF334155)
                            else -> Color(0xFF1E293B)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(bg)
                                .clickable {
                                    if (!chess.whiteTurn) return@clickable
                                    val cur = selected
                                    if (cur != null && (r to c) in legalTargets) {
                                        if (chess.makeMove(cur.first, cur.second, r, c)) {
                                            moveCounter++
                                            selected = null; legalTargets = emptyList()
                                            onSfx(SpatialSfx.PINCH_CONFIRM)
                                            chess.playAiMove(2)
                                            val ended = chess.status.startsWith("Checkmate") || chess.status == "Stalemate"
                                            onScore(moveCounter * 25 + if (chess.status.contains("White wins")) 300 else 0, ended)
                                        }
                                    } else {
                                        val moves = chess.legalMovesFrom(r, c)
                                        if (moves.isNotEmpty()) {
                                            selected = r to c; legalTargets = moves
                                            onSfx(SpatialSfx.UI_HOVER)
                                        } else {
                                            selected = null; legalTargets = emptyList()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val p = chess.board[r][c]
                            if (p != 0) {
                                Text(pieceGlyph(p), fontSize = 22.sp, color = if (p > 0) Color.White else Color(0xFFFDE047))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(if (isBn) "সাদা ঘুঁটি আপনার · হলুদ ঘুঁটি এআই" else "White = You · Gold = Minimax AI", style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted)
    }
}

// =====================================================================
//  10. Prism Blocks (10x20 FallingBlocksEngine)
// =====================================================================
@Composable
private fun PrismBlocksGame(paused: Boolean, restart: Int, diff: GameDifficulty, isBn: Boolean, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    val engine = remember(restart) { FallingBlocksEngine() }
    var tick by remember(restart) { mutableIntStateOf(0) }

    LaunchedEffect(paused, restart) {
        while (!paused && !engine.gameOver) {
            delay((520L / diff.speedMultiplier).toLong().coerceAtLeast(180L))
            engine.stepDown()
            tick++
            onScore(engine.score, engine.gameOver)
        }
    }

    val palette = listOf(Color.Transparent, Color(0xFF38BDF8), Color(0xFFFACC15), Color(0xFFA855F7), Color(0xFFF97316), Color(0xFF3B82F6), Color(0xFF10B981), Color(0xFFEF4444))

    Column(modifier = Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = Modifier.weight(1f).aspectRatio(0.5f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF0A1224))) {
            val _t = tick
            val cw = size.width / engine.cols
            val ch = size.height / engine.rows
            for (r in 0 until engine.rows) for (c in 0 until engine.cols) {
                val v = engine.grid[r][c]
                if (v != 0) drawRect(palette[v % palette.size], Offset(c * cw + 1f, r * ch + 1f), Size(cw - 2f, ch - 2f))
            }
            val act = engine.active
            for ((cx, cy) in act.cells) {
                val gx = act.x + cx; val gy = act.y + cy
                if (gx in 0 until engine.cols && gy in 0 until engine.rows) {
                    drawRect(palette[act.type % palette.size], Offset(gx * cw + 1f, gy * ch + 1f), Size(cw - 2f, ch - 2f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { engine.move(-1); tick++; onSfx(SpatialSfx.UI_HOVER) }, modifier = Modifier.weight(1f)) { Text("◀") }
            OutlinedButton(onClick = { engine.rotate(); tick++; onSfx(SpatialSfx.UI_CLICK) }, modifier = Modifier.weight(1f)) { Text("⟳") }
            OutlinedButton(onClick = { engine.move(1); tick++; onSfx(SpatialSfx.UI_HOVER) }, modifier = Modifier.weight(1f)) { Text("▶") }
            Button(onClick = { engine.hardDrop(); tick++; onScore(engine.score, engine.gameOver); onSfx(SpatialSfx.PINCH_CONFIRM) }, modifier = Modifier.weight(1.2f)) {
                Text(if (isBn) "ড্রপ" else "DROP")
            }
        }
    }
}

// =====================================================================
//  11. Prism Breaker (Armored Brick Physics)
// =====================================================================
private data class Brick(val col: Int, val row: Int, var hp: Int)

@Composable
private fun PrismBreakerGame(paused: Boolean, restart: Int, diff: GameDifficulty, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    val bricks = remember(restart) {
        mutableStateListOf<Brick>().apply {
            for (r in 0..3) for (c in 0..5) add(Brick(c, r, if (r == 0) 2 else 1))
        }
    }
    var paddleX by remember(restart) { mutableFloatStateOf(0.5f) }
    var bx by remember(restart) { mutableFloatStateOf(0.5f) }
    var by by remember(restart) { mutableFloatStateOf(0.75f) }
    var vx by remember(restart) { mutableFloatStateOf(0.011f * diff.speedMultiplier) }
    var vy by remember(restart) { mutableFloatStateOf(-0.013f * diff.speedMultiplier) }
    var score by remember(restart) { mutableIntStateOf(0) }
    var done by remember(restart) { mutableStateOf(false) }

    LaunchedEffect(paused, restart, done) {
        while (!paused && !done) {
            delay(16L)
            bx += vx; by += vy
            if (bx < 0.04f || bx > 0.96f) vx = -vx
            if (by < 0.04f) vy = abs(vy)
            if (by > 0.86f && abs(bx - paddleX) < 0.14f && vy > 0f) {
                vy = -abs(vy); vx = ((bx - paddleX) * 0.14f).coerceIn(-0.024f, 0.024f); onSfx(SpatialSfx.PINCH_CONFIRM)
            }
            val bw = 1f / 6f; val bh = 0.065f
            val hit = bricks.firstOrNull { b -> bx in (b.col * bw)..((b.col + 1) * bw) && by in (0.10f + b.row * bh)..(0.10f + (b.row + 1) * bh) }
            if (hit != null) {
                vy = -vy; hit.hp--
                if (hit.hp <= 0) bricks.remove(hit)
                score += 35; onScore(score, bricks.isEmpty()); onSfx(SpatialSfx.KATANA_SLICE)
                if (bricks.isEmpty()) done = true
            }
            if (by > 0.98f) { done = true; onScore(score, true); onSfx(SpatialSfx.ERROR_BUZZ) }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize().pointerInput(restart) {
            detectDragGestures { change, _ -> paddleX = (change.position.x / size.width).coerceIn(0.12f, 0.88f) }
        }) {
            val bw = size.width / 6f; val bh = size.height * 0.065f
            bricks.forEach { b ->
                drawRoundRect(
                    color = if (b.hp > 1) JimVrColors.CinemaAmber else JimVrColors.OpticCyan,
                    topLeft = Offset(b.col * bw + 4f, size.height * 0.10f + b.row * bh + 4f),
                    size = Size(bw - 8f, bh - 8f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
            }
            drawRoundRect(Color.White, Offset((paddleX - 0.12f) * size.width, size.height * 0.88f), Size(size.width * 0.24f, 16f), CornerRadius(8f, 8f))
            drawCircle(JimVrColors.SignalEmerald, 12f, Offset(bx * size.width, by * size.height))
        }
        GameHudCorner("Bricks Left: ${bricks.size}", done, score)
    }
}

// =====================================================================
//  12. Star Memory Grid (4x4 Constellation Pairs)
// =====================================================================
@Composable
private fun StarMemoryGame(restart: Int, isBn: Boolean, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    val symbols = remember(restart) { (listOf("✦", "☾", "☀", "☄", "★", "❖", "◈", "⚡").let { it + it }).shuffled() }
    val matched = remember(restart) { mutableStateListOf<Int>() }
    var firstIdx by remember(restart) { mutableStateOf<Int?>(null) }
    var secondIdx by remember(restart) { mutableStateOf<Int?>(null) }
    var moves by remember(restart) { mutableIntStateOf(0) }

    LaunchedEffect(firstIdx, secondIdx) {
        val a = firstIdx; val b = secondIdx
        if (a != null && b != null) {
            moves++
            if (symbols[a] == symbols[b]) {
                matched.add(a); matched.add(b)
                onSfx(SpatialSfx.GOAL_SCORE)
                val sc = (matched.size / 2) * 50 + (40 - moves).coerceAtLeast(0) * 5
                onScore(sc, matched.size == 16)
                firstIdx = null; secondIdx = null
            } else {
                onSfx(SpatialSfx.ERROR_BUZZ)
                delay(550L)
                firstIdx = null; secondIdx = null
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(if (isBn) "চাল: $moves · জোড়া: ${matched.size / 2}/8" else "Moves: $moves · Pairs: ${matched.size / 2}/8", color = JimVrColors.OpticCyan, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        for (r in 0..3) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in 0..3) {
                    val idx = r * 4 + c
                    val revealed = idx in matched || idx == firstIdx || idx == secondIdx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (idx in matched) JimVrColors.SignalEmerald.copy(alpha = 0.25f) else if (revealed) JimVrColors.PrismIndigo else Color.White.copy(alpha = 0.09f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                            .clickable {
                                if (!revealed && secondIdx == null) {
                                    if (firstIdx == null) firstIdx = idx else secondIdx = idx
                                    onSfx(SpatialSfx.UI_CLICK)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (revealed) symbols[idx] else "?", fontSize = 26.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// =====================================================================
//  13. Cardio Pulse Arena (Fitness Target Punch + Dodge)
// =====================================================================
private data class PulseTarget(val x: Float, val y: Float, var ttl: Float)

@Composable
private fun CardioPulseGame(paused: Boolean, restart: Int, diff: GameDifficulty, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    val targets = remember(restart) { mutableStateListOf<PulseTarget>() }
    var timeLeftSec by remember(restart) { mutableIntStateOf(40) }
    var score by remember(restart) { mutableIntStateOf(0) }
    var tick by remember(restart) { mutableIntStateOf(0) }

    LaunchedEffect(paused, restart) {
        var ms = 0
        while (!paused && timeLeftSec > 0) {
            delay(40L); tick++; ms += 40
            if (ms % 1000 == 0) {
                timeLeftSec--
                if (timeLeftSec == 0) onScore(score, true)
            }
            if (targets.size < 3 && Random.nextFloat() < 0.08f * diff.speedMultiplier) {
                targets.add(PulseTarget(Random.nextFloat() * 0.72f + 0.14f, Random.nextFloat() * 0.65f + 0.18f, 1.0f))
            }
            val it = targets.listIterator()
            while (it.hasNext()) {
                val t = it.next()
                t.ttl -= 0.015f * diff.speedMultiplier
                if (t.ttl <= 0f) it.remove()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize().pointerInput(restart, paused) {
            detectTapGestures { pos ->
                if (paused || timeLeftSec <= 0) return@detectTapGestures
                val nx = pos.x / size.width; val ny = pos.y / size.height
                val hit = targets.firstOrNull { hypot(it.x - nx, it.y - ny) < 0.11f }
                if (hit != null) {
                    targets.remove(hit); score += 50; onScore(score, false); onSfx(SpatialSfx.GOAL_SCORE)
                }
            }
        }) {
            val _t = tick
            targets.forEach { t ->
                val cx = t.x * size.width; val cy = t.y * size.height
                drawCircle(Color(0xFFF97316).copy(alpha = 0.25f), 54f * t.ttl, Offset(cx, cy))
                drawCircle(JimVrColors.OpticCyan, 32f, Offset(cx, cy))
            }
        }
        GameHudCorner("Workout Time: ${timeLeftSec}s", timeLeftSec == 0, score)
    }
}

// =====================================================================
//  14. Labyrinth Escape (Keys + Exit Portal Maze)
// =====================================================================
@Composable
private fun LabyrinthEscapeGame(restart: Int, isBn: Boolean, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    // 0 = path, 1 = wall, 2 = key, 3 = exit portal
    val maze = remember(restart) {
        arrayOf(
            intArrayOf(0, 0, 1, 0, 0, 2, 0),
            intArrayOf(1, 0, 1, 0, 1, 1, 0),
            intArrayOf(2, 0, 0, 0, 0, 0, 0),
            intArrayOf(0, 1, 1, 1, 0, 1, 1),
            intArrayOf(0, 0, 0, 1, 0, 0, 2),
            intArrayOf(1, 1, 0, 0, 0, 1, 0),
            intArrayOf(0, 0, 0, 1, 0, 0, 3)
        )
    }
    var pr by remember(restart) { mutableIntStateOf(0) }
    var pc by remember(restart) { mutableIntStateOf(0) }
    var keys by remember(restart) { mutableIntStateOf(0) }
    var steps by remember(restart) { mutableIntStateOf(0) }
    var won by remember(restart) { mutableStateOf(false) }

    fun tryMove(dr: Int, dc: Int) {
        if (won) return
        val nr = pr + dr; val nc = pc + dc
        if (nr !in 0..6 || nc !in 0..6 || maze[nr][nc] == 1) { onSfx(SpatialSfx.ERROR_BUZZ); return }
        pr = nr; pc = nc; steps++
        if (maze[nr][nc] == 2) { maze[nr][nc] = 0; keys++; onSfx(SpatialSfx.GOAL_SCORE) }
        else onSfx(SpatialSfx.UI_HOVER)
        if (maze[nr][nc] == 3 && keys >= 3) {
            won = true
            val sc = (400 - steps * 5).coerceAtLeast(100)
            onScore(sc, true)
            onSfx(SpatialSfx.GOAL_SCORE)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Keys: $keys/3 · Steps: $steps ${if (won) "— ESCAPED!" else ""}", color = JimVrColors.CinemaAmber, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Column(modifier = Modifier.weight(1f).aspectRatio(1f)) {
            for (r in 0..6) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (c in 0..6) {
                        val cell = maze[r][c]
                        val bg = when {
                            r == pr && c == pc -> JimVrColors.OpticCyan
                            cell == 1 -> Color(0xFF1E293B)
                            cell == 3 -> if (keys >= 3) JimVrColors.SignalEmerald else JimVrColors.PrismIndigo
                            else -> Color(0xFF0C1528)
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxSize().padding(1.dp).clip(RoundedCornerShape(4.dp)).background(bg), contentAlignment = Alignment.Center) {
                            if (cell == 2) Text("🔑", fontSize = 14.sp)
                            if (cell == 3) Text("◎", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { tryMove(0, -1) }) { Text("◀") }
            OutlinedButton(onClick = { tryMove(-1, 0) }) { Text("▲") }
            OutlinedButton(onClick = { tryMove(1, 0) }) { Text("▼") }
            OutlinedButton(onClick = { tryMove(0, 1) }) { Text("▶") }
        }
    }
}

// =====================================================================
//  15. Calm River Fishing (Ripple Wait + Tension Reel)
// =====================================================================
@Composable
private fun CalmRiverFishingGame(paused: Boolean, restart: Int, isBn: Boolean, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    var phase by remember(restart) { mutableStateOf("IDLE") } // IDLE, WAITING, REELING
    var tension by remember(restart) { mutableFloatStateOf(0.5f) }
    var progress by remember(restart) { mutableFloatStateOf(0f) }
    var holding by remember(restart) { mutableStateOf(false) }
    var catches by remember(restart) { mutableIntStateOf(0) }
    var score by remember(restart) { mutableIntStateOf(0) }
    var waveT by remember(restart) { mutableFloatStateOf(0f) }

    LaunchedEffect(paused, phase, restart) {
        while (!paused) {
            delay(25L); waveT += 0.08f
            if (phase == "WAITING" && Random.nextFloat() < 0.025f) {
                phase = "REELING"; tension = 0.5f; progress = 0f; onSfx(SpatialSfx.GOAL_SCORE)
            } else if (phase == "REELING") {
                tension = (tension + if (holding) 0.025f else -0.022f).coerceIn(0f, 1f)
                if (tension in 0.30f..0.72f) {
                    progress += 0.024f
                    if (progress >= 1f) {
                        val pts = 70 + Random.nextInt(80)
                        score += pts; catches++; phase = "IDLE"
                        onSfx(SpatialSfx.GOAL_SCORE); onScore(score, catches >= 5)
                    }
                } else {
                    progress = (progress - 0.01f).coerceAtLeast(0f)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        Text("Catches: $catches/5 · Score: $score", color = JimVrColors.OpticCyan, style = MaterialTheme.typography.titleMedium)
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0A2A43), Color(0xFF071B2E))))
            val cx = size.width * 0.5f; val cy = size.height * 0.5f
            val r = 24f + (sin(waveT) + 1f) * 28f
            drawCircle(JimVrColors.OpticCyan.copy(alpha = 0.35f), r, Offset(cx, cy), style = Stroke(3f))
            drawCircle(if (phase == "REELING") Color(0xFFEF4444) else Color.White, 12f, Offset(cx, cy))
            if (phase == "REELING") {
                // Tension bar
                val barY = size.height * 0.82f
                drawRect(Color.White.copy(alpha = 0.15f), Offset(40f, barY), Size(size.width - 80f, 20f))
                drawRect(JimVrColors.SignalEmerald.copy(alpha = 0.55f), Offset(40f + (size.width - 80f) * 0.30f, barY), Size((size.width - 80f) * 0.42f, 20f))
                drawCircle(Color.White, 14f, Offset(40f + (size.width - 80f) * tension, barY + 10f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (phase == "IDLE") {
                Button(onClick = { phase = "WAITING"; onSfx(SpatialSfx.PINCH_CONFIRM) }) { Text(if (isBn) "ছিপ ফেলুন" else "Cast Line") }
            } else if (phase == "WAITING") {
                Text(if (isBn) "মাছ টোকরানোর অপেক্ষা…" else "Waiting for bite ripple…", color = JimVrColors.TextSecondary)
            } else {
                Button(onClick = { holding = !holding }) { Text(if (holding) (if (isBn) "ঢিল দিন" else "Ease Tension") else (if (isBn) "টেনে তুলুন" else "Reel In!")) }
            }
        }
    }
}

// =====================================================================
//  16. Air Draw 3D Studio (Neon / Ribbon / Tube + PNG Export)
// =====================================================================
private data class DrawStroke(val points: List<Offset>, val color: Color, val brush: String, val width: Float)

@Composable
private fun AirDraw3DStudioGame(restart: Int, isBn: Boolean, onScore: (Int, Boolean) -> Unit, onSfx: (SpatialSfx) -> Unit) {
    val ctx = LocalContext.current
    val strokes = remember(restart) { mutableStateListOf<DrawStroke>() }
    val activePts = remember(restart) { mutableStateListOf<Offset>() }
    var brush by remember { mutableStateOf("NEON") }
    var color by remember { mutableStateOf(JimVrColors.OpticCyan) }
    var savedMsg by remember { mutableStateOf("") }

    val swatches = listOf(JimVrColors.OpticCyan, Color(0xFFEC4899), JimVrColors.CinemaAmber, JimVrColors.SignalEmerald, JimVrColors.PrismIndigo, Color.White)

    Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("NEON", "RIBBON", "TUBE").forEach { b -> FilterChipPill(b, brush == b) { brush = b } }
            swatches.forEach { c ->
                Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(c).border(if (color == c) 2.5.dp else 1.dp, Color.White, CircleShape).clickable { color = c })
            }
            IconButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Undo, contentDescription = "Undo", tint = Color.White)
            }
            IconButton(
                onClick = {
                    val path = exportDrawingPng(ctx, strokes)
                    savedMsg = if (path != null) (if (isBn) "PNG সেভ হয়েছে!" else "Saved PNG!") else "Error"
                    onScore(strokes.size * 20 + 50, true)
                    onSfx(SpatialSfx.GOAL_SCORE)
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = "Save PNG", tint = JimVrColors.SignalEmerald)
            }
        }
        if (savedMsg.isNotBlank()) Text(savedMsg, color = JimVrColors.SignalEmerald, style = MaterialTheme.typography.labelSmall)
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF050811))
                .pointerInput(brush, color) {
                    detectDragGestures(
                        onDragStart = { p -> activePts.clear(); activePts.add(p) },
                        onDrag = { change, _ -> activePts.add(change.position) },
                        onDragEnd = {
                            if (activePts.size > 1) {
                                strokes.add(DrawStroke(activePts.toList(), color, brush, if (brush == "RIBBON") 16f else 10f))
                                onScore(strokes.size * 15, false)
                                onSfx(SpatialSfx.UI_HOVER)
                            }
                            activePts.clear()
                        }
                    )
                }
        ) {
            fun renderStroke(pts: List<Offset>, col: Color, mode: String, w: Float) {
                if (pts.size < 2) return
                val p = Path().apply { moveTo(pts.first().x, pts.first().y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
                when (mode) {
                    "NEON" -> {
                        drawPath(p, col.copy(alpha = 0.28f), style = Stroke(w * 2.6f, cap = StrokeCap.Round))
                        drawPath(p, col, style = Stroke(w, cap = StrokeCap.Round))
                        drawPath(p, Color.White.copy(alpha = 0.85f), style = Stroke(w * 0.35f, cap = StrokeCap.Round))
                    }
                    "RIBBON" -> {
                        drawPath(p, col.copy(alpha = 0.85f), style = Stroke(w * 1.6f, cap = StrokeCap.Butt))
                    }
                    else -> { // Metallic Tube
                        drawPath(p, col, style = Stroke(w * 1.4f, cap = StrokeCap.Round))
                        drawPath(p, Color.White.copy(alpha = 0.55f), style = Stroke(w * 0.45f, cap = StrokeCap.Round))
                    }
                }
            }
            strokes.forEach { renderStroke(it.points, it.color, it.brush, it.width) }
            renderStroke(activePts, color, brush, if (brush == "RIBBON") 16f else 10f)
        }
    }
}

private fun exportDrawingPng(context: Context, strokes: List<DrawStroke>): String? = runCatching {
    val bmp = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(0xFF070B12.toInt())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    strokes.forEach { s ->
        paint.color = s.color.toArgb()
        paint.strokeWidth = s.width
        for (i in 1 until s.points.size) {
            c.drawLine(s.points[i - 1].x, s.points[i - 1].y, s.points[i].x, s.points[i].y, paint)
        }
    }
    val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "JIM_VR_Art").apply { mkdirs() }
    val out = File(dir, "AirDraw_${System.currentTimeMillis()}.png")
    FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
    bmp.recycle()
    out.absolutePath
}.getOrNull()

@Composable
private fun GameHudCorner(status: String, over: Boolean, score: Int) {
    Box(
        modifier = Modifier
            .padding(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xCC0D1424))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(if (over) "Finished · Score $score" else status, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
