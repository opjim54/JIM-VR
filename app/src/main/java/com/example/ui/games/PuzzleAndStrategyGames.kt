package com.example.ui.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ArcadeDifficulty
import com.example.core.LocalLanguage
import com.example.core.UiCopy
import com.example.ui.components.VrGlassCard
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialDisplayFamily
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

/**
 * Pure, unit-testable 8×8 Chess engine with legal move generation, castling,
 * pawn promotion to queen, check / checkmate detection, and 2-ply alpha-beta AI.
 */
class ChessEngine {
    // Uppercase = White, lowercase = Black, '.' = empty
    var board = Array(8) { CharArray(8) { '.' } }
    var whiteToMove = true
    private var wCastleK = true
    private var wCastleQ = true
    private var bCastleK = true
    private var bCastleQ = true

    data class Move(val r1: Int, val c1: Int, val r2: Int, val c2: Int)

    init { reset() }

    fun reset() {
        val rows = arrayOf(
            "rnbqkbnr",
            "pppppppp",
            "........",
            "........",
            "........",
            "........",
            "PPPPPPPP",
            "RNBQKBNR",
        )
        for (r in 0..7) for (c in 0..7) board[r][c] = rows[r][c]
        whiteToMove = true
        wCastleK = true; wCastleQ = true; bCastleK = true; bCastleQ = true
    }

    fun copyState(): ChessEngine = ChessEngine().also {
        for (r in 0..7) for (c in 0..7) it.board[r][c] = board[r][c]
        it.whiteToMove = whiteToMove
        it.wCastleK = wCastleK; it.wCastleQ = wCastleQ
        it.bCastleK = bCastleK; it.bCastleQ = bCastleQ
    }

    fun pieceValue(ch: Char): Int = when (ch.lowercaseChar()) {
        'p' -> 100; 'n' -> 320; 'b' -> 330; 'r' -> 500; 'q' -> 900; 'k' -> 20000; else -> 0
    }

    fun isWhite(ch: Char) = ch in 'A'..'Z'
    fun isBlack(ch: Char) = ch in 'a'..'z'

    fun legalMoves(forWhite: Boolean = whiteToMove): List<Move> {
        val pseudo = mutableListOf<Move>()
        for (r in 0..7) for (c in 0..7) {
            val p = board[r][c]
            if (p == '.' || isWhite(p) != forWhite) continue
            genPseudo(r, c, p, forWhite, pseudo)
        }
        return pseudo.filter { m ->
            val test = copyState()
            test.applyRaw(m)
            !test.isInCheck(forWhite)
        }
    }

    private fun genPseudo(r: Int, c: Int, p: Char, white: Boolean, out: MutableList<Move>) {
        val enemy: (Char) -> Boolean = if (white) ::isBlack else ::isWhite
        fun ok(nr: Int, nc: Int) = nr in 0..7 && nc in 0..7
        when (p.lowercaseChar()) {
            'p' -> {
                val dir = if (white) -1 else 1
                val startRow = if (white) 6 else 1
                if (ok(r + dir, c) && board[r + dir][c] == '.') {
                    out.add(Move(r, c, r + dir, c))
                    if (r == startRow && board[r + 2 * dir][c] == '.') out.add(Move(r, c, r + 2 * dir, c))
                }
                for (dc in listOf(-1, 1)) {
                    if (ok(r + dir, c + dc) && enemy(board[r + dir][c + dc])) out.add(Move(r, c, r + dir, c + dc))
                }
            }
            'n' -> {
                val jumps = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
                for ((dr, dc) in jumps) {
                    val nr = r + dr; val nc = c + dc
                    if (ok(nr, nc) && (board[nr][nc] == '.' || enemy(board[nr][nc]))) out.add(Move(r, c, nr, nc))
                }
            }
            'b', 'r', 'q' -> {
                val dirs = mutableListOf<Pair<Int, Int>>()
                if (p.lowercaseChar() != 'r') dirs += listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
                if (p.lowercaseChar() != 'b') dirs += listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
                for ((dr, dc) in dirs) {
                    var nr = r + dr; var nc = c + dc
                    while (ok(nr, nc)) {
                        if (board[nr][nc] == '.') out.add(Move(r, c, nr, nc))
                        else {
                            if (enemy(board[nr][nc])) out.add(Move(r, c, nr, nc))
                            break
                        }
                        nr += dr; nc += dc
                    }
                }
            }
            'k' -> {
                for (dr in -1..1) for (dc in -1..1) {
                    if (dr == 0 && dc == 0) continue
                    val nr = r + dr; val nc = c + dc
                    if (ok(nr, nc) && (board[nr][nc] == '.' || enemy(board[nr][nc]))) out.add(Move(r, c, nr, nc))
                }
                // Castling
                if (white && r == 7 && c == 4 && !isInCheck(true)) {
                    if (wCastleK && board[7][5] == '.' && board[7][6] == '.' && board[7][7] == 'R') out.add(Move(7, 4, 7, 6))
                    if (wCastleQ && board[7][3] == '.' && board[7][2] == '.' && board[7][1] == '.' && board[7][0] == 'R') out.add(Move(7, 4, 7, 2))
                } else if (!white && r == 0 && c == 4 && !isInCheck(false)) {
                    if (bCastleK && board[0][5] == '.' && board[0][6] == '.' && board[0][7] == 'r') out.add(Move(0, 4, 0, 6))
                    if (bCastleQ && board[0][3] == '.' && board[0][2] == '.' && board[0][1] == '.' && board[0][0] == 'r') out.add(Move(0, 4, 0, 2))
                }
            }
        }
    }

