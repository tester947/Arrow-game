package com.arrowescape.game.ui

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arrowescape.game.ads.FakeAdService
import com.arrowescape.game.data.RewardKind
import com.arrowescape.game.data.db.WalletEntity
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** One test (or more) per screen from the blueprint's UI test table. */
@RunWith(AndroidJUnit4::class)
class ScreenTests : AppTestBase() {

    @Test
    fun splash_initializesDatabaseAndAssets_thenShowsOnboardingOnFirstLaunch() {
        waitFor("onboarding_screen")
        val wallet = io { container.progress.wallet.first() }
        assertEquals(WalletEntity.STARTING_COINS, wallet.coins)
        assertEquals(1000, container.levels.levelCount)
    }

    @Test
    fun onboarding_tutorialNavigationAndPreferences() {
        waitFor("onboarding_page_how")
        click("onboarding_next")
        waitFor("onboarding_page_demo")
        waitFor("demo_board")
        click("onboarding_next")
        waitFor("tutorial_board")
        // Blocked arrow first: it must stay. Then the correct order clears the board.
        click("arrow_3")
        waitFor("arrow_3")
        click("arrow_1"); waitGone("arrow_1")
        click("arrow_3"); waitGone("arrow_3")
        click("arrow_2"); waitGone("arrow_2")
        waitFor("tutorial_done")
        click("onboarding_next")
        waitFor("onboarding_page_prefs")
        click("onboarding_vibration_toggle")
        click("onboarding_start")
        waitFor("home_screen")
        val s = io { container.settings.current() }
        assertTrue(s.onboardingDone)
        assertFalse(s.vibrationOn)
    }

    @Test
    fun onboarding_skipGoesStraightHome() {
        reachHome()
        assertTrue(io { container.settings.current() }.onboardingDone)
    }

    @Test
    fun home_allButtonsWork() {
        reachHome()
        waitFor("banner_ad")
        listOf(
            "campaign_button" to "campaign_screen",
            "daily_button" to "daily_screen",
            "shop_button" to "shop_screen",
            "profile_button" to "profile_screen",
            "settings_button" to "settings_screen",
        ).forEach { (button, screen) ->
            click(button)
            waitFor(screen)
            click("back_button")
            waitFor("home_screen")
        }
        click("continue_button")
        waitFor("game_title")
        node("game_title").assertTextContains("Level 1", substring = true)
    }

    @Test
    fun home_dailyRewardClaimedOncePerDay() {
        reachHome()
        click("claim_daily_reward")
        rule.waitUntil(5_000) { io { container.progress.wallet.first() }.coins == WalletEntity.STARTING_COINS + 20 }
        waitForMatch("claim_daily_reward", isNotEnabled())
        container.day += 1
        rule.activityRule.scenario.recreate()
        waitFor("home_screen")
        node("claim_daily_reward").assertIsEnabled().performClick()
        rule.waitUntil(5_000) { io { container.progress.wallet.first() }.coins == WalletEntity.STARTING_COINS + 20 + 30 }
    }

    @Test
    fun campaign_progressLoads_andLevelSelectEnforcesUnlockRules() {
        reachHome()
        io { container.progress.recordCampaignCompletion(1, 0, 5, 1000, 0, 0) }
        click("campaign_button")
        waitFor("campaign_progress")
        node("campaign_progress").assertTextContains("1 / 1000", substring = true)
        node("campaign_continue").assertTextContains("Level 2", substring = true)
        waitFor("section_easy")
        click("section_beginner")
        waitFor("level_select_screen")
        node("page_label").assertTextContains("Page 1 of 20")
        node("page_difficulty").assertTextContains("Beginner", substring = true)
        node("level_tile_1").assert(hasContentDescription("Level 1, 3 stars"))
        node("level_tile_2").assert(hasContentDescription("Level 2, not completed"))
        node("level_tile_3").assert(hasContentDescription("Level 3, locked")).assertIsNotEnabled()
        click("next_page")
        node("page_label").assertTextContains("Page 2 of 20")
        waitFor("level_tile_51")
        click("prev_page")
        click("level_tile_1")
        waitFor("game_title")
        node("game_title").assertTextContains("Level 1", substring = true)
    }

