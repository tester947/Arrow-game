package com.arrowescape.engine

object PuzzleVerifier {
    const val MIN_BOARD = 8
    const val MAX_BOARD = 12
    const val MIN_ARROW_LENGTH = 2
    const val MAX_ARROW_LENGTH = 6

    /** Lists every structural problem; an empty list means the board is valid. */
    fun problems(puzzle: Puzzle, sizes: IntRange = MIN_BOARD..MAX_BOARD): List<String> {
        val p = mutableListOf<String>()
        val n = puzzle.boardSize
        if (n !in sizes) p += "board size $n outside $sizes"
        if (puzzle.arrows.isEmpty()) p += "no arrows"
        val ids = puzzle.arrows.map { it.id }
        if (ids.toSet().size != ids.size) p += "duplicate arrow ids"
        if (ids.any { it <= 0 }) p += "non-positive arrow id"
        val seen = HashMap<Cell, Int>()
        for (a in puzzle.arrows) {
            if (a.length !in MIN_ARROW_LENGTH..MAX_ARROW_LENGTH) p += "arrow ${a.id} length ${a.length}"
            for (c in a.cells()) {
                if (c.row !in 0 until n || c.col !in 0 until n) {
                    p += "arrow ${a.id} cell $c outside board"
                } else {
                    seen.put(c, a.id)?.let { other -> p += "arrow ${a.id} overlaps arrow $other at $c" }
                }
            }
        }
        return p
    }

    fun isStructurallyValid(puzzle: Puzzle, sizes: IntRange = MIN_BOARD..MAX_BOARD): Boolean =
        problems(puzzle, sizes).isEmpty()

    /** Re-plays [solution] from the initial board using the game rules; true only if every arrow escapes exactly once. */
    fun replay(puzzle: Puzzle, solution: List<Int>): Boolean {
        if (solution.size != puzzle.arrows.size || solution.toSet().size != solution.size) return false
        var state = runCatching { BoardState.initial(puzzle) }.getOrElse { return false }
        for (id in solution) {
            if (!state.canEscape(id)) return false
            state = state.remove(id)
        }
        return state.isCleared
    }
}