    private fun applyRaw(m: Move) {
        val p = board[m.r1][m.c1]
        board[m.r2][m.c2] = when {
            p == 'P' && m.r2 == 0 -> 'Q'
            p == 'p' && m.r2 == 7 -> 'q'
            else -> p
        }
        board[m.r1][m.c1] = '.'
        if (p == 'K' && m.c1 == 4 && m.c2 == 6) { board[7][5] = 'R'; board[7][7] = '.' }
        if (p == 'K' && m.c1 == 4 && m.c2 == 2) { board[7][3] = 'R'; board[7][0] = '.' }
        if (p == 'k' && m.c1 == 4 && m.c2 == 6) { board[0][5] = 'r'; board[0][7] = '.' }
        if (p == 'k' && m.c1 == 4 && m.c2 == 2) { board[0][3] = 'r'; board[0][0] = '.' }
        if (p == 'K') { wCastleK = false; wCastleQ = false }
        if (p == 'k') { bCastleK = false; bCastleQ = false }
        whiteToMove = !whiteToMove
    }

    fun makeMove(m: Move): Boolean {
        if (m !in legalMoves(whiteToMove)) return false
        applyRaw(m)
        return true
    }

    fun isInCheck(whiteKing: Boolean): Boolean {
        val kChar = if (whiteKing) 'K' else 'k'
        var kr = -1; var kc = -1
        for (r in 0..7) for (c in 0..7) if (board[r][c] == kChar) { kr = r; kc = c }
        if (kr == -1) return true
        val oppPseudo = mutableListOf<Move>()
        for (r in 0..7) for (c in 0..7) {
            val p = board[r][c]
            if (p == '.' || isWhite(p) == whiteKing) continue
            // Avoid infinite recursion from castling check
            if (p.lowercaseChar() == 'k') {
                if (abs(r - kr) <= 1 && abs(c - kc) <= 1) return true
            } else {
                genPseudo(r, c, p, !whiteKing, oppPseudo)
            }
        }
        return oppPseudo.any { it.r2 == kr && it.c2 == kc }
    }

    fun isCheckmate(forWhite: Boolean = whiteToMove): Boolean =
        isInCheck(forWhite) && legalMoves(forWhite).isEmpty()

    fun evaluate(): Int {
        var score = 0
        for (r in 0..7) for (c in 0..7) {
            val p = board[r][c]
            if (p == '.') continue
            val valP = pieceValue(p)
            score += if (isWhite(p)) valP else -valP
        }
        return score
    }

