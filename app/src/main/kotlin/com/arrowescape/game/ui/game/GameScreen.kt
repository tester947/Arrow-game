package com.arrowescape.game.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arrowescape.engine.Difficulty
import com.arrowescape.engine.GameStatus
import com.arrowescape.game.R
import com.arrowescape.game.data.ProgressRepository
import com.arrowescape.game.ui.components.GameBoard
import com.arrowescape.game.ui.components.StarRow
import com.arrowescape.game.ui.components.formatTime
import com.arrowescape.game.ui.theme.BoardTheme
import com.arrowescape.game.ui.theme.Danger
import com.arrowescape.game.ui.theme.Gold

data class GameActions(
    val onTap: (Int) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onRestart: () -> Unit = {},
    val onPause: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onHint: () -> Unit = {},
    val onUseHint: () -> Unit = {},
    val onBuyHint: () -> Unit = {},
    val onWatchAdForHint: () -> Unit = {},
    val onCloseHint: () -> Unit = {},
    val onDismissHint: () -> Unit = {},
    val onExitHome: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onReplay: () -> Unit = {},
    val onLevelMap: () -> Unit = {},
    val onUndoFailure: () -> Unit = {},
    val onHintAfterFailure: () -> Unit = {},
    val onToggleSound: (Boolean) -> Unit = {},
    val onToggleVibration: (Boolean) -> Unit = {},
)

data class GameChrome(
    val title: String,
    val coins: Int,
    val hints: Int,
    val theme: BoardTheme,
    val soundOn: Boolean,
    val vibrationOn: Boolean,
    val adsEnabled: Boolean,
    val hasNextLevel: Boolean,
    val isDaily: Boolean,
)

@Composable
fun difficultyLabel(d: Difficulty): String = stringResource(
    when (d) {
        Difficulty.TUTORIAL -> R.string.difficulty_tutorial
        Difficulty.BEGINNER -> R.string.difficulty_beginner
        Difficulty.EASY -> R.string.difficulty_easy
        Difficulty.MEDIUM -> R.string.difficulty_medium
        Difficulty.HARD -> R.string.difficulty_hard
        Difficulty.EXPERT -> R.string.difficulty_expert
        Difficulty.DAILY -> R.string.difficulty_daily
    },
)

/** Screen 6 (gameplay) plus its overlays: 7 pause, 8 hint, 9 level completed, 10 level failed. */
@Composable
fun GameScreen(state: GameUiState, chrome: GameChrome, actions: GameActions) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .testTag("game_screen"),
    ) {
        val puzzle = state.puzzle
        if (state.loading || puzzle == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
            return@Box
        }
        Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // Header
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(chrome.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("game_title"))
                    Text(
                        "${puzzle.boardSize}×${puzzle.boardSize} · ${stringResource(R.string.arrows_left, state.remaining.size)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("arrows_left"),
                    )
                }
                TextButton(onClick = actions.onPause, modifier = Modifier.testTag("pause_button")) {
                    Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.pause))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.moves_n, state.moves), modifier = Modifier.testTag("move_counter"), fontWeight = FontWeight.SemiBold)
                Hearts(state.mistakes, state.maxMistakes)
                Text(formatTime(state.elapsedMs), modifier = Modifier.testTag("timer"), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                GameBoard(
                    puzzle = puzzle,
                    remaining = state.remaining,
                    theme = chrome.theme,
                    hintArrowId = state.hint?.arrowId,
                    event = state.event,
                    enabled = state.status == GameStatus.PLAYING && !state.paused,
                    onArrowTap = actions.onTap,
                )
            }
            AnimatedVisibility(state.hint != null) {
                Card(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("hint_explanation")) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lightbulb, null, tint = Gold)
                        Spacer(Modifier.width(8.dp))
                        Text(hintText(state), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = actions.onDismissHint) { Text(stringResource(R.string.got_it)) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                ControlButton(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.undo), "undo_button", state.canUndo, actions.onUndo)
                BadgedBox(badge = { Badge { Text(chrome.hints.toString()) } }) {
                    ControlButton(Icons.Filled.Lightbulb, stringResource(R.string.hint), "hint_button", state.status == GameStatus.PLAYING, actions.onHint)
                }
                ControlButton(Icons.Filled.Refresh, stringResource(R.string.restart), "restart_button", true, actions.onRestart)
            }
        }

        if (state.paused) PauseDialog(chrome, actions)
        if (state.hintDialog) HintDialog(state, chrome, actions)
        if (state.status == GameStatus.WON && state.completion != null) CompletedOverlay(state, chrome, actions)
        if (state.status == GameStatus.FAILED) FailedOverlay(state, actions)
    }
}

@Composable
private fun hintText(state: GameUiState): String {
    val hint = state.hint ?: return ""
    val arrow = state.puzzle?.arrows?.firstOrNull { it.id == hint.arrowId } ?: return ""
    val dir = stringResource(
        when (arrow.direction) {
            com.arrowescape.engine.Direction.UP -> R.string.direction_up
            com.arrowescape.engine.Direction.DOWN -> R.string.direction_down
            com.arrowescape.engine.Direction.LEFT -> R.string.direction_left
            com.arrowescape.engine.Direction.RIGHT -> R.string.direction_right
        },
    )
    return if (hint.pathLength == 0) stringResource(R.string.hint_explain_edge, dir)
    else stringResource(R.string.hint_explain_path, dir, hint.pathLength)
}

