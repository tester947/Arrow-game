package com.arrowescape.game.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "level_progress")
data class LevelProgressEntity(
    @PrimaryKey val levelId: Int,
    val stars: Int,
    val bestMoves: Int,
    val bestTimeMs: Long,
    val bestMistakes: Int,
    val completions: Int,
    val firstCompletedAt: Long,
    val lastPlayedAt: Long,
)

/** Single-row wallet (id = 0). Coins, hints and the daily-login reward live here so grants are transactional. */
@Serializable
@Entity(tableName = "wallet")
data class WalletEntity(
    @PrimaryKey val id: Int = 0,
    val coins: Int = STARTING_COINS,
    val hints: Int = STARTING_HINTS,
    val lastDailyRewardDay: Long = -1,
    val dailyRewardStreak: Int = 0,
) {
    companion object {
        const val STARTING_COINS = 100
        const val STARTING_HINTS = 3
    }
}

/** Single-row lifetime statistics (id = 0). */
@Serializable
@Entity(tableName = "player_stats")
data class PlayerStatsEntity(
    @PrimaryKey val id: Int = 0,
    val totalMoves: Long = 0,
    val totalMistakes: Long = 0,
    val totalPlayTimeMs: Long = 0,
    val levelsStarted: Long = 0,
    val levelsFailed: Long = 0,
    val hintsUsed: Long = 0,
    val undosUsed: Long = 0,
    val adsWatched: Long = 0,
    val lastPlayedLevel: Int = 0,
)

@Serializable
@Entity(tableName = "daily_challenge")
data class DailyChallengeEntity(
    @PrimaryKey val epochDay: Long,
    val boardSize: Int,
    val stars: Int,
    val moves: Int,
    val timeMs: Long,
    val coinsEarned: Int,
    val completedAt: Long,
)

@Serializable
@Entity(tableName = "owned_theme")
data class OwnedThemeEntity(@PrimaryKey val themeId: String, val purchasedAt: Long)

/**
 * Idempotency ledger for rewarded ads: a reward token can only be granted once,
 * even if the ad SDK delivers its callback twice.
 */
@Entity(tableName = "reward_grant")
data class RewardGrantEntity(@PrimaryKey val token: String, val kind: String, val grantedAt: Long)