    fun chooseAiMove(depth: Int = 2): Move? {
        val moves = legalMoves(whiteToMove)
        if (moves.isEmpty()) return null
        val maximizing = whiteToMove
        var bestMove = moves.first()
        var bestVal = if (maximizing) Int.MIN_VALUE else Int.MAX_VALUE
        for (m in moves) {
            val sim = copyState()
            sim.applyRaw(m)
            val v = alphaBeta(sim, depth - 1, Int.MIN_VALUE + 1, Int.MAX_VALUE - 1, !maximizing)
            if ((maximizing && v > bestVal) || (!maximizing && v < bestVal)) {
                bestVal = v; bestMove = m
            }
        }
        return bestMove
    }

    private fun alphaBeta(sim: ChessEngine, depth: Int, alpha0: Int, beta0: Int, maxP: Boolean): Int {
        if (depth == 0) return sim.evaluate()
        val moves = sim.legalMoves(sim.whiteToMove)
        if (moves.isEmpty()) return if (sim.isInCheck(sim.whiteToMove)) (if (maxP) -19000 else 19000) else 0
        var alpha = alpha0; var beta = beta0
        if (maxP) {
            var v = Int.MIN_VALUE
            for (m in moves) {
                val c = sim.copyState(); c.applyRaw(m)
                v = maxOf(v, alphaBeta(c, depth - 1, alpha, beta, false))
                alpha = maxOf(alpha, v)
                if (beta <= alpha) break
            }
            return v
        } else {
            var v = Int.MAX_VALUE
            for (m in moves) {
                val c = sim.copyState(); c.applyRaw(m)
                v = minOf(v, alphaBeta(c, depth - 1, alpha, beta, true))
                beta = minOf(beta, v)
                if (beta <= alpha) break
            }
            return v
        }
    }
}

private fun chessGlyph(ch: Char): String = when (ch) {
    'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
    'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
    else -> ""
}

