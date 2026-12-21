package com.arrowescape.engine

enum class GameStatus { PLAYING, WON, FAILED }

sealed interface TapResult {
    data class Escaped(val arrowId: Int) : TapResult
    data class Blocked(val arrowId: Int, val blockerId: Int) : TapResult
    data object Ignored : TapResult
}

data class Hint(val arrowId: Int, val pathLength: Int, val explanation: String)

/**
 * Mutable game session for one level: moves, mistakes, undo history and win/fail state.
 * Not thread-safe; the UI layer drives it from the main thread.
 */
class GameSession(val puzzle: Puzzle, val maxMistakes: Int = Scoring.MAX_MISTAKES) {
    private sealed interface Event {
        data class Escape(val arrowId: Int) : Event
        data class Mistake(val arrowId: Int) : Event
    }

    private val history = ArrayDeque<Event>()

    var state: BoardState = BoardState.initial(puzzle)
        private set
    var moves: Int = 0
        private set
    var mistakes: Int = 0
        private set
    var hintsUsed: Int = 0
        private set
    var undosUsed: Int = 0
        private set

    val status: GameStatus
        get() = when {
            state.isCleared -> GameStatus.WON
            mistakes >= maxMistakes -> GameStatus.FAILED
            else -> GameStatus.PLAYING
        }

    val canUndo: Boolean get() = history.isNotEmpty() && status != GameStatus.WON
    val stars: Int get() = Scoring.stars(mistakes)
    val remainingCount: Int get() = state.remaining.size

    fun tap(arrowId: Int): TapResult {
        if (status != GameStatus.PLAYING || arrowId !in state.remaining) return TapResult.Ignored
        val blocker = state.blockerOf(arrowId)
        return if (blocker == null) {
            state = state.remove(arrowId)
            moves++
            history.addLast(Event.Escape(arrowId))
            TapResult.Escaped(arrowId)
        } else {
            mistakes++
            history.addLast(Event.Mistake(arrowId))
            TapResult.Blocked(arrowId, blocker)
        }
    }

    /** Undoes the most recent escape or mistake. Works after a failure to take back the losing tap. */
    fun undo(): Boolean {
        if (!canUndo) return false
        when (val e = history.removeLast()) {
            is Event.Escape -> {
                state = state.restore(e.arrowId)
                moves--
            }
            is Event.Mistake -> mistakes--
        }
        undosUsed++
        return true
    }

    fun restart() {
        history.clear()
        state = BoardState.initial(puzzle)
        moves = 0
        mistakes = 0
        hintsUsed = 0
        undosUsed = 0
    }

    /** Returns an arrow that can escape right now, with a human-readable reason. */
    fun hint(consume: Boolean = true): Hint? {
        if (status != GameStatus.PLAYING) return null
        // Prefer the arrow the solver would remove first so hints lead toward a full solution.
        val id = PuzzleSolver().solveFrom(state)?.firstOrNull() ?: state.escapableArrows().firstOrNull() ?: return null
        if (consume) hintsUsed++
        return explain(id)
    }

    fun explain(arrowId: Int): Hint {
        val a = puzzle.arrow(arrowId)
        val path = a.escapePath(puzzle.boardSize).size
        val dir = a.direction.name.lowercase()
        val text = if (path == 0) {
            "This arrow already sits on the edge pointing $dir, so it can leave immediately."
        } else {
            "This arrow points $dir and all $path cells between its head and the edge are empty, so nothing blocks it."
        }
        return Hint(arrowId, path, text)
    }
}
