package com.arrowescape.game

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import com.arrowescape.game.data.db.WalletEntity
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Blueprint section 7.D, on a real device/emulator:
 * launch -> onboarding -> home -> level 1 -> escape animation -> clear board -> victory ->
 * progress saved in Room -> next level -> close and reopen -> progress restored ->
 * rewarded hint -> test reward callback -> continue gameplay.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class FullJourneyE2ETest {
    @get:Rule
    val rule = createEmptyComposeRule()

    @Before
    fun freshInstall() = resetToFreshInstall()

    @Test
    fun fullUserJourney() {
        var scenario = ActivityScenario.launch(MainActivity::class.java)

        // Onboarding with the interactive tutorial.
        rule.waitFor("onboarding_screen")
        rule.tap("onboarding_next")
        rule.tap("onboarding_next")
        rule.waitFor("tutorial_board")
        listOf(1, 3, 2).forEach { rule.tap("arrow_$it"); rule.waitGone("arrow_$it") }
        rule.waitFor("tutorial_done")
        rule.tap("onboarding_next")
        rule.tap("onboarding_start")

        // Home -> level 1.
        rule.waitFor("home_screen")
        rule.tap("continue_button")
        rule.waitFor("game_title")
        rule.onNodeWithTag("game_title").assertTextContains("Level 1", substring = true)

        // Select a valid arrow and watch it leave, then clear the board.
        val p1 = level(1)
        val first = freeArrow(p1)
        rule.tap("arrow_$first")
        rule.waitGone("arrow_$first")
        rule.tap("restart_button")
        rule.solve(p1)

        // Victory and Room persistence.
        rule.waitFor("level_completed")
        rule.waitUntil(10_000) { io { e2eContainer.progress.levelProgress(1) } != null }
        assertEquals(3, io { e2eContainer.progress.levelProgress(1) }!!.stars)

        // Next level opens.
        rule.tap("next_level_button")
        rule.waitUntil(20_000) {
            runCatching { rule.onNodeWithTag("game_title").assertTextContains("Level 2", substring = true) }.isSuccess
        }

        // Close and reopen the app.
        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.waitFor("home_screen")
        rule.onNodeWithTag("continue_button").assertTextContains("Level 2", substring = true)

        // Rewarded hint with the test reward callback.
        rule.tap("continue_button")
        rule.waitFor("arrow_game_board")
        rule.tap("hint_button")
        rule.tap("rewarded_hint_button")
        rule.waitFor("hint_reward_received")
        rule.waitUntil(10_000) { io { e2eContainer.progress.wallet.first() }.hints == WalletEntity.STARTING_HINTS + 1 }
        rule.tap("use_hint_button")
        rule.waitFor("hint_explanation")

        // Continue gameplay to the end of level 2.
        rule.solve(level(2))
        rule.waitFor("level_completed")
        assertNotNull(io { e2eContainer.progress.levelProgress(2) })
        scenario.close()
    }
}