@Composable
fun ChessGame(
    difficulty: ArcadeDifficulty,
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val engine = remember { ChessEngine() }
    var boardVersion by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var legalTargets by remember { mutableStateOf<Set<Pair<Int, Int>>>(emptySet()) }
    var status by remember { mutableStateOf(UiCopy.t(lang, "Your turn (White)", "আপনার চাল (সাদা)")) }
    var gameOver by remember { mutableStateOf(false) }

    LaunchedEffect(boardVersion) {
        if (!engine.whiteToMove && !gameOver) {
            delay(250L)
            val depth = if (difficulty == ArcadeDifficulty.HARD) 2 else 1
            val aiMove = engine.chooseAiMove(depth)
            if (aiMove != null) {
                engine.makeMove(aiMove)
                boardVersion++
                onHitHaptic()
                if (engine.isCheckmate(true)) {
                    status = UiCopy.t(lang, "Checkmate — AI Wins", "চেকমেট — AI জয়ী")
                    gameOver = true
                } else {
                    status = if (engine.isInCheck(true)) UiCopy.t(lang, "Check!", "চেক!") else UiCopy.t(lang, "Your turn (White)", "আপনার চাল (সাদা)")
                }
            } else {
                status = UiCopy.t(lang, "Victory! AI has no moves.", "জয়!")
                gameOver = true
                onFinish(300)
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(status, fontFamily = SpatialDisplayFamily, color = AirCyan, fontWeight = FontWeight.Bold)
        val snap = remember(boardVersion) { engine.board.map { it.copyOf() } }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(VoidBlack),
        ) {
            for (r in 0..7) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    for (c in 0..7) {
                        val isLight = (r + c) % 2 == 0
                        val isSel = selected == (r to c)
                        val isTarget = (r to c) in legalTargets
                        val bg = when {
                            isSel -> SunriseGold.copy(alpha = 0.65f)
                            isTarget -> AirCyan.copy(alpha = 0.42f)
                            isLight -> Color(0xFF3E4C61)
                            else -> Color(0xFF1A2230)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(bg)
                                .clickable(enabled = !gameOver && engine.whiteToMove) {
                                    val cur = selected
                                    if (cur != null && (r to c) in legalTargets) {
                                        engine.makeMove(ChessEngine.Move(cur.first, cur.second, r, c))
                                        selected = null; legalTargets = emptySet(); boardVersion++
                                        onHitHaptic()
                                        if (engine.isCheckmate(false)) {
                                            status = UiCopy.t(lang, "Checkmate! You Win!", "চেকমেট! আপনি জয়ী!")
                                            gameOver = true; onFinish(400)
                                        } else {
                                            status = UiCopy.t(lang, "AI thinking...", "AI ভাবছে...")
                                        }
                                    } else {
                                        val ch = snap[r][c]
                                        if (engine.isWhite(ch)) {
                                            selected = r to c
                                            legalTargets = engine.legalMoves(true)
                                                .filter { it.r1 == r && it.c1 == c }
                                                .map { it.r2 to it.c2 }.toSet()
                                        } else {
                                            selected = null; legalTargets = emptySet()
                                        }
                                    }
                                },
                        ) {
                            Text(
                                text = chessGlyph(snap[r][c]),
                                fontSize = 26.sp,
                                color = if (engine.isWhite(snap[r][c])) IceWhite else Color(0xFF0A0D12),
                            )
                        }
                    }
                }
            }
        }
        Button(
            onClick = {
                engine.reset(); selected = null; legalTargets = emptySet(); gameOver = false
                status = UiCopy.t(lang, "Your turn (White)", "আপনার চাল (সাদা)"); boardVersion++
            },
            colors = ButtonDefaults.buttonColors(containerColor = AirCyan, contentColor = VoidBlack),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(UiCopy.t(lang, "New Game", "নতুন গেম"), fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun MemoryMatchGame(
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val icons = remember { listOf("🚀", "🌌", "🎮", "🔥", "🌊", "⚡", "🎯", "💎") }
    var deck by remember { mutableStateOf((icons + icons).shuffled()) }
    var matched by remember { mutableStateOf(setOf<Int>()) }
    var open by remember { mutableStateOf(listOf<Int>()) }
    var moves by remember { mutableIntStateOf(0) }

    LaunchedEffect(open) {
        if (open.size == 2) {
            delay(520L)
            if (deck[open[0]] == deck[open[1]]) {
                matched = matched + open
                onHitHaptic()
                if (matched.size == deck.size) {
                    onFinish((400 - moves * 12).coerceAtLeast(80))
                }
            }
            open = emptyList()
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${UiCopy.t(lang, "Moves", "চাল")}: $moves  •  ${matched.size / 2}/8", fontFamily = SpatialMonoFamily, color = AirCyan)
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (r in 0..3) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in 0..3) {
                        val idx = r * 4 + c
                        val shown = idx in matched || idx in open
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (shown) AirCyan.copy(alpha = 0.25f) else GlassSurfaceHigh,
                            border = BorderStroke(1.dp, if (idx in matched) EmeraldLive else GlassBorder),
                            modifier = Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(14.dp)).clickable(enabled = !shown && open.size < 2) {
                                open = open + idx
                                if (open.size == 2) moves++
                            },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(if (shown) deck[idx] else "?", fontSize = 30.sp, color = IceWhite)
                            }
                        }
                    }
                }
            }
        }
        Button(onClick = { deck = (icons + icons).shuffled(); matched = emptySet(); open = emptyList(); moves = 0 }, colors = ButtonDefaults.buttonColors(containerColor = AirCyan, contentColor = VoidBlack), modifier = Modifier.fillMaxWidth()) {
            Text(UiCopy.t(lang, "Shuffle Deck", "নতুন গেম"), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun FallingBlocksGame(
    difficulty: ArcadeDifficulty,
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val cols = 10
    val rows = 20
    val shapes = remember {
        listOf(
            listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0) to AirCyan,
            listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1) to SunriseGold,
            listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1) to AuroraViolet,
            listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1) to Color(0xFF42A5F5),
            listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1) to Color(0xFFFF9800),
            listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1) to EmeraldLive,
            listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1) to CoralAlert,
        )
    }
    var board by remember { mutableStateOf(List(rows) { MutableList(cols) { 0 } }) }
    var piece by remember { mutableStateOf(shapes[Random.nextInt(shapes.size)]) }
    var px by remember { mutableIntStateOf(3) }
    var py by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var lines by remember { mutableIntStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }

    fun valid(cells: List<Pair<Int, Int>>, nx: Int, ny: Int): Boolean = cells.all { (cx, cy) ->
        val x = nx + cx; val y = ny + cy
        x in 0 until cols && y in 0 until rows && board[y][x] == 0
    }

    fun lockAndSpawn() {
        val next = board.map { it.toMutableList() }.toMutableList()
        piece.first.forEach { (cx, cy) ->
            val x = px + cx; val y = py + cy
            if (y in 0 until rows && x in 0 until cols) next[y][x] = piece.second.toArgb()
        }
        val cleared = next.filterNot { row -> row.all { it != 0 } }.toMutableList()
        val removed = rows - cleared.size
        if (removed > 0) {
            lines += removed; score += removed * removed * 100
            repeat(removed) { cleared.add(0, MutableList(cols) { 0 }) }
            onHitHaptic()
        }
        board = cleared
        piece = shapes[Random.nextInt(shapes.size)]
        px = 3; py = 0
        if (!valid(piece.first, px, py)) { gameOver = true; onFinish(score) }
    }

    LaunchedEffect(gameOver) {
        while (!gameOver) {
            delay((520L / difficulty.multiplier).toLong().coerceAtLeast(180L))
            if (valid(piece.first, px, py + 1)) py++ else lockAndSpawn()
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${UiCopy.t(lang, "Score", "স্কোর")}: $score  •  ${UiCopy.t(lang, "Lines", "লাইন")}: $lines", fontFamily = SpatialMonoFamily, color = AirCyan)
        Box(Modifier.weight(1f).fillMaxWidth(0.75f).clip(RoundedCornerShape(14.dp))) {
            Canvas(Modifier.fillMaxSize()) {
                val cw = size.width / cols; val ch = size.height / rows
                drawRect(Color(0xFF0A0F1A))
                for (r in 0 until rows) for (c in 0 until cols) {
                    val col = board[r][c]
                    if (col != 0) drawRect(Color(col), Offset(c * cw + 1f, r * ch + 1f), Size(cw - 2f, ch - 2f))
                }
                piece.first.forEach { (cx, cy) ->
                    drawRect(piece.second, Offset((px + cx) * cw + 1f, (py + cy) * ch + 1f), Size(cw - 2f, ch - 2f))
                }
            }
            if (gameOver) GameOverCard(UiCopy.t(lang, "Topped Out!", "গেম শেষ!"), "$score • $lines lines", AirCyan) {
                board = List(rows) { MutableList(cols) { 0 } }; score = 0; lines = 0; gameOver = false; px = 3; py = 0
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { if (valid(piece.first, px - 1, py)) px-- }, Modifier.weight(1f)) { Text("◀") }
            Button(onClick = {
                val rot = piece.first.map { (cx, cy) -> (2 - cy) to cx }
                if (valid(rot, px, py)) piece = rot to piece.second
            }, Modifier.weight(1f)) { Text("↻") }
            Button(onClick = { while (valid(piece.first, px, py + 1)) py++; lockAndSpawn() }, Modifier.weight(1f)) { Text("▼") }
            Button(onClick = { if (valid(piece.first, px + 1, py)) px++ }, Modifier.weight(1f)) { Text("▶") }
        }
    }
}

