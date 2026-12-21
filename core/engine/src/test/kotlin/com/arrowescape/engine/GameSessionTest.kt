package com.arrowescape.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSessionTest {
    private val tutorial = Campaign.tutorial

    @Test
    fun tapFreeArrowEscapesAndCountsMove() {
        val g = GameSession(tutorial)
        assertEquals(TapResult.Escaped(1), g.tap(1))
        assertEquals(1, g.moves)
        assertEquals(2, g.remainingCount)
    }

    @Test
    fun tapBlockedArrowStaysAndCountsMistake() {
        val g = GameSession(tutorial)
        val r = g.tap(3)
        assertTrue(r is TapResult.Blocked)
        assertEquals(1, (r as TapResult.Blocked).blockerId)
        assertEquals(1, g.mistakes)
        assertEquals(3, g.remainingCount)
    }

    @Test
    fun clearingAllArrowsWins() {
        val g = GameSession(tutorial)
        listOf(1, 3, 2).forEach { assertTrue(g.tap(it) is TapResult.Escaped) }
        assertEquals(GameStatus.WON, g.status)
        assertEquals(3, g.stars)
        assertEquals(TapResult.Ignored, g.tap(1))
        assertFalse(g.canUndo)
    }

    @Test
    fun threeMistakesFail_andUndoTakesBackTheLosingTap() {
        val g = GameSession(tutorial)
        repeat(3) { g.tap(2) }
        assertEquals(GameStatus.FAILED, g.status)
        assertEquals(TapResult.Ignored, g.tap(1))
        assertTrue(g.undo())
        assertEquals(GameStatus.PLAYING, g.status)
        assertEquals(2, g.mistakes)
    }

    @Test
    fun undoRestoresPreviousState() {
        val g = GameSession(tutorial)
        g.tap(1)
        g.tap(3)
        assertTrue(g.undo())
        assertEquals(setOf(2, 3), g.state.remaining)
        assertEquals(1, g.moves)
        assertTrue(g.undo())
        assertEquals(setOf(1, 2, 3), g.state.remaining)
        assertFalse(g.undo())
    }

    @Test
    fun restartRestoresInitialState() {
        val g = GameSession(tutorial)
        g.tap(1); g.tap(2); g.tap(3)
        g.restart()
        assertEquals(setOf(1, 2, 3), g.state.remaining)
        assertEquals(0, g.moves)
        assertEquals(0, g.mistakes)
        assertEquals(GameStatus.PLAYING, g.status)
    }

    @Test
    fun hintAlwaysPointsAtAnEscapableArrow() {
        val g = GameSession(tutorial)
        while (g.status == GameStatus.PLAYING) {
            assertNotNull(g.hint(consume = false))
            val h = g.hint()!!
            assertTrue(g.state.canEscape(h.arrowId))
            assertTrue(h.explanation.isNotBlank())
            g.tap(h.arrowId)
        }
        assertEquals(GameStatus.WON, g.status)
        assertEquals(3, g.hintsUsed)
    }

    @Test
    fun hintsFollowedToTheEndSolveGeneratedBoards() {
        val gen = PuzzleGenerator()
        for (id in listOf(1, 150, 400, 700, 950)) {
            val p = gen.generate(id, Campaign.sectionFor(id).difficulty, Campaign.seedFor(id), Campaign.configFor(id))
            val g = GameSession(p)
            while (g.status == GameStatus.PLAYING) g.tap(g.hint()!!.arrowId)
            assertEquals("level $id", GameStatus.WON, g.status)
            assertEquals(p.arrows.size, g.moves)
        }
    }
}
