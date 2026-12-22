package com.arrowescape.engine

/**
 * Depth-first search with backtracking over removal orders.
 *
 * Visited dead-end states are memoised (keyed by the set of remaining arrows) and the
 * search is bounded by [maxNodes] so a pathological board can never hang the CI or the
 * device. In this game removing an arrow never blocks another, so the first branch
 * explored normally succeeds; backtracking exists to stay correct for any rule variant.
 */
class PuzzleSolver(private val maxNodes: Int = 200_000) {
    class SearchLimitExceeded : RuntimeException("Solver node budget exceeded")

    private var nodes = 0
    private val dead = HashSet<Set<Int>>()

    fun solve(puzzle: Puzzle): List<Int>? = solveFrom(BoardState.initial(puzzle))

    fun solveFrom(state: BoardState): List<Int>? {
        nodes = 0
        dead.clear()
        val path = ArrayList<Int>(state.remaining.size)
        return if (dfs(state, path)) path else null
    }

    private fun dfs(state: BoardState, path: MutableList<Int>): Boolean {
        if (state.isCleared) return true
        if (state.remaining in dead) return false
        if (++nodes > maxNodes) throw SearchLimitExceeded()
        for (id in state.escapableArrows()) {
            path.add(id)
            if (dfs(state.remove(id), path)) return true
            path.removeAt(path.lastIndex)
        }
        dead.add(state.remaining)
        return false
    }
}
