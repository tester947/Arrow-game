package com.arrowescape.game

import android.app.Activity
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arrowescape.game.ads.AdUnavailableReason
import com.arrowescape.game.ads.FakeAdService
import com.arrowescape.game.ads.InterstitialPolicy
import com.arrowescape.game.ads.NoAdsService
import com.arrowescape.game.ads.OnceCallback
import com.arrowescape.game.ads.RewardOutcome
import com.arrowescape.game.data.ProgressRepository
import com.arrowescape.game.data.RewardKind
import com.arrowescape.game.data.db.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** AdMob test matrix from the blueprint, against the deterministic fake provider. */
@RunWith(AndroidJUnit4::class)
class AdLogicTest {
    private val activity: Activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    private fun outcomes(ads: FakeAdService): List<RewardOutcome> {
        val out = mutableListOf<RewardOutcome>()
        ads.showRewarded(activity) { out += it }
        return out
    }

    @Test
    fun rewardedCompletedGrantsOneReward() = runTest {
        val db = AppDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        val repo = ProgressRepository(db).apply { ensureInitialized() }
        val ads = FakeAdService()
        val o = outcomes(ads).single() as RewardOutcome.Earned
        assertTrue(repo.grantAdReward(o.token, RewardKind.HINT))
        assertEquals(4, repo.wallet.first().hints)
        db.close()
    }

    @Test
    fun duplicateCallbackGrantsOnlyOnce() = runTest {
        val db = AppDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        val repo = ProgressRepository(db).apply { ensureInitialized() }
        val ads = FakeAdService().apply { rewardedMode = FakeAdService.Mode.DUPLICATE_CALLBACK }
        val all = outcomes(ads)
        assertEquals("OnceCallback lets one through; the raw third call simulates a leaky SDK", 2, all.size)
        val granted = all.filterIsInstance<RewardOutcome.Earned>().count { repo.grantAdReward(it.token, RewardKind.HINT) }
        assertEquals(1, granted)
        assertEquals(4, repo.wallet.first().hints)
        db.close()
    }

    @Test
    fun skippedRewardGivesNothing() {
        val ads = FakeAdService().apply { rewardedMode = FakeAdService.Mode.SKIP }
        assertEquals(listOf(RewardOutcome.Skipped), outcomes(ads))
    }

    @Test
    fun noFillAndOfflineReportUnavailable() {
        val ads = FakeAdService().apply { rewardedMode = FakeAdService.Mode.NO_FILL }
        assertEquals(listOf(RewardOutcome.Unavailable(AdUnavailableReason.NO_FILL)), outcomes(ads))
        ads.rewardedMode = FakeAdService.Mode.OFFLINE
        assertEquals(listOf(RewardOutcome.Unavailable(AdUnavailableReason.OFFLINE)), outcomes(ads))
        ads.preloadRewarded()
        assertFalse(ads.rewardedReady.value)
    }

    @Test
    fun interstitialFailureStillContinues() {
        val ads = FakeAdService().apply { interstitialFails = true }
        var continued = 0
        ads.showInterstitial(activity) { continued++ }
        assertEquals(1, continued)
        assertEquals(0, ads.interstitialShows)
    }

    @Test
    fun adsDisabledNeverBlocks() {
        var outcome: RewardOutcome? = null
        NoAdsService.showRewarded(activity) { outcome = it }
        assertEquals(RewardOutcome.Unavailable(AdUnavailableReason.DISABLED), outcome)
        var done = false
        NoAdsService.showInterstitial(activity) { done = true }
        assertTrue(done)
    }

    @Test
    fun onceCallbackFiresOnce() {
        var n = 0
        val cb = OnceCallback<Int> { n += it }
        cb(1); cb(1); cb(1)
        assertEquals(1, n)
        assertTrue(cb.hasFired)
    }

    @Test
    fun interstitialPolicyFrequencyCap() {
        var now = 0L
        val p = InterstitialPolicy(firstLevel = 6, everyNCompletions = 3, minIntervalMs = 60_000) { now }
        repeat(3) { p.onLevelCompleted() }
        assertFalse("never before level 6", p.shouldShow(5))
        assertTrue(p.shouldShow(6))
        p.onShown()
        repeat(3) { p.onLevelCompleted() }
        now = 30_000
        assertFalse("too soon", p.shouldShow(9))
        now = 70_000
        assertTrue(p.shouldShow(9))
        p.onShown()
        p.onLevelCompleted()
        now = 200_000
        assertFalse("only 1 completion since last", p.shouldShow(10))
    }
}
