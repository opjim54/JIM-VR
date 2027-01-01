package com.example

import com.example.core.PlacesCatalog
import com.example.core.VrGameCatalog
import com.example.engine.VoiceAction
import com.example.engine.VoiceCommandParser
import com.example.ui.games.BowlingScoreEngine
import com.example.ui.games.ChessEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GamesAndCatalogTests {

    @Test
    fun bowlingPerfectGameScores300() {
        val engine = BowlingScoreEngine()
        repeat(12) { engine.recordRoll(10) }
        assertTrue(engine.isComplete())
        assertEquals(300, engine.totalScore())
    }

    @Test
    fun bowlingGutterGameScores0() {
        val engine = BowlingScoreEngine()
        repeat(20) { engine.recordRoll(0) }
        assertTrue(engine.isComplete())
        assertEquals(0, engine.totalScore())
    }

    @Test
    fun bowlingAllSparesOfFiveScores150() {
        val engine = BowlingScoreEngine()
        repeat(21) { engine.recordRoll(5) }
        assertTrue(engine.isComplete())
        assertEquals(150, engine.totalScore())
    }

    @Test
    fun bowlingSpareBonusAndOpenFrame() {
        val engine = BowlingScoreEngine()
        engine.recordRoll(7)
        engine.recordRoll(3) // spare
        engine.recordRoll(4)
        engine.recordRoll(2) // open (6)
        val frames = engine.frameScores()
        assertEquals(14, frames[0])
        assertEquals(20, frames[1])
        assertFalse(engine.isComplete())
    }

    @Test
    fun chessOpeningMovesAndFoolsMate() {
        val chess = ChessEngine()
        assertEquals(20, chess.legalMoves(true).size)
        assertTrue(chess.makeMove(ChessEngine.Move(6, 5, 5, 5))) // f2-f3
        assertTrue(chess.makeMove(ChessEngine.Move(1, 4, 3, 4))) // e7-e5
        assertTrue(chess.makeMove(ChessEngine.Move(6, 6, 4, 6))) // g2-g4
        assertTrue(chess.makeMove(ChessEngine.Move(0, 3, 4, 7))) // Qd8-h4#
        assertTrue(chess.isCheckmate(true))
    }

    @Test
    fun chessAiFindsValidMove() {
        val chess = ChessEngine()
        val m = chess.chooseAiMove(depth = 1)
        assertNotNull(m)
        assertTrue(chess.makeMove(m!!))
    }

    @Test
    fun placesCatalogHasAll20UniqueEnvironments() {
        assertEquals(20, PlacesCatalog.count)
        assertEquals(20, PlacesCatalog.all.map { it.env.key }.toSet().size)
    }

    @Test
    fun gameCatalogPreservesAll49LegacyIdsAndAdds7Flagships() {
        val legacyIds = setOf(
            "kopa", "rhythm", "fruit", "orbs", "drumboat", "fittargets", "neonrail",
            "slowtime", "drones", "boxing", "shapewall", "zombieyard", "saber", "spells",
            "skeet", "paintball", "archery", "slingshot", "golf", "pingpong", "basketball",
            "bowling", "darts", "dodgeball", "domeracket", "fishing", "plank", "climb",
            "pipeclimb", "macacada", "babuino", "zerog", "kayak", "wingsuit", "tableracing",
            "diorama", "bomb", "spydesk", "pieces", "cubes", "fallingblocks", "tinytown",
            "dungeon", "jewelthief", "expediente", "modelos", "atelie", "sketch", "encontro",
        )
        val present = VrGameCatalog.all.map { it.id }.toSet()
        assertTrue(present.containsAll(legacyIds))
        assertTrue(present.containsAll(setOf("chess", "drone_sim", "space_shooter", "flying_sim", "memory_puzzle", "escape_room", "physics_puzzle")))
        assertEquals(VrGameCatalog.all.size, present.size)
    }

    @Test
    fun voiceCommandParserRecognizesCoreActions() {
        assertTrue(VoiceCommandParser.parse("open cinema") is VoiceAction.OpenDestination)
        assertTrue(VoiceCommandParser.parse("bangla") is VoiceAction.SetLanguage)
        assertTrue(VoiceCommandParser.parse("record") is VoiceAction.ToggleRecording)
    }
}
