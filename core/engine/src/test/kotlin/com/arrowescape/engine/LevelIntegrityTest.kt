package com.arrowescape.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Release gate: loads, validates, solves and replays EVERY shipped level.
 * `verified: true` in the manifest is never trusted on its own.
 */
class LevelIntegrityTest {
    private val dir = File(System.getProperty("levels.dir") ?: "../../app/src/main/assets/levels")
    private val catalogue = LevelCatalogue { File(dir, it).readText() }

    @Test
    fun allPublishedLevelsMustBeSolvable() {
        val levels = catalogue.loadAll()
        assertTrue("expected at least 1000 levels, got ${levels.size}", levels.size >= 1000)

        levels.forEach { puzzle ->
            assertTrue(
                "Invalid board: ${puzzle.id} ${PuzzleVerifier.problems(puzzle)}",
                PuzzleVerifier.isStructurallyValid(puzzle),
            )
            val solution = PuzzleSolver().solve(puzzle)
            assertNotNull("Unsolvable: ${puzzle.id}", solution)
            assertEquals(puzzle.arrows.size, solution!!.size)
            assertTrue("Invalid solution: ${puzzle.id}", PuzzleVerifier.replay(puzzle, solution))
        }
    }

    @Test
    fun manifestIsConsistent() {
        val m = catalogue.manifest
        assertEquals(m.totalLevels, m.levels.size)
        val ids = m.levels.map { it.id }
        assertEquals("duplicate level ids", ids.size, ids.toSet().size)
        assertEquals("levels must be numbered 1..N without gaps", (1..m.levels.size).toList(), ids)
        m.levels.forEach { e ->
            assertTrue("missing file ${e.file}", File(dir, e.file).isFile)
            assertTrue("unverified ${e.id}", e.verified)
            val p = catalogue.load(e.id)
            assertEquals("file ${e.file} has wrong id", e.id, p.id)
        }
        val onDisk = dir.walkTopDown().filter { it.isFile && it.name.startsWith("level_") }.count()
        assertEquals("orphan level files", m.levels.size, onDisk)
    }

    @Test
    fun progressionIsMonotonic() {
        val levels = catalogue.loadAll()
        levels.zipWithNext().forEach { (a, b) ->
            assertTrue("board shrinks between ${a.id} and ${b.id}", b.boardSize >= a.boardSize)
            assertTrue("difficulty goes backwards at ${b.id}", b.difficulty.ordinal >= a.difficulty.ordinal)
        }
        assertEquals((8..12).toSet(), levels.map { it.boardSize }.toSet())
        levels.forEach { assertEquals("level ${it.id} section", Campaign.sectionFor(it.id).difficulty, it.difficulty) }
    }

    @Test
    fun catalogueMatchesGenerator() {
        // Spot-check that the shipped files are reproducible from seed + generator version.
        val gen = PuzzleGenerator()
        for (id in listOf(1, 2, 100, 101, 333, 551, 800, 999, 1000)) {
            val shipped = catalogue.load(id)
            val regenerated = gen.generate(id, shipped.difficulty, shipped.seed, Campaign.configFor(id), shipped.generatorVersion)
            assertEquals("level $id drifted from its seed", shipped, regenerated)
        }
    }
}