    @Test
    fun gameplay_tapMovesUndoRestart() {
        reachHome()
        click("continue_button")
        val p = level(1)
        waitFor("arrow_game_board")
        val (blocked, blocker) = blockedArrow(p)
        val total = p.arrows.size
        node("arrows_left").assertTextContains("$total arrows left", substring = true)

        click("arrow_$blocked")
        waitFor("arrow_$blocked") // blocked arrow does not disappear
        node("mistake_counter").assert(hasContentDescription("1 of 3 mistakes"))
        node("move_counter").assertTextContains("Moves 0")

        val free = freeArrow(p)
        click("arrow_$free")
        waitGone("arrow_$free") // escapes off the board
        node("arrows_left").assertTextContains("${total - 1} arrows left", substring = true)
        node("move_counter").assertTextContains("Moves 1")

        click("undo_button")
        waitFor("arrow_$free")
        node("arrows_left").assertTextContains("$total arrows left", substring = true)

        click("arrow_$free"); waitGone("arrow_$free")
        click("restart_button")
        waitFor("arrow_$free")
        node("move_counter").assertTextContains("Moves 0")
        node("mistake_counter").assert(hasContentDescription("0 of 3 mistakes"))
        assertTrue(blocker != blocked)
    }

    @Test
    fun victory_rewardsOnce_replay_andNextLevel() {
        reachHome()
        click("continue_button")
        solveOnBoard(level(1))
        waitFor("level_completed")
        node("result_coins").assertTextContains("+25")
        node("result_stars").assert(hasContentDescription("3 of 3 stars"))
        rule.waitUntil(5_000) { io { container.progress.wallet.first() }.coins == 125 }

        click("replay_button")
        solveOnBoard(level(1))
        waitFor("level_completed")
        node("result_coins").assertTextContains("+0")
        assertEquals(125, io { container.progress.wallet.first() }.coins)

        click("next_level_button")
        waitFor("game_title")
        rule.waitUntil(5_000) { rule.onAllNodes(hasTestTag("game_title")).fetchSemanticsNodes().any { n -> n.config.toString().contains("Level 2") } }
        assertEquals(2, io { container.progress.highestUnlockedLevel(1000) })
    }

    @Test
    fun pause_resumeRestartTogglesAndExit() {
        reachHome()
        click("continue_button")
        val p = level(1)
        val free = freeArrow(p)
        click("arrow_$free"); waitGone("arrow_$free")
        click("pause_button")
        waitFor("pause_menu")
        node("pause_sound_toggle").assertIsOn()
        click("pause_sound_toggle")
        rule.waitUntil(5_000) { !io { container.settings.current() }.sfxOn }
        click("resume_button")
        waitGone("pause_menu")
        click("pause_button")
        click("pause_restart_button")
        waitGone("pause_menu")
        waitFor("arrow_$free")
        click("pause_button")
        click("exit_home_button")
        waitFor("home_screen")
    }

    @Test
    fun hint_highlightsAnEscapableArrowAndExplainsWhy() {
        reachHome()
        click("continue_button")
        val p = level(1)
        click("hint_button")
        waitFor("hint_dialog")
        click("use_hint_button")
        waitFor("hint_explanation")
        rule.waitUntil(5_000) { io { container.progress.wallet.first() }.hints == WalletEntity.STARTING_HINTS - 1 }
        val hinted = rule.onAllNodes(hasContentDescription("Hint: this one can escape.", substring = true)).fetchSemanticsNodes()
        assertEquals(1, hinted.size)
        val hintedId = p.arrows.first { a -> rule.onAllNodes(hasTestTag("arrow_${a.id}") and hasContentDescription("Hint", substring = true)).fetchSemanticsNodes().isNotEmpty() }.id
        click("arrow_$hintedId")
        waitGone("arrow_$hintedId")
        node("mistake_counter").assert(hasContentDescription("0 of 3 mistakes"))
    }

    @Test
    fun hint_buyWithCoins_andNotEnoughCoins() {
        reachHome()
        click("continue_button")
        click("hint_button")
        click("buy_hint_button")
        // The dialog closes only once the purchase has been applied and the hint shown.
        waitGone("hint_dialog")
        waitFor("hint_explanation")
        rule.waitUntil(5_000) { io { container.progress.wallet.first() }.coins == 50 }
        click("hint_button")
        click("buy_hint_button")
        // Wait for this purchase's hint, not the one already on screen, before reopening the dialog.
        waitGone("hint_dialog")
        waitFor("hint_explanation")
        rule.waitUntil(5_000) { io { container.progress.wallet.first() }.coins == 0 }
        click("hint_button")
        click("buy_hint_button")
        waitFor("hint_not_enough")
    }

