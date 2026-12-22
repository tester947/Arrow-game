package com.arrowescape.game

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arrowescape.game.data.ProgressRepository
import com.arrowescape.game.data.RewardKind
import com.arrowescape.game.data.db.AppDatabase
import com.arrowescape.game.data.db.WalletEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProgressRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ProgressRepository

    @Before
    fun setUp() {
        db = AppDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        repo = ProgressRepository(db)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun wallet() = repo.wallet.first()

    @Test
    fun firstLaunchCreatesWallet() = runTest {
        repo.ensureInitialized()
        repo.ensureInitialized()
        assertEquals(WalletEntity.STARTING_COINS, wallet().coins)
        assertEquals(WalletEntity.STARTING_HINTS, wallet().hints)
    }

    @Test
    fun completionGrantsCoinsOnce_andReplayOnlyPaysForNewStars() = runTest {
        repo.ensureInitialized()
        val r1 = repo.recordCampaignCompletion(1, mistakes = 2, moves = 9, timeMs = 30_000, hintsUsed = 0, undosUsed = 0)
        assertEquals(1, r1.stars)
        assertEquals(15, r1.coinsEarned)
        assertEquals(115, wallet().coins)

        val r2 = repo.recordCampaignCompletion(1, mistakes = 2, moves = 9, timeMs = 31_000, hintsUsed = 0, undosUsed = 0)
        assertEquals(0, r2.coinsEarned)
        assertEquals(115, wallet().coins)

        val r3 = repo.recordCampaignCompletion(1, mistakes = 0, moves = 8, timeMs = 20_000, hintsUsed = 0, undosUsed = 0)
        assertEquals(10, r3.coinsEarned)
        assertTrue(r3.newBestTime)
        assertTrue(r3.newBestMoves)
        assertEquals(125, wallet().coins)

        val p = repo.levelProgress(1)!!
        assertEquals(3, p.stars)
        assertEquals(8, p.bestMoves)
        assertEquals(20_000, p.bestTimeMs)
        assertEquals(3, p.completions)
    }

    @Test
    fun starsNeverDecreaseOnWorseReplay() = runTest {
        repo.recordCampaignCompletion(5, 0, 10, 10_000, 0, 0)
        repo.recordCampaignCompletion(5, 2, 12, 9_000, 0, 0)
        assertEquals(3, repo.levelProgress(5)!!.stars)
    }

    @Test
    fun unlockRulesFollowCompletion() = runTest {
        assertTrue(repo.isUnlocked(1))
        assertFalse(repo.isUnlocked(2))
        assertEquals(1, repo.highestUnlockedLevel(1000))
        repo.recordCampaignCompletion(1, 0, 5, 1000, 0, 0)
        assertTrue(repo.isUnlocked(2))
        assertEquals(2, repo.highestUnlockedLevel(1000))
        assertEquals(1, repo.highestUnlockedLevel(1))
    }

    @Test
    fun dailyLoginRewardOncePerDayWithStreakAndDay7Bonus() = runTest {
        repo.ensureInitialized()
        val day1 = repo.claimDailyReward(100)!!
        assertEquals(20, day1.coins)
        assertNull(repo.claimDailyReward(100))
        var last = day1
        for (d in 101L..106L) last = repo.claimDailyReward(d)!!
        assertEquals(7, last.streak)
        assertEquals(1, last.bonusHints)
        assertEquals(80, last.coins)
        val broken = repo.claimDailyReward(110)!!
        assertEquals(1, broken.streak)
        assertEquals(WalletEntity.STARTING_HINTS + 1, wallet().hints)
    }

    @Test
    fun dailyChallengeRewardOncePerDay_andStreakCounts() = runTest {
        repo.ensureInitialized()
        val first = repo.recordDailyCompletion(200, 10, 0, 30, 60_000, 0, 0)
        assertNotNull(first)
        assertEquals(50, first!!.coinsEarned)
        assertNull(repo.recordDailyCompletion(200, 10, 0, 30, 50_000, 0, 0))
        assertEquals(150, wallet().coins)
        assertEquals(60, repo.recordDailyCompletion(201, 10, 1, 30, 60_000, 0, 0)!!.coinsEarned)
        assertEquals(2, repo.dailyStreak(201))
        assertEquals(2, repo.dailyStreak(202)) // today not played yet: streak still alive
        assertEquals(0, repo.dailyStreak(204))
    }

    @Test
    fun adRewardGrantedExactlyOncePerToken() = runTest {
        repo.ensureInitialized()
        assertTrue(repo.grantAdReward("token-1", RewardKind.HINT))
        assertFalse(repo.grantAdReward("token-1", RewardKind.HINT))
        assertFalse(repo.grantAdReward("token-1", RewardKind.HINT))
        assertEquals(WalletEntity.STARTING_HINTS + 1, wallet().hints)
        assertTrue(repo.grantAdReward("token-2", RewardKind.COINS))
        assertEquals(WalletEntity.STARTING_COINS + 30, wallet().coins)
        assertEquals(2L, repo.stats.first().adsWatched)
    }

    @Test
    fun hintsAndPurchasesRespectBalance() = runTest {
        repo.ensureInitialized()
        repeat(3) { assertTrue(repo.consumeHint()) }
        assertFalse(repo.consumeHint())
        assertTrue(repo.buyHints(1, ProgressRepository.HINT_PRICE))
        assertEquals(50, wallet().coins)
        assertFalse(repo.buyHints(3, 120))
        assertFalse(repo.buyTheme("neon", 600))
        assertTrue(repo.buyTheme("classic", 0))
        assertEquals(setOf("classic"), repo.ownedThemes.first())
        assertEquals(3L, repo.stats.first().hintsUsed)
    }

    @Test
    fun themePurchaseIsIdempotent() = runTest {
        repo.ensureInitialized()
        repo.grantAdReward("a", RewardKind.COINS); repo.grantAdReward("b", RewardKind.COINS); repo.grantAdReward("c", RewardKind.COINS)
        assertTrue(repo.buyTheme("ocean", 150))
        val after = wallet().coins
        assertTrue(repo.buyTheme("ocean", 150))
        assertEquals(after, wallet().coins)
        assertTrue("ocean" in repo.ownedThemes.first())
    }

    @Test
    fun deleteAllResetsEverything() = runTest {
        repo.ensureInitialized()
        repo.recordCampaignCompletion(1, 0, 5, 1000, 0, 0)
        repo.grantAdReward("x", RewardKind.HINT)
        repo.deleteAll()
        assertTrue(repo.progress.first().isEmpty())
        assertEquals(WalletEntity(), wallet())
        assertTrue(repo.grantAdReward("x", RewardKind.HINT)) // ledger cleared too
    }
}
