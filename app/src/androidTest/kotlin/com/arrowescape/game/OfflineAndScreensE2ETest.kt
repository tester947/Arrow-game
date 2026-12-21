package com.arrowescape.game

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import com.arrowescape.game.ads.FakeAdService
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineAndScreensE2ETest {
    @get:Rule
    val rule = createEmptyComposeRule()

    @Before
    fun freshInstall() {
        resetToFreshInstall()
        io { e2eContainer.settings.setOnboardingDone(true) }
    }

    /** Blueprint 7.E: with no connection, campaign, generation, solving, saving, restart, free hints, profile and settings all work. */
    @Test
    fun offlineGameplay() {
        e2eContainer.fakeConnectivity.forcedOnline.value = false
        e2eContainer.fakeAds.rewardedMode = FakeAdService.Mode.OFFLINE
        var scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.waitFor("home_screen")
        rule.waitFor("offline_badge")

        rule.tap("campaign_button")
        rule.tap("section_beginner")
        rule.tap("level_tile_1")
        rule.solve(level(1))
        rule.waitFor("level_completed")
        rule.tap("complete_home_button")

        // Generate today's puzzle on-device and solve it.
        rule.tap("daily_button")
        rule.tap("play_daily")
        val today = e2eContainer.today()
        rule.solve(io { e2eContainer.levels.daily(today) })
        rule.waitFor("level_completed")
        rule.tap("complete_home_button")

        // Restart and keep progress.
        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.waitFor("home_screen")
        rule.onNodeWithTag("continue_button").assertTextContains("Level 2", substring = true)

        // Free hint offline, and the optional ad fails gracefully.
        rule.tap("continue_button")
        rule.tap("hint_button")
        rule.tap("use_hint_button")
        rule.waitFor("hint_explanation")
        rule.tap("hint_button")
        rule.tap("rewarded_hint_button")
        rule.waitFor("ad_error_offline")
        rule.tap("continue_without_ad")
        rule.solve(level(2))
        rule.waitFor("level_completed")
        rule.tap("complete_home_button")

        rule.tap("profile_button")
        rule.waitFor("stat_completed")
        rule.onNodeWithTag("stat_completed").assertTextContains("2 / 1000")
        rule.tap("back_button")
        rule.tap("settings_button")
        rule.waitFor("music_toggle")
        assertEquals(1, io { e2eContainer.progress.dailyHistory.first() }.size)
        scenario.close()
    }

    @Test
    fun everyScreenOpens() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.waitFor("home_screen")
        listOf(
            "campaign_button" to "campaign_screen",
            "daily_button" to "daily_screen",
            "shop_button" to "shop_screen",
            "profile_button" to "profile_screen",
            "settings_button" to "settings_screen",
        ).forEach { (button, screen) ->
            rule.tap(button)
            rule.waitFor(screen)
            rule.tap("back_button")
            rule.waitFor("home_screen")
        }
        rule.tap("campaign_button")
        rule.tap("section_beginner")
        rule.waitFor("level_select_screen")
        rule.tap("level_tile_1")
        rule.waitFor("arrow_game_board")
        rule.tap("pause_button")
        rule.waitFor("pause_menu")
        rule.tap("resume_button")
        val p = level(1)
        val blocked = blockedArrow(p)
        repeat(3) { rule.tap("arrow_$blocked") }
        rule.waitFor("level_failed")
        rule.tap("retry_button")
        rule.tap("hint_button")
        rule.waitFor("hint_dialog")
        rule.tap("hint_cancel")
        rule.solve(p)
        rule.waitFor("level_completed")
        assertTrue(io { e2eContainer.progress.wallet.first() }.coins > 100)
        scenario.close()
    }
}