    @Test
    fun hint_rewardedAdGrantsExactlyOneHint() {
        reachHome()
        container.fakeAds.rewardedMode = FakeAdService.Mode.DUPLICATE_CALLBACK
        click("continue_button")
        click("hint_button")
        click("rewarded_hint_button")
        waitFor("hint_reward_received")
        rule.waitUntil(5_000) { io { container.progress.wallet.first() }.hints == WalletEntity.STARTING_HINTS + 1 }
        Thread.sleep(300)
        assertEquals(WalletEntity.STARTING_HINTS + 1, io { container.progress.wallet.first() }.hints)
        click("use_hint_button")
        waitFor("hint_explanation")
    }

    @Test
    fun hint_skippedAdGivesNothing() {
        reachHome()
        container.fakeAds.rewardedMode = FakeAdService.Mode.SKIP
        click("continue_button")
        click("hint_button")
        click("rewarded_hint_button")
        waitGone("hint_dialog")
        assertEquals(WalletEntity.STARTING_HINTS, io { container.progress.wallet.first() }.hints)
    }

    @Test
    fun failure_retryUndoAndHint() {
        reachHome()
        click("continue_button")
        val p = level(1)
        val (blocked, _) = blockedArrow(p)
        repeat(3) { click("arrow_$blocked") }
        waitFor("level_failed")
        click("failed_undo_button")
        waitGone("level_failed")
        node("mistake_counter").assert(hasContentDescription("2 of 3 mistakes"))
        click("arrow_$blocked")
        waitFor("level_failed")
        click("failed_hint_button")
        waitFor("hint_dialog")
        click("hint_cancel")
        click("arrow_$blocked")
        waitFor("level_failed")
        click("retry_button")
        waitGone("level_failed")
        node("mistake_counter").assert(hasContentDescription("0 of 3 mistakes"))
        click("arrow_$blocked")
        click("arrow_$blocked")
        click("arrow_$blocked")
        click("level_map_button")
        waitFor("level_select_screen")
    }

    @Test
    fun daily_puzzleLoadsCompletesAndRecordsStreak() {
        reachHome()
        click("daily_button")
        waitFor("daily_history_empty")
        node("daily_streak").assertTextContains("0 days", substring = true)
        click("play_daily")
        solveOnBoard(daily(container.day))
        waitFor("level_completed")
        node("result_coins").assertTextContains("+50")
        click("complete_home_button")
        waitFor("home_screen")
        click("daily_button")
        waitFor("daily_completed")
        node("daily_streak").assertTextContains("1 days", substring = true)
        waitFor("daily_history_${container.day}")
    }

    @Test
    fun shop_coinBalanceHintPacksThemesAndAdCoins() {
        reachHome()
        click("shop_button")
        reveal("buy_hints_3")
        node("buy_hints_3").assertIsNotEnabled() // 100 coins < 120
        clickScrolled("watch_ad_coins")
        rule.waitUntil(5_000) { io { container.progress.wallet.first() }.coins == 130 }
        waitForMatch("coin_balance", hasContentDescription("130 coins"))
        clickScrolled("buy_hints_3")
        rule.waitUntil(5_000) { io { container.progress.wallet.first() }.hints == WalletEntity.STARTING_HINTS + 3 }
        waitForMatch("coin_balance", hasContentDescription("10 coins"))
        io { repeat(7) { i -> container.progress.grantAdReward("t$i", RewardKind.COINS) } }
        waitForMatch("coin_balance", hasContentDescription("220 coins"))
        clickScrolled("theme_ocean_buy")
        rule.waitUntil(5_000) { io { container.settings.current() }.selectedTheme == "ocean" }
        waitFor("theme_ocean_selected")
        clickScrolled("theme_classic_use")
        rule.waitUntil(5_000) { io { container.settings.current() }.selectedTheme == "classic" }
    }

