package com.arrowescape.game.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arrowescape.game.ads.FakeAdService
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every screen to PNG for the README (docs/screenshots). Skipped unless
 * -Dscreenshots.dir is set: ./gradlew :app:testDebugUnitTest --tests '*ScreenshotCapture*' -Pscreenshots
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotCapture : AppTestBase() {
    private val outDir: File? = System.getProperty("screenshots.dir")?.let(::File)

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(400)
        rule.waitForIdle()
        // Software-draw every window (activity + dialogs) in z-order onto one bitmap.
        val wmg = Class.forName("android.view.WindowManagerGlobal")
        val instance = wmg.getMethod("getInstance").invoke(null)
        @Suppress("UNCHECKED_CAST")
        val views = (wmg.getDeclaredField("mViews").apply { isAccessible = true }.get(instance) as List<View>).filter { it.isShown }
        val base = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        views.forEachIndexed { i, v ->
            val loc = IntArray(2).also { v.getLocationOnScreen(it) }
            if (i > 0) canvas.drawColor(0x99000000.toInt()) // dialog scrim
            canvas.save()
            canvas.translate(loc[0].toFloat(), loc[1].toFloat())
            v.draw(canvas)
            canvas.restore()
        }
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun captureAllScreens() {
        assumeTrue(outDir != null)
        outDir!!.mkdirs()
        if (rule.onAllNodes(androidx.compose.ui.test.hasTestTag("splash_screen")).fetchSemanticsNodes().isNotEmpty()) shot("01-splash")
        waitFor("onboarding_page_how"); shot("02-onboarding")
        click("onboarding_next"); click("onboarding_next"); waitFor("tutorial_board"); shot("02b-onboarding-tutorial")
        click("skip_tutorial"); waitFor("home_screen")
        io { (1..23).forEach { container.progress.recordCampaignCompletion(it, it % 3, 10, 20_000, 0, 0) } }
        rule.activityRule.scenario.recreate(); waitFor("home_screen"); shot("03-home")
        click("campaign_button"); waitFor("section_expert"); shot("04-campaign")
        click("section_beginner"); waitFor("level_tile_24"); shot("05-level-select")
        click("level_tile_24"); waitFor("arrow_game_board")
        val p = level(24)
        val free = freeArrow(p)
        click("arrow_$free"); waitGone("arrow_$free")
        shot("06-gameplay")
        click("pause_button"); waitFor("pause_menu"); shot("07-pause")
        click("resume_button")
        click("hint_button"); waitFor("hint_dialog"); shot("08a-hint-dialog")
        click("use_hint_button"); waitFor("hint_explanation"); shot("08b-hint-highlight")
        click("restart_button")
        solveOnBoard(p); waitFor("level_completed"); shot("09-level-completed")
        click("next_level_button"); waitFor("arrow_game_board")
        val (blocked, _) = blockedArrow(level(25))
        repeat(3) { click("arrow_$blocked") }
        waitFor("level_failed"); shot("10-level-failed")
        click("retry_button"); click("pause_button"); click("exit_home_button")
        click("daily_button"); waitFor("play_daily"); shot("11-daily-challenge")
        click("back_button")
        click("shop_button"); waitFor("shop_screen"); shot("12-shop")
        click("back_button")
        click("profile_button"); waitFor("stat_completed"); shot("13-profile")
        click("back_button")
        click("settings_button"); waitFor("music_toggle"); shot("14-settings")
        click("back_button")
        container.fakeAds.rewardedMode = FakeAdService.Mode.OFFLINE
        click("continue_button"); click("hint_button"); click("rewarded_hint_button")
        waitFor("ad_error_offline"); shot("15-ad-error-offline")
    }
}
