package com.arrowescape.engine

import kotlin.random.Random

data class GeneratorConfig(
    val boardSize: Int,
    val minLength: Int = 2,
    val maxLength: Int = 4,
    /** Fraction of board cells to cover with arrows (0..1). Generation stops earlier if no legal placement remains. */
    val targetFill: Double = 0.7,
    /** Bias toward placements that sit in the escape path of existing arrows, which makes ordering matter more. */
    val tangleBias: Double = 0.5,
    /**
     * After reverse construction, try to fill remaining gaps with extra arrows whose
     * paths may cross other arrows. Each addition is kept only if the board stays
     * solvable, which yields denser boards with longer dependency chains.
     */
    val densifyAttempts: Int = 0,
    val maxRetries: Int = 50,
    val timeoutMillis: Long = 5_000,
)

class GenerationTimeoutException(message: String) : RuntimeException(message)

/**
 * Reverse-construction generator (see docs/game-rules.md).
 *
 * Arrows are inserted in reverse removal order. A new arrow is only accepted if its
 * cells are free and its escape path does not cross any already-inserted arrow, so the
 * reversed insertion order is a known valid solution. Every candidate board is then
 * checked by the independent [PuzzleSolver] and [PuzzleVerifier.replay]; any failure
 * rejects the board and a new attempt is made with a derived seed.
 */
class PuzzleGenerator(private val clock: () -> Long = System::currentTimeMillis) {

    fun generate(
        id: Int,
        difficulty: Difficulty,
        seed: Long,
        config: GeneratorConfig,
        generatorVersion: Int = GENERATOR_VERSION,
    ): Puzzle {
        val deadline = clock() + config.timeoutMillis
        repeat(config.maxRetries) { attempt ->
            if (clock() > deadline) throw GenerationTimeoutException("Level $id: generator timed out after $attempt attempts")
            val attemptSeed = seed + attempt * 1_000_003L
            val puzzle = build(id, difficulty, seed, attemptSeed, config, generatorVersion) ?: return@repeat
            if (!PuzzleVerifier.isStructurallyValid(puzzle, 1..64)) return@repeat
            val solution = runCatching { PuzzleSolver().solve(puzzle) }.getOrNull() ?: return@repeat
            if (PuzzleVerifier.replay(puzzle, solution)) return puzzle
        }
        throw GenerationTimeoutException("Level $id: no valid board after ${config.maxRetries} attempts")
    }

    private fun build(
        id: Int,
        difficulty: Difficulty,
        seed: Long,
        attemptSeed: Long,
        config: GeneratorConfig,
        generatorVersion: Int,
    ): Puzzle? {
        val n = config.boardSize
        val rnd = Random(attemptSeed)
        val grid = IntArray(n * n)
        val inPath = IntArray(n * n) // how many placed arrows must travel through each cell
        val placed = ArrayList<Arrow>()
        val target = (n * n * config.targetFill).toInt()
        var filled = 0

        while (filled < target) {
            val candidates = ArrayList<Arrow>()
            val weights = ArrayList<Double>()
            for (r in 0 until n) for (c in 0 until n) {
                if (grid[r * n + c] != 0) continue
                for (d in Direction.entries) {
                    // Escape path from (r,c) must be empty of already placed arrows.
                    var clear = true
                    var rr = r + d.dRow
                    var cc = c + d.dCol
                    while (rr in 0 until n && cc in 0 until n) {
                        if (grid[rr * n + cc] != 0) { clear = false; break }
                        rr += d.dRow; cc += d.dCol
                    }
                    if (!clear) continue
                    for (len in config.minLength..config.maxLength) {
                        val tr = r - d.dRow * (len - 1)
                        val tc = c - d.dCol * (len - 1)
                        if (tr !in 0 until n || tc !in 0 until n) break
                        var ok = true
                        var tangle = 0
                        for (k in 0 until len) {
                            val idx = (r - d.dRow * k) * n + (c - d.dCol * k)
                            if (grid[idx] != 0) { ok = false; break }
                            tangle += inPath[idx]
                        }
                        if (!ok) break
                        candidates += Arrow(0, r, c, d, len)
                        weights += (1.0 + len * 0.25) * Math.pow(1.0 + tangle, config.tangleBias * 2.0)
                    }
                }
            }
            if (candidates.isEmpty()) break
            val pick = weightedPick(rnd, weights)
            val chosen = candidates[pick].copy(id = placed.size + 1)
            for (cell in chosen.cells()) grid[cell.row * n + cell.col] = chosen.id
            for (cell in chosen.escapePath(n)) inPath[cell.row * n + cell.col]++
            placed += chosen
            filled += chosen.length
        }
        if (placed.size < 2) return null
        densify(n, rnd, grid, placed, config)

        // Renumber arrows in reading order so ids do not leak the intended solution order.
        val ordered = placed.sortedWith(compareBy({ it.row }, { it.col }))
        val arrows = ordered.mapIndexed { i, a -> a.copy(id = i + 1) }
        return Puzzle(id, generatorVersion, n, difficulty, seed, arrows)
    }

    private fun densify(n: Int, rnd: Random, grid: IntArray, placed: MutableList<Arrow>, config: GeneratorConfig) {
        repeat(config.densifyAttempts) {
            val empty = (0 until n * n).filter { grid[it] == 0 }
            if (empty.isEmpty()) return
            val start = empty[rnd.nextInt(empty.size)]
            val d = Direction.entries[rnd.nextInt(4)]
            val len = config.minLength + rnd.nextInt(config.maxLength - config.minLength + 1)
            val r = start / n
            val c = start % n
            val candidate = Arrow(placed.size + 1, r, c, d, len)
            val cells = candidate.cells()
            if (cells.any { it.row !in 0 until n || it.col !in 0 until n || grid[it.row * n + it.col] != 0 }) return@repeat
            val trial = Puzzle(0, 0, n, Difficulty.DAILY, 0, placed + candidate)
            if (isSolvableGreedy(trial)) {
                placed += candidate
                cells.forEach { grid[it.row * n + it.col] = candidate.id }
            }
        }
    }

    /** Removing an arrow never blocks another, so repeatedly removing any free arrow decides solvability. */
    private fun isSolvableGreedy(p: Puzzle): Boolean {
        var s = BoardState.initial(p)
        while (!s.isCleared) {
            val next = s.remaining.firstOrNull { s.blockerOf(it) == null } ?: return false
            s = s.remove(next)
        }
        return true
    }

    private fun weightedPick(rnd: Random, weights: List<Double>): Int {
        val total = weights.sum()
        var x = rnd.nextDouble() * total
        for (i in weights.indices) {
            x -= weights[i]
            if (x <= 0) return i
        }
        return weights.lastIndex
    }

    companion object {
        const val GENERATOR_VERSION = 1
    }
}
