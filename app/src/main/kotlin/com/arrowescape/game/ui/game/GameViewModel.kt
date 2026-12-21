package com.arrowescape.game.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arrowescape.engine.GameSession
import com.arrowescape.engine.GameStatus
import com.arrowescape.engine.Hint
import com.arrowescape.engine.Puzzle
import com.arrowescape.engine.Scoring
import com.arrowescape.engine.TapResult
import com.arrowescape.game.AppContainer
import com.arrowescape.game.audio.Sfx
import com.arrowescape.game.data.CompletionResult
import com.arrowescape.game.data.ProgressRepository
import com.arrowescape.game.ui.components.BoardEvent
import com.arrowescape.game.ui.components.BoardEventType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface GameMode {
    data class Campaign(val levelId: Int) : GameMode
    data class Daily(val epochDay: Long) : GameMode
}

data class GameUiState(
    val loading: Boolean = true,
    val puzzle: Puzzle? = null,
    val remaining: Set<Int> = emptySet(),
    val moves: Int = 0,
    val mistakes: Int = 0,
    val maxMistakes: Int = Scoring.MAX_MISTAKES,
    val status: GameStatus = GameStatus.PLAYING,
    val elapsedMs: Long = 0,
    val hint: Hint? = null,
    val event: BoardEvent? = null,
    val canUndo: Boolean = false,
    val paused: Boolean = false,
    val hintDialog: Boolean = false,
    val hintMessage: HintMessage? = null,
    val completion: CompletionResult? = null,
    val dailyAlreadyRewarded: Boolean = false,
    val loadError: Boolean = false,
)

enum class HintMessage { NOT_ENOUGH_COINS, REWARD_RECEIVED }

class GameViewModel(private val container: AppContainer, val mode: GameMode) : ViewModel() {
    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state

    private var session: GameSession? = null
    private var seq = 0L
    private var timerJob: Job? = null
    private var resultRecorded = false

    init { load() }

    private fun load() {
        viewModelScope.launch {
            val puzzle = runCatching {
                when (mode) {
                    is GameMode.Campaign -> container.levels.level(mode.levelId)
                    is GameMode.Daily -> container.levels.daily(mode.epochDay)
                }
            }.getOrNull()
            if (puzzle == null) {
                _state.update { it.copy(loading = false, loadError = true) }
                return@launch
            }
            session = GameSession(puzzle)
            if (mode is GameMode.Campaign) container.progress.recordLevelStarted(mode.levelId)
            publish()
            _state.update { it.copy(loading = false, puzzle = puzzle) }
            startTimer()
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(TICK_MS)
                val s = _state.value
                if (s.status == GameStatus.PLAYING && !s.paused && !s.hintDialog && !s.loading) {
                    _state.update { it.copy(elapsedMs = it.elapsedMs + TICK_MS) }
                }
            }
        }
    }

    private fun publish(event: BoardEvent? = _state.value.event, hint: Hint? = _state.value.hint) {
        val g = session ?: return
        _state.update {
            it.copy(
                remaining = g.state.remaining,
                moves = g.moves,
                mistakes = g.mistakes,
                status = g.status,
                canUndo = g.canUndo,
                event = event,
                hint = hint,
            )
        }
    }

    fun tap(arrowId: Int) {
        val g = session ?: return
        if (_state.value.paused) return
        when (val r = g.tap(arrowId)) {
            is TapResult.Escaped -> {
                container.sounds.play(Sfx.ESCAPE)
                container.sounds.vibrate()
                val keepHint = _state.value.hint?.takeIf { it.arrowId != r.arrowId }
                publish(BoardEvent(++seq, BoardEventType.ESCAPED, r.arrowId), keepHint)
            }
            is TapResult.Blocked -> {
                container.sounds.play(Sfx.BLOCKED)
                container.sounds.vibrate(strong = true)
                publish(BoardEvent(++seq, BoardEventType.BLOCKED, r.arrowId, r.blockerId))
            }
            TapResult.Ignored -> return
        }
        when (g.status) {
            GameStatus.WON -> onWon()
            GameStatus.FAILED -> onFailed()
            GameStatus.PLAYING -> Unit
        }
    }

    private fun onWon() {
        val g = session ?: return
        if (resultRecorded) return
        resultRecorded = true
        container.sounds.play(Sfx.WIN)
        val elapsed = _state.value.elapsedMs
        viewModelScope.launch {
            val result = when (mode) {
                is GameMode.Campaign -> {
                    container.interstitialPolicy.onLevelCompleted()
                    container.progress.recordCampaignCompletion(mode.levelId, g.mistakes, g.moves, elapsed, g.hintsUsed, g.undosUsed)
                }
                is GameMode.Daily -> container.progress.recordDailyCompletion(
                    mode.epochDay, g.puzzle.boardSize, g.mistakes, g.moves, elapsed, g.hintsUsed, g.undosUsed,
                )
            }
            val shown = result ?: CompletionResult(g.stars, 0, null, newBestTime = false, newBestMoves = false)
            if (shown.coinsEarned > 0) container.sounds.play(Sfx.COIN)
            _state.update { it.copy(completion = shown, dailyAlreadyRewarded = result == null) }
        }
    }

    private fun onFailed() {
        val g = session ?: return
        container.sounds.play(Sfx.FAIL)
        val elapsed = _state.value.elapsedMs
        viewModelScope.launch { container.progress.recordFailure(g.moves, g.mistakes, elapsed, g.hintsUsed, g.undosUsed) }
    }

    fun undo() {
        val g = session ?: return
        if (g.undo()) {
            container.sounds.play(Sfx.TAP)
            viewModelScope.launch { container.progress.recordUndo() }
            publish(event = null, hint = null)
        }
    }

    fun restart() {
        val g = session ?: return
        g.restart()
        resultRecorded = false
        _state.update { it.copy(elapsedMs = 0, paused = false, completion = null, hintDialog = false, hintMessage = null) }
        publish(event = null, hint = null)
    }

    fun pause() = _state.update { it.copy(paused = true) }
    fun resume() = _state.update { it.copy(paused = false) }

    fun openHintDialog() {
        if (_state.value.status != GameStatus.PLAYING) return
        _state.update { it.copy(hintDialog = true, hintMessage = null) }
    }

    fun closeHintDialog() = _state.update { it.copy(hintDialog = false, hintMessage = null) }
    fun dismissHint() = _state.update { it.copy(hint = null) }

    /** Spends a hint from the wallet and highlights an escapable arrow. */
    fun useHint() {
        viewModelScope.launch {
            if (container.progress.consumeHint()) showHint()
        }
    }

    fun buyAndUseHint() {
        viewModelScope.launch {
            if (container.progress.buyHints(1, ProgressRepository.HINT_PRICE) && container.progress.consumeHint()) {
                showHint()
            } else {
                _state.update { it.copy(hintMessage = HintMessage.NOT_ENOUGH_COINS) }
            }
        }
    }

    fun onRewardGranted() = _state.update { it.copy(hintDialog = true, hintMessage = HintMessage.REWARD_RECEIVED) }

    private fun showHint() {
        val g = session ?: return
        val h = g.hint(consume = true)
        _state.update { it.copy(hintDialog = false, hintMessage = null) }
        publish(hint = h)
    }

    /** From the failure screen: take back the losing tap and keep playing. */
    fun undoFailure() {
        if (_state.value.status == GameStatus.FAILED) undo()
    }

    /** From the failure screen: take back the losing tap and open the hint dialog. */
    fun hintAfterFailure() {
        undoFailure()
        openHintDialog()
    }

    companion object {
        const val TICK_MS = 1000L
    }
}