@Composable
fun EscapeRoomGame(
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    var stage by remember { mutableIntStateOf(0) } // 0=wires, 1=cipher, 2=mirror, 3=escaped
    var cipherInput by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf(UiCopy.t(lang, "Cut the CYAN wire first!", "প্রথমে সায়ান তারটি কাটুন!")) }

    VrGlassCard(borderColor = AirCyan, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${UiCopy.t(lang, "Vault Escape", "ভল্ট এস্কেপ")}  •  ${stage + 1}/3", fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineSmall, color = IceWhite)
            Text(msg, color = SunriseGold, textAlign = TextAlign.Center)
            when (stage) {
                0 -> {
                    listOf("RED" to CoralAlert, "CYAN" to AirCyan, "GOLD" to SunriseGold).forEach { (name, col) ->
                        Button(
                            onClick = {
                                if (name == "CYAN") { stage = 1; msg = UiCopy.t(lang, "Enter cipher: 7 - 3 - 9", "কোড দিন: ৭ - ৩ - ৯"); onHitHaptic() }
                                else msg = UiCopy.t(lang, "Wrong wire — alarm!", "ভুল তার!")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = col, contentColor = VoidBlack),
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                        ) { Text("━━━ $name ━━━", fontWeight = FontWeight.Bold) }
                    }
                }
                1 -> {
                    Text(cipherInput.ifEmpty { "• • •" }, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.headlineMedium, color = EmeraldLive)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("3", "7", "9").forEach { d ->
                            Button(onClick = {
                                cipherInput += d
                                if (cipherInput == "739") { stage = 2; msg = UiCopy.t(lang, "Align the laser mirror to 45°!", "লেজার আয়না ৪৫° করুন!"); onHitHaptic() }
                                else if (cipherInput.length >= 3) { cipherInput = ""; msg = UiCopy.t(lang, "Wrong code — try 739", "ভুল কোড!") }
                            }) { Text(d, fontSize = 22.sp) }
                        }
                    }
                }
                2 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(15, 45, 75, 90).forEach { deg ->
                            Button(onClick = {
                                if (deg == 45) { stage = 3; onHitHaptic(); onFinish(350) }
                                else msg = UiCopy.t(lang, "Beam missed! Try another angle.", "রশ্মি লক্ষ্যভ্রষ্ট!")
                            }) { Text("$deg°") }
                        }
                    }
                }
                else -> {
                    Text(UiCopy.t(lang, "ESCAPED! +350 pts", "মুক্ত! +৩৫০ পয়েন্ট"), style = MaterialTheme.typography.headlineSmall, color = EmeraldLive, fontWeight = FontWeight.Bold)
                    Button(onClick = { stage = 0; cipherInput = ""; msg = UiCopy.t(lang, "Cut the CYAN wire first!", "প্রথমে সায়ান তারটি কাটুন!") }) { Text(UiCopy.t(lang, "Play Again", "আবার খেলুন")) }
                }
            }
        }
    }
}

