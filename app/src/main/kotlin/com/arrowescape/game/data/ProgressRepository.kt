package com.arrowescape.game.data

import androidx.room.withTransaction
import com.arrowescape.engine.Campaign
import com.arrowescape.engine.Scoring
import com.arrowescape.game.data.db.AppDatabase
import com.arrowescape.game.data.db.DailyChallengeEntity
import com.arrowescape.game.data.db.LevelProgressEntity
import com.arrowescape.game.data.db.OwnedThemeEntity
import com.arrowescape.game.data.db.PlayerStatsEntity
import com.arrowescape.game.data.db.RewardGrantEntity
import com.arrowescape.game.data.db.WalletEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class CompletionResult(
    val stars: Int,
    val coinsEarned: Int,
    val previousStars: Int?,
    val newBestTime: Boolean,
    val newBestMoves: Boolean,
)

data class DailyRewardResult(val coins: Int, val bonusHints: Int, val streak: Int)

enum class RewardKind(val coins: Int, val hints: Int) {
    HINT(0, 1),
    COINS(30, 0),
}

/**
 * All persistent game state lives in Room. Every grant of coins/hints happens inside
 * a transaction together with the record that justifies it, so rewards are added
 * exactly once even if a screen is recreated or a callback fires twice.
 */
class ProgressRepository(private val db: AppDatabase, private val now: () -> Long = System::currentTimeMillis) {
    private val dao = db.gameDao()

    val progress: Flow<List<LevelProgressEntity>> = dao.observeProgress()
    val wallet: Flow<WalletEntity> = dao.observeWallet().map { it ?: WalletEntity() }
    val stats: Flow<PlayerStatsEntity> = dao.observeStats().map { it ?: PlayerStatsEntity() }
    val dailyHistory: Flow<List<DailyChallengeEntity>> = dao.observeDaily()
    val ownedThemes: Flow<Set<String>> = dao.observeThemes().map { list -> list.map { it.themeId }.toSet() + FREE_THEME }

    /** Creates the singleton rows on first launch. Safe to call every launch. */
    suspend fun ensureInitialized() = db.withTransaction {
        if (dao.wallet() == null) dao.upsertWallet(WalletEntity())
        if (dao.stats() == null) dao.upsertStats(PlayerStatsEntity())
    }

    suspend fun highestUnlockedLevel(totalLevels: Int): Int =
        (dao.highestCompleted() + 1).coerceAtMost(totalLevels)

    suspend fun levelProgress(levelId: Int): LevelProgressEntity? = dao.progress(levelId)

    suspend fun isUnlocked(levelId: Int): Boolean = levelId == 1 || dao.progress(levelId - 1) != null

    suspend fun recordLevelStarted(levelId: Int) = db.withTransaction {
        val s = dao.stats() ?: PlayerStatsEntity()
        dao.upsertStats(s.copy(levelsStarted = s.levelsStarted + 1, lastPlayedLevel = levelId))
    }

    suspend fun recordCampaignCompletion(
        levelId: Int,
        mistakes: Int,
        moves: Int,
        timeMs: Long,
        hintsUsed: Int,
        undosUsed: Int,
    ): CompletionResult = db.withTransaction {
        val stars = Scoring.stars(mistakes)
        val old = dao.progress(levelId)
        val coins = Scoring.coinsFor(stars, old?.stars)
        val t = now()
        dao.upsertProgress(
            LevelProgressEntity(
                levelId = levelId,
                stars = maxOf(stars, old?.stars ?: 0),
                bestMoves = minOf(moves, old?.bestMoves ?: Int.MAX_VALUE),
                bestTimeMs = minOf(timeMs, old?.bestTimeMs ?: Long.MAX_VALUE),
                bestMistakes = minOf(mistakes, old?.bestMistakes ?: Int.MAX_VALUE),
                completions = (old?.completions ?: 0) + 1,
                firstCompletedAt = old?.firstCompletedAt ?: t,
                lastPlayedAt = t,
            ),
        )
        addCoinsInternal(coins, 0)
        addPlayStats(moves, mistakes, timeMs, hintsUsed, undosUsed, failed = false)
        CompletionResult(
            stars = stars,
            coinsEarned = coins,
            previousStars = old?.stars,
            newBestTime = old != null && timeMs < old.bestTimeMs,
            newBestMoves = old != null && moves < old.bestMoves,
        )
    }

    suspend fun recordFailure(moves: Int, mistakes: Int, timeMs: Long, hintsUsed: Int, undosUsed: Int) =
        db.withTransaction { addPlayStats(moves, mistakes, timeMs, hintsUsed, undosUsed, failed = true) }

    /** Grants the daily-challenge reward once per day. Returns null if today was already completed. */
    suspend fun recordDailyCompletion(epochDay: Long, boardSize: Int, mistakes: Int, moves: Int, timeMs: Long, hintsUsed: Int, undosUsed: Int): CompletionResult? =
        db.withTransaction {
            val stars = Scoring.stars(mistakes)
            val streakBefore = dailyStreak(epochDay - 1)
            val coins = dailyRewardCoins(streakBefore + 1)
            val inserted = dao.insertDaily(DailyChallengeEntity(epochDay, boardSize, stars, moves, timeMs, coins, now()))
            addPlayStats(moves, mistakes, timeMs, hintsUsed, undosUsed, failed = false)
            if (inserted == -1L) return@withTransaction null
            addCoinsInternal(coins, 0)
            CompletionResult(stars, coins, null, newBestTime = false, newBestMoves = false)
        }

