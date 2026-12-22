package com.arrowescape.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private fun puzzle(vararg arrows: Arrow, size: Int = 8) =
        Puzzle(1, 1, size, Difficulty.BEGINNER, 0, arrows.toList())

    @Test
    fun arrowCellsExtendBehindHead() {
        val a = Arrow(1, 3, 3, Direction.RIGHT, 3)
        assertEquals(listOf(Cell(3, 3), Cell(3, 2), Cell(3, 1)), a.cells())
        val up = Arrow(2, 2, 5, Direction.UP, 2)
        assertEquals(listOf(Cell(2, 5), Cell(3, 5)), up.cells())
    }

    @Test
    fun escapePathRunsFromHeadToEdgeInEveryDirection() {
        assertEquals(listOf(Cell(3, 4), Cell(3, 5)), Arrow(1, 3, 3, Direction.RIGHT, 2).escapePath(6))
        assertEquals(listOf(Cell(1, 2), Cell(0, 2)), Arrow(1, 2, 2, Direction.UP, 2).escapePath(6))
        assertEquals(listOf(Cell(4, 1), Cell(5, 1)), Arrow(1, 3, 1, Direction.DOWN, 2).escapePath(6))
        assertEquals(listOf(Cell(2, 0)), Arrow(1, 2, 1, Direction.LEFT, 2).escapePath(6))
        assertTrue(Arrow(1, 0, 0, Direction.LEFT, 2).escapePath(6).isEmpty())
    }

    @Test
    fun clearPathEscapes_blockedPathDoesNot() {
        val free = Arrow(1, 1, 7, Direction.RIGHT, 2)
        val blocked = Arrow(2, 1, 3, Direction.RIGHT, 2) // path crosses (1,6),(1,7)
        val s = BoardState.initial(puzzle(free, blocked))
        assertTrue(s.canEscape(1))
        assertFalse(s.canEscape(2))
        assertEquals(1, s.blockerOf(2))
        assertNull(s.blockerOf(1))
        assertTrue(s.remove(1).canEscape(2))
    }

    @Test
    fun collisionWithPerpendicularArrowBlocks() {
        val vertical = Arrow(1, 4, 5, Direction.DOWN, 3) // cells (4,5),(3,5),(2,5)
        val horizontal = Arrow(2, 3, 2, Direction.RIGHT, 2) // path (3,3),(3,4),(3,5)...
        val s = BoardState.initial(puzzle(vertical, horizontal))
        assertEquals(1, s.blockerOf(2))
    }

    @Test
    fun removeAndRestoreAreInverse() {
        val p = puzzle(Arrow(1, 0, 0, Direction.UP, 2), Arrow(2, 5, 5, Direction.LEFT, 3))
        val s0 = BoardState.initial(p)
        val s1 = s0.remove(2).restore(2)
        assertEquals(s0.remaining, s1.remaining)
        for (r in 0 until 8) for (c in 0 until 8) assertEquals(s0.occupant(Cell(r, c)), s1.occupant(Cell(r, c)))
    }

    @Test
    fun overlappingOrOutOfBoundsArrowsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            BoardState.initial(puzzle(Arrow(1, 2, 2, Direction.UP, 2), Arrow(2, 3, 2, Direction.RIGHT, 2)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BoardState.initial(puzzle(Arrow(1, 0, 0, Direction.DOWN, 2)))
        }
    }

    @Test
    fun scoringStarsAndCoins() {
        assertEquals(3, Scoring.stars(0))
        assertEquals(2, Scoring.stars(1))
        assertEquals(1, Scoring.stars(2))
        assertEquals(1, Scoring.stars(5))
        assertEquals(25, Scoring.coinsFor(3, null))
        assertEquals(15, Scoring.coinsFor(1, null))
        assertEquals(10, Scoring.coinsFor(3, 1))
        assertEquals(0, Scoring.coinsFor(2, 3))
    }
}