@Composable
fun PhysicsSlingshotGame(
    onFinish: (Int) -> Unit,
    onHitHaptic: () -> Unit,
) {
    val lang = LocalLanguage.current
    val blocks = remember { mutableStateListOf<Offset>() }
    var score by remember { mutableIntStateOf(0) }
    var shots by remember { mutableIntStateOf(5) }
    var finished by remember { mutableStateOf(false) }

    fun spawnTower() {
        blocks.clear()
        for (row in 0 until 4) for (col in 0 until 3) blocks.add(Offset(0.36f + col * 0.14f, 0.72f - row * 0.12f))
        shots = 5; finished = false
    }
    LaunchedEffect(Unit) { spawnTower() }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${UiCopy.t(lang, "Shots", "শট")}: $shots", fontFamily = SpatialMonoFamily, color = SunriseGold)
            Text("${UiCopy.t(lang, "Score", "স্কোর")}: $score", fontFamily = SpatialMonoFamily, color = EmeraldLive, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).pointerInput(finished) {
            detectDragGestures(onDragEnd = {
                if (finished || shots <= 0) return@detectDragGestures
                shots--
                val knocked = (2 + Random.nextInt(3)).coerceAtMost(blocks.size)
                repeat(knocked) { if (blocks.isNotEmpty()) blocks.removeAt(blocks.lastIndex) }
                score += knocked * 45
                onHitHaptic()
                if (blocks.isEmpty() || shots <= 0) { finished = true; onFinish(score) }
            }) { _, _ -> }
        }) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                drawRect(Brush.verticalGradient(listOf(Color(0xFF1A2538), Color(0xFF0E131D))))
                drawRect(Color(0xFF3E4C5E), Offset(0f, h * 0.80f), Size(w, h * 0.20f))
                blocks.forEach { b ->
                    drawRect(SunriseGold, Offset(b.x * w - 28f, b.y * h - 22f), Size(56f, 44f))
                    drawRect(IceWhite.copy(alpha = 0.4f), Offset(b.x * w - 28f, b.y * h - 22f), Size(56f, 44f), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                }
            }
            if (finished) GameOverCard(UiCopy.t(lang, "Tower Toppled!", "টাওয়ার ধ্বংস!"), "$score", SunriseGold) { score = 0; spawnTower() }
        }
    }
}