@Composable
private fun Hearts(mistakes: Int, max: Int) {
    val desc = stringResource(R.string.mistakes_desc, mistakes, max)
    Row(Modifier.testTag("mistake_counter").semantics(mergeDescendants = true) { contentDescription = desc }) {
        repeat(max) { i ->
            val lost = i >= max - mistakes
            Icon(
                if (lost) Icons.Filled.FavoriteBorder else Icons.Filled.Favorite,
                contentDescription = null,
                tint = if (lost) Color.Gray else Danger,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun ControlButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, enabled = enabled, modifier = Modifier.testTag(tag), shape = RoundedCornerShape(16.dp)) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}

@Composable
private fun PauseDialog(chrome: GameChrome, actions: GameActions) {
    Dialog(onDismissRequest = actions.onResume) {
        Card(Modifier.testTag("pause_menu")) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.paused), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                Button(onClick = actions.onResume, Modifier.fillMaxWidth().testTag("resume_button")) { Text(stringResource(R.string.resume)) }
                OutlinedButton(onClick = actions.onRestart, Modifier.fillMaxWidth().testTag("pause_restart_button")) { Text(stringResource(R.string.restart)) }
                ToggleRow(stringResource(R.string.sound), chrome.soundOn, "pause_sound_toggle", actions.onToggleSound)
                ToggleRow(stringResource(R.string.vibration), chrome.vibrationOn, "pause_vibration_toggle", actions.onToggleVibration)
                TextButton(onClick = actions.onExitHome, Modifier.fillMaxWidth().testTag("exit_home_button")) { Text(stringResource(R.string.exit_home)) }
            }
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun HintDialog(state: GameUiState, chrome: GameChrome, actions: GameActions) {
    AlertDialog(
        onDismissRequest = actions.onCloseHint,
        modifier = Modifier.testTag("hint_dialog"),
        icon = { Icon(Icons.Filled.Lightbulb, null, tint = Gold) },
        title = { Text(stringResource(R.string.hint_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.hint_body))
                when (state.hintMessage) {
                    HintMessage.NOT_ENOUGH_COINS -> Text(stringResource(R.string.hint_not_enough), color = Danger, modifier = Modifier.testTag("hint_not_enough"))
                    HintMessage.REWARD_RECEIVED -> Text(stringResource(R.string.hint_reward_received), color = Gold, modifier = Modifier.testTag("hint_reward_received"))
                    null -> Unit
                }
                if (chrome.hints > 0) {
                    Button(onClick = actions.onUseHint, Modifier.fillMaxWidth().testTag("use_hint_button")) {
                        Text(stringResource(R.string.hint_use, chrome.hints))
                    }
                }
                OutlinedButton(onClick = actions.onBuyHint, Modifier.fillMaxWidth().testTag("buy_hint_button")) {
                    Text(stringResource(R.string.hint_buy, ProgressRepository.HINT_PRICE))
                }
                if (chrome.adsEnabled) {
                    OutlinedButton(onClick = actions.onWatchAdForHint, Modifier.fillMaxWidth().testTag("rewarded_hint_button")) {
                        Text(stringResource(R.string.hint_watch_ad))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = actions.onCloseHint, Modifier.testTag("hint_cancel")) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun CompletedOverlay(state: GameUiState, chrome: GameChrome, actions: GameActions) {
    val c = state.completion ?: return
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Card(Modifier.testTag("level_completed")) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(if (chrome.isDaily) R.string.daily_complete else R.string.level_complete),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                StarRow(c.stars, size = 44.dp, modifier = Modifier.testTag("result_stars"))
                Spacer(Modifier.height(16.dp))
                ResultLine(stringResource(R.string.result_moves), state.moves.toString(), "result_moves")
                ResultLine(stringResource(R.string.result_time), formatTime(state.elapsedMs), "result_time")
                ResultLine(stringResource(R.string.result_mistakes), state.mistakes.toString(), "result_mistakes")
                ResultLine(stringResource(R.string.result_coins), "+${c.coinsEarned}", "result_coins")
                if (c.newBestTime || c.newBestMoves) Text(stringResource(R.string.new_best), color = Gold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                if (chrome.hasNextLevel) {
                    Button(onClick = actions.onNext, Modifier.fillMaxWidth().testTag("next_level_button")) { Text(stringResource(R.string.next_level)) }
                }
                OutlinedButton(onClick = actions.onReplay, Modifier.fillMaxWidth().testTag("replay_button")) { Text(stringResource(R.string.replay)) }
                TextButton(onClick = actions.onExitHome, Modifier.fillMaxWidth().testTag("complete_home_button")) { Text(stringResource(R.string.home)) }
            }
        }
    }
}

@Composable
private fun ResultLine(label: String, value: String, tag: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold, modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun FailedOverlay(state: GameUiState, actions: GameActions) {
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Card(Modifier.testTag("level_failed")) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.level_failed), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.level_failed_body), textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Button(onClick = actions.onRestart, Modifier.fillMaxWidth().testTag("retry_button")) { Text(stringResource(R.string.retry_level)) }
                OutlinedButton(onClick = actions.onUndoFailure, Modifier.fillMaxWidth().testTag("failed_undo_button"), enabled = state.canUndo) {
                    Text(stringResource(R.string.undo_last_move))
                }
                OutlinedButton(onClick = actions.onHintAfterFailure, Modifier.fillMaxWidth().testTag("failed_hint_button")) { Text(stringResource(R.string.hint)) }
                TextButton(onClick = actions.onLevelMap, Modifier.fillMaxWidth().testTag("level_map_button")) { Text(stringResource(R.string.level_map)) }
            }
        }
    }
}
