package com.arrowescape.game.data

import androidx.room.withTransaction
import com.arrowescape.game.data.db.AppDatabase
import com.arrowescape.game.data.db.DailyChallengeEntity
import com.arrowescape.game.data.db.LevelProgressEntity
import com.arrowescape.game.data.db.OwnedThemeEntity
import com.arrowescape.game.data.db.PlayerStatsEntity
import com.arrowescape.game.data.db.WalletEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupFile(
    val format: String = FORMAT,
    val version: Int = 1,
    val createdAt: Long,
    val progress: List<LevelProgressEntity>,
    val wallet: WalletEntity,
    val stats: PlayerStatsEntity,
    val daily: List<DailyChallengeEntity>,
    val themes: List<OwnedThemeEntity>,
    val settings: Settings,
) {
    companion object {
        const val FORMAT = "arrow-escape-backup"
    }
}

/** Exports and restores all progress as a JSON document chosen by the player (Storage Access Framework). */
class BackupManager(private val db: AppDatabase, private val settings: SettingsRepository) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val dao = db.gameDao()

    suspend fun export(): String {
        val file = db.withTransaction {
            BackupFile(
                createdAt = System.currentTimeMillis(),
                progress = dao.allProgress(),
                wallet = dao.wallet() ?: WalletEntity(),
                stats = dao.stats() ?: PlayerStatsEntity(),
                daily = dao.allDaily(),
                themes = dao.allThemes(),
                settings = settings.current(),
            )
        }
        return json.encodeToString(BackupFile.serializer(), file)
    }

    /** Replaces all local progress with the backup. Returns false (and changes nothing) for invalid input. */
    suspend fun restore(text: String): Boolean {
        val file = runCatching { json.decodeFromString(BackupFile.serializer(), text) }.getOrNull() ?: return false
        if (file.format != BackupFile.FORMAT) return false
        if (file.progress.any { it.levelId <= 0 || it.stars !in 1..3 }) return false
        db.withTransaction {
            dao.clearProgress(); dao.clearDaily(); dao.clearThemes()
            dao.insertAllProgress(file.progress)
            dao.insertAllDaily(file.daily)
            dao.insertAllThemes(file.themes)
            dao.upsertWallet(file.wallet.copy(id = 0))
            dao.upsertStats(file.stats.copy(id = 0))
        }
        settings.replace(file.settings.copy(onboardingDone = true))
        return true
    }
}