    suspend fun dailyFor(epochDay: Long): DailyChallengeEntity? = dao.daily(epochDay)

    /** Consecutive completed daily challenges ending at [endDay] (or the day before if [endDay] is not done yet). */
    suspend fun dailyStreak(endDay: Long): Int {
        val days = dao.allDaily().map { it.epochDay }.toHashSet()
        var d = if (endDay in days) endDay else endDay - 1
        var streak = 0
        while (d in days) { streak++; d-- }
        return streak
    }

    /** Daily login reward. Streak continues if claimed yesterday; day 7 adds a bonus hint. */
    suspend fun claimDailyReward(today: Long): DailyRewardResult? = db.withTransaction {
        val w = dao.wallet() ?: WalletEntity()
        if (w.lastDailyRewardDay == today) return@withTransaction null
        val streak = if (w.lastDailyRewardDay == today - 1) w.dailyRewardStreak + 1 else 1
        val coins = loginRewardCoins(streak)
        val hints = if (streak % 7 == 0) 1 else 0
        dao.upsertWallet(w.copy(coins = w.coins + coins, hints = w.hints + hints, lastDailyRewardDay = today, dailyRewardStreak = streak))
        DailyRewardResult(coins, hints, streak)
    }

    /** Spends one hint from the wallet. Returns false if none are left. */
    suspend fun consumeHint(): Boolean = db.withTransaction {
        val w = dao.wallet() ?: WalletEntity()
        if (w.hints <= 0) return@withTransaction false
        dao.upsertWallet(w.copy(hints = w.hints - 1))
        val s = dao.stats() ?: PlayerStatsEntity()
        dao.upsertStats(s.copy(hintsUsed = s.hintsUsed + 1))
        true
    }

    suspend fun buyHints(count: Int, price: Int): Boolean = spend(price) { it.copy(hints = it.hints + count) }

    suspend fun buyTheme(themeId: String, price: Int): Boolean = db.withTransaction {
        if (dao.allThemes().any { it.themeId == themeId } || themeId == FREE_THEME) return@withTransaction true
        val ok = spend(price) { it }
        if (ok) dao.insertTheme(OwnedThemeEntity(themeId, now()))
        ok
    }

    /** Grants an ad reward exactly once per [token]. Returns true only for the first call with a token. */
    suspend fun grantAdReward(token: String, kind: RewardKind): Boolean = db.withTransaction {
        if (dao.insertGrant(RewardGrantEntity(token, kind.name, now())) == -1L) return@withTransaction false
        addCoinsInternal(kind.coins, kind.hints)
        val s = dao.stats() ?: PlayerStatsEntity()
        dao.upsertStats(s.copy(adsWatched = s.adsWatched + 1))
        true
    }

    suspend fun recordUndo() = db.withTransaction {
        val s = dao.stats() ?: PlayerStatsEntity()
        dao.upsertStats(s.copy(undosUsed = s.undosUsed + 1))
    }

    suspend fun deleteAll() = db.withTransaction {
        dao.clearProgress(); dao.clearWallet(); dao.clearStats(); dao.clearDaily(); dao.clearThemes(); dao.clearGrants()
        dao.upsertWallet(WalletEntity())
        dao.upsertStats(PlayerStatsEntity())
    }

    private suspend fun spend(price: Int, change: (WalletEntity) -> WalletEntity): Boolean = db.withTransaction {
        val w = dao.wallet() ?: WalletEntity()
        if (w.coins < price) return@withTransaction false
        dao.upsertWallet(change(w.copy(coins = w.coins - price)))
        true
    }

    private suspend fun addCoinsInternal(coins: Int, hints: Int) {
        if (coins == 0 && hints == 0) return
        val w = dao.wallet() ?: WalletEntity()
        dao.upsertWallet(w.copy(coins = w.coins + coins, hints = w.hints + hints))
    }

    private suspend fun addPlayStats(moves: Int, mistakes: Int, timeMs: Long, hints: Int, undos: Int, failed: Boolean) {
        val s = dao.stats() ?: PlayerStatsEntity()
        dao.upsertStats(
            s.copy(
                totalMoves = s.totalMoves + moves,
                totalMistakes = s.totalMistakes + mistakes,
                totalPlayTimeMs = s.totalPlayTimeMs + timeMs,
                levelsFailed = s.levelsFailed + if (failed) 1 else 0,
                undosUsed = s.undosUsed + undos,
            ),
        )
    }

    companion object {
        const val FREE_THEME = "classic"
        const val HINT_PRICE = 50

        fun dailyRewardCoins(streak: Int): Int = 50 + 10 * (streak.coerceIn(1, 7) - 1)
        fun loginRewardCoins(streak: Int): Int = 20 + 10 * ((streak - 1) % 7)

        val totalCampaignLevels: Int get() = Campaign.totalLevels
    }
}
