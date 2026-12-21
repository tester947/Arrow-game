package com.arrowescape.engine

/**
 * Immutable snapshot of which arrows are still on the board.
 * Pure game rules live here so the solver, verifier, generator and UI all
 * share exactly one definition of "can this arrow escape".
 */
class BoardState private constructor(
    val puzzle: Puzzle,
    private val grid: IntArray, // 0 = empty, otherwise arrow id
    val remaining: Set<Int>,
) {
    val size: Int get() = puzzle.boardSize
    val isCleared: Boolean get() = remaining.isEmpty()

    fun occupant(cell: Cell): Int? =
        if (cell.row !in 0 until size || cell.col !in 0 until size) null
        else grid[cell.row * size + cell.col].takeIf { it != 0 }

    /** First arrow standing in the way of [arrowId], or null when its path to the edge is clear. */
    fun blockerOf(arrowId: Int): Int? {
        val arrow = puzzle.arrow(arrowId)
        for (c in arrow.escapePath(size)) {
            val o = grid[c.row * size + c.col]
            if (o != 0) return o
        }
        return null
    }

    fun canEscape(arrowId: Int): Boolean = arrowId in remaining && blockerOf(arrowId) == null

    fun escapableArrows(): List<Int> = remaining.filter { blockerOf(it) == null }.sorted()

    fun remove(arrowId: Int): BoardState {
        require(arrowId in remaining) { "Arrow $arrowId is not on the board" }
        val g = grid.copyOf()
        puzzle.arrow(arrowId).cells().forEach { g[it.row * size + it.col] = 0 }
        return BoardState(puzzle, g, remaining - arrowId)
    }

    fun restore(arrowId: Int): BoardState {
        require(arrowId !in remaining) { "Arrow $arrowId is already on the board" }
        val g = grid.copyOf()
        puzzle.arrow(arrowId).cells().forEach { g[it.row * size + it.col] = arrowId }
        return BoardState(puzzle, g, remaining + arrowId)
    }

    companion object {
        /** Builds the initial state. Throws if the puzzle is structurally invalid. */
        fun initial(puzzle: Puzzle): BoardState {
            val n = puzzle.boardSize
            val g = IntArray(n * n)
            for (a in puzzle.arrows) {
                require(a.id > 0) { "Arrow ids must be positive" }
                for (c in a.cells()) {
                    require(c.row in 0 until n && c.col in 0 until n) { "Arrow ${a.id} is outside the board" }
                    require(g[c.row * n + c.col] == 0) { "Arrow ${a.id} overlaps arrow ${g[c.row * n + c.col]}" }
                    g[c.row * n + c.col] = a.id
                }
            }
            return BoardState(puzzle, g, puzzle.arrows.map { it.id }.toSet())
        }
    }
}

object Scoring {
    const val MAX_MISTAKES = 3

    /** 3 stars for a flawless clear, minus one per mistake. A clear always earns at least 1 star. */
    fun stars(mistakes: Int): Int = (3 - mistakes).coerceIn(1, 3)

    /** Coins granted for completing a level. Replays only pay for newly earned stars. */
    fun coinsFor(stars: Int, previousStars: Int?): Int =
        if (previousStars == null) 10 + 5 * stars else 5 * (stars - previousStars).coerceAtLeast(0)
}
