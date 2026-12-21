package com.arrowescape.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratorStressTest {
    private val gen = PuzzleGenerator()

    private fun check(p: Puzzle, size: Int) {
        assertEquals(size, p.boardSize)
        assertTrue(PuzzleVerifier.problems(p).toString(), PuzzleVerifier.isStructurallyValid(p))
        val sol = PuzzleSolver().solve(p)
        assertNotNull(sol)
        sol!!
        assertEquals(p.arrows.size, sol.size)
        assertTrue(PuzzleVerifier.replay(p, sol))
    }

    @Test
    fun everyBoardSizeFrom8To12WithManySeeds() {
        for (size in 8..12) for (seed in 0L until 60L) {
            val p = gen.generate(seed.toInt(), Difficulty.MEDIUM, seed * 31 + size, GeneratorConfig(boardSize = size))
            check(p, size)
        }
    }

    @Test
    fun minimumAndMaximumArrowLengths() {
        for (size in 8..12) {
            val short = gen.generate(1, Difficulty.EASY, 7L + size, GeneratorConfig(size, minLength = 2, maxLength = 2))
            check(short, size)
            assertTrue(short.arrows.all { it.length == 2 })
            val long = gen.generate(2, Difficulty.EXPERT, 11L + size, GeneratorConfig(size, minLength = 6, maxLength = 6, targetFill = 0.5))
            check(long, size)
            assertTrue(long.arrows.all { it.length == 6 })
        }
    }

    @Test
    fun denseAndSparseBoards() {
        for (size in 8..12) {
            val sparse = gen.generate(3, Difficulty.BEGINNER, 99L * size, GeneratorConfig(size, targetFill = 0.2))
            check(sparse, size)
            val dense = gen.generate(4, Difficulty.EXPERT, 77L * size, GeneratorConfig(size, targetFill = 1.0, densifyAttempts = 600, tangleBias = 1.5))
            check(dense, size)
            val fill = dense.arrows.sumOf { it.length }.toDouble() / (size * size)
            assertTrue("dense fill $fill", fill > 0.8)
        }
    }

    @Test
    fun boardsUsuallyAllowMultipleSolutionSequences() {
        var multi = 0
        repeat(40) { seed ->
            val p = gen.generate(seed, Difficulty.MEDIUM, seed.toLong(), GeneratorConfig(10))
            if (BoardState.initial(p).escapableArrows().size > 1) multi++
        }
        assertTrue(multi > 30)
    }

    @Test
    fun generationIsDeterministicForASeed() {
        val a = gen.generate(5, Difficulty.HARD, 1234, Campaign.configFor(600))
        val b = gen.generate(5, Difficulty.HARD, 1234, Campaign.configFor(600))
        assertEquals(a, b)
    }

    @Test
    fun timeoutIsReported() {
        var t = 0L
        val slowClock = PuzzleGenerator { t.also { t += 10_000 } }
        assertThrows(GenerationTimeoutException::class.java) {
            slowClock.generate(1, Difficulty.EASY, 1, GeneratorConfig(8, timeoutMillis = 1))
        }
    }

    @Test
    fun impossibleConfigIsRejectedNotReturned() {
        // Arrows longer than the board can never be placed: generator must refuse.
        assertThrows(GenerationTimeoutException::class.java) {
            gen.generate(1, Difficulty.EASY, 1, GeneratorConfig(8, minLength = 9, maxLength = 9, maxRetries = 3))
        }
    }

    @Test
    fun dailyChallengesForAYearAreValid() {
        for (day in 20_000L until 20_365L) {
            val cfg = Campaign.dailyConfig(day)
            check(gen.generate(day.toInt(), Difficulty.DAILY, Campaign.dailySeed(day), cfg), cfg.boardSize)
        }
    }
}
