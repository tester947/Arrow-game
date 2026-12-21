package com.arrowescape.game.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arrowescape.engine.Campaign
import com.arrowescape.engine.GameSession
import com.arrowescape.game.ui.game.GameActions
import com.arrowescape.game.ui.game.GameChrome
import com.arrowescape.game.ui.game.GameScreen
import com.arrowescape.game.ui.game.GameUiState
import com.arrowescape.game.ui.theme.ArrowEscapeTheme
import com.arrowescape.game.ui.theme.BoardThemes
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Blueprint section 8: the gameplay screen renders its board and controls with stable test tags. */
@RunWith(AndroidJUnit4::class)
class GameScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun gameScreenDisplaysArrowBoard() {
        val session = GameSession(Campaign.tutorial)
        composeRule.setContent {
            ArrowEscapeTheme {
                GameScreen(
                    state = GameUiState(loading = false, puzzle = session.puzzle, remaining = session.state.remaining),
                    chrome = GameChrome("Level 1", 100, 3, BoardThemes.all.first(), true, true, true, hasNextLevel = true, isDaily = false),
                    actions = GameActions(),
                )
            }
        }
        listOf("arrow_game_board", "hint_button", "undo_button", "restart_button", "pause_button", "move_counter", "mistake_counter")
            .forEach { composeRule.onNodeWithTag(it).assertIsDisplayed() }
    }
}
