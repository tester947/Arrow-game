package com.arrowescape.game.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    // Level progress
    @Query("SELECT * FROM level_progress ORDER BY levelId")
    fun observeProgress(): Flow<List<LevelProgressEntity>>

    @Query("SELECT * FROM level_progress ORDER BY levelId")
    suspend fun allProgress(): List<LevelProgressEntity>

    @Query("SELECT * FROM level_progress WHERE levelId = :id")
    suspend fun progress(id: Int): LevelProgressEntity?

    @Query("SELECT COALESCE(MAX(levelId), 0) FROM level_progress")
    suspend fun highestCompleted(): Int

    @Upsert
    suspend fun upsertProgress(p: LevelProgressEntity)

    // Wallet
    @Query("SELECT * FROM wallet WHERE id = 0")
    fun observeWallet(): Flow<WalletEntity?>

    @Query("SELECT * FROM wallet WHERE id = 0")
    suspend fun wallet(): WalletEntity?

    @Upsert
    suspend fun upsertWallet(w: WalletEntity)

    // Stats
    @Query("SELECT * FROM player_stats WHERE id = 0")
    fun observeStats(): Flow<PlayerStatsEntity?>

    @Query("SELECT * FROM player_stats WHERE id = 0")
    suspend fun stats(): PlayerStatsEntity?

    @Upsert
    suspend fun upsertStats(s: PlayerStatsEntity)

    // Daily challenge
    @Query("SELECT * FROM daily_challenge ORDER BY epochDay DESC")
    fun observeDaily(): Flow<List<DailyChallengeEntity>>

    @Query("SELECT * FROM daily_challenge ORDER BY epochDay DESC")
    suspend fun allDaily(): List<DailyChallengeEntity>

    @Query("SELECT * FROM daily_challenge WHERE epochDay = :day")
    suspend fun daily(day: Long): DailyChallengeEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDaily(d: DailyChallengeEntity): Long

    // Themes
    @Query("SELECT * FROM owned_theme")
    fun observeThemes(): Flow<List<OwnedThemeEntity>>

    @Query("SELECT * FROM owned_theme")
    suspend fun allThemes(): List<OwnedThemeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTheme(t: OwnedThemeEntity): Long

    // Reward ledger
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGrant(g: RewardGrantEntity): Long

    @Query("SELECT COUNT(*) FROM reward_grant")
    suspend fun grantCount(): Int

    // Bulk replace (restore) and delete
    @Query("DELETE FROM level_progress") suspend fun clearProgress()
    @Query("DELETE FROM wallet") suspend fun clearWallet()
    @Query("DELETE FROM player_stats") suspend fun clearStats()
    @Query("DELETE FROM daily_challenge") suspend fun clearDaily()
    @Query("DELETE FROM owned_theme") suspend fun clearThemes()
    @Query("DELETE FROM reward_grant") suspend fun clearGrants()

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllProgress(p: List<LevelProgressEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllDaily(d: List<DailyChallengeEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllThemes(t: List<OwnedThemeEntity>)
}