    @Test
    fun profile_showsStatisticsAndAchievements() {
        reachHome()
        click("continue_button")
        solveOnBoard(level(1))
        waitFor("level_completed")
        click("complete_home_button")
        click("profile_button")
        waitFor("stat_completed")
        node("stat_completed").assertTextContains("1 / 1000")
        node("stat_stars").assertTextContains("3")
        node("stat_moves").assertTextContains(level(1).arrows.size.toString())
        reveal("achievement_first_unlocked")
        reveal("achievement_ten_locked")
    }

    @Test
    fun settings_preferencesPersist() {
        reachHome()
        click("settings_button")
        node("music_toggle").assertIsOn()
        click("music_toggle")
        click("sfx_toggle")
        rule.waitUntil(5_000) { io { container.settings.current() }.let { !it.musicOn && !it.sfxOn } }
        click("back_button")
        click("settings_button")
        node("music_toggle").assertIsOff()
        node("sfx_toggle").assertIsOff()
        node("vibration_toggle").assertIsOn()
        clickScrolled("privacy_policy_link")
        waitFor("privacy_text")
        node("privacy_text").assertTextContains("AdMob", substring = true)
    }

    @Test
    fun settings_deleteLocalDataResetsGame() {
        reachHome()
        io { container.progress.recordCampaignCompletion(1, 0, 5, 1000, 0, 0) }
        click("settings_button")
        clickScrolled("delete_data")
        click("delete_confirm")
        waitFor("onboarding_screen")
        assertTrue(io { container.progress.progress.first() }.isEmpty())
        assertFalse(io { container.settings.current() }.onboardingDone)
    }

    @Test
    fun adError_noFillOffersRetryAndContinueWithoutAd() {
        reachHome()
        container.fakeAds.rewardedMode = FakeAdService.Mode.NO_FILL
        click("continue_button")
        click("hint_button")
        click("rewarded_hint_button")
        waitFor("ad_error_unavailable")
        click("continue_without_ad")
        waitFor("game_screen")
        val p = level(1)
        val free = freeArrow(p)
        click("arrow_$free")
        waitGone("arrow_$free") // gameplay continues normally
    }

    @Test
    fun adError_offlineThenRetrySucceedsAndGrantsReward() {
        reachHome()
        container.fakeAds.rewardedMode = FakeAdService.Mode.OFFLINE
        click("continue_button")
        click("hint_button")
        click("rewarded_hint_button")
        waitFor("ad_error_offline")
        container.fakeAds.rewardedMode = FakeAdService.Mode.FILL
        click("retry_ad")
        waitFor("game_screen")
        waitFor("hint_reward_received")
        rule.waitUntil(5_000) { io { container.progress.wallet.first() }.hints == WalletEntity.STARTING_HINTS + 1 }
    }

    @Test
    fun offline_gameplayWorksAndBadgeShows() {
        container.fakeConnectivity.state.value = false
        reachHome()
        waitFor("offline_badge")
        click("continue_button")
        solveOnBoard(level(1))
        waitFor("level_completed")
        click("next_level_button")
        solveOnBoard(level(2))
        waitFor("level_completed")
        assertEquals(3, io { container.progress.highestUnlockedLevel(1000) })
    }

    @Test
    fun banner_noFillIsHidden() {
        container.fakeAds.bannerFill = false
        reachHome()
        assertTrue(rule.onAllNodes(hasTestTag("banner_ad")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun boardSizes8To12AllRenderAndPlay() {
        reachHome()
        var completed = 0
        for ((id, size) in listOf(1 to 8, 101 to 9, 301 to 10, 551 to 11, 801 to 12)) {
            io { for (l in completed + 1 until id) container.progress.recordCampaignCompletion(l, 0, 1, 1, 0, 0) }
            completed = id - 1
            rule.activityRule.scenario.recreate() // home re-reads the latest unlocked level
            waitFor("continue_button")
            node("continue_button").assertTextContains("Level $id", substring = true)
            click("continue_button")
            waitFor("arrow_game_board")
            node("arrow_game_board").assert(hasContentDescription("Puzzle board, $size by $size"))
            val p = level(id)
            val free = freeArrow(p)
            click("arrow_$free")
            waitGone("arrow_$free")
            click("pause_button")
            click("exit_home_button")
            waitFor("home_screen")
        }
    }
}
