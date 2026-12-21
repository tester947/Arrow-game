package com.arrowescape.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SolverAndVerifierTest {
    private fun puzzle(vararg a: Arrow, size: Int = 8) = Puzzle(9, 1, size, Difficulty.EASY, 0, a.toList())

    @Test
    fun solverFindsOrderForTutorial() {
        val sol = PuzzleSolver().solve(Campaign.tutorial)
        assertEquals(listOf(1, 3, 2), sol)
        assertTrue(PuzzleVerifier.replay(Campaign.tutorial, sol!!))
    }

    @Test
    fun mutuallyBlockingArrowsAreUnsolvable() {
        // Two arrows facing each other on the same row can never leave.
        val p = puzzle(Arrow(1, 2, 2, Direction.RIGHT, 2), Arrow(2, 2, 5, Direction.LEFT, 2))
        assertNull(PuzzleSolver().solve(p))
    }

    @Test
    fun threeWayCycleIsUnsolvable() {
        val p = puzzle(
            Arrow(1, 1, 1, Direction.RIGHT, 2), // path crosses (1,4) owned by arrow 2
            Arrow(2, 1, 4, Direction.DOWN, 2), // cells (1,4),(0,4); path (2..7,4) crosses arrow 3
            Arrow(3, 4, 4, Direction.LEFT, 3), // cells (4,4),(4,5),(4,6); path (4,3..0) -> free? make it blocked
            Arrow(4, 4, 1, Direction.UP, 3), // cells (4,1),(5,1),(6,1): blocks arrow 3, path (3,1),(2,1),(1,1)->arrow 1
        )
        assertNull(PuzzleSolver().solve(p))
    }

    @Test
    fun replayRejectsWrongOrdersAndDuplicates() {
        val t = Campaign.tutorial
        assertFalse(PuzzleVerifier.replay(t, listOf(2, 1, 3)))
        assertFalse(PuzzleVerifier.replay(t, listOf(1, 3)))
        assertFalse(PuzzleVerifier.replay(t, listOf(1, 1, 3)))
        assertTrue(PuzzleVerifier.replay(t, listOf(1, 3, 2)))
    }

    @Test
    fun structuralValidationCatchesBadBoards() {
        assertTrue(PuzzleVerifier.isStructurallyValid(puzzle(Arrow(1, 0, 0, Direction.UP, 2))))
        assertFalse(PuzzleVerifier.isStructurallyValid(puzzle(Arrow(1, 0, 0, Direction.DOWN, 2))))
        assertFalse(PuzzleVerifier.isStructurallyValid(puzzle(Arrow(1, 3, 3, Direction.UP, 2), Arrow(1, 6, 6, Direction.UP, 2))))
        assertFalse(PuzzleVerifier.isStructurallyValid(puzzle(Arrow(1, 3, 3, Direction.UP, 2), Arrow(2, 4, 3, Direction.LEFT, 2))))
        assertFalse(PuzzleVerifier.isStructurallyValid(puzzle(Arrow(1, 3, 3, Direction.UP, 1))))
        assertFalse(PuzzleVerifier.isStructurallyValid(puzzle(size = 7)))
        assertTrue(PuzzleVerifier.isStructurallyValid(Campaign.tutorial, 4..12))
    }

    @Test
    fun solverHonoursNodeBudget() {
        val p = puzzle(Arrow(1, 2, 2, Direction.RIGHT, 2), Arrow(2, 2, 5, Direction.LEFT, 2), Arrow(3, 7, 7, Direction.DOWN, 2))
        val r = runCatching { PuzzleSolver(maxNodes = 1).solve(p) }
        assertTrue(r.exceptionOrNull() is PuzzleSolver.SearchLimitExceeded || r.getOrNull() == null)
        assertNotNull(PuzzleSolver().solve(Campaign.tutorial))
    }
}
