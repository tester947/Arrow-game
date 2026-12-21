package com.arrowescape.game.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LevelProgressEntity::class,
        WalletEntity::class,
        PlayerStatsEntity::class,
        DailyChallengeEntity::class,
        OwnedThemeEntity::class,
        RewardGrantEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        const val NAME = "arrow_escape.db"

        fun build(context: Context, inMemory: Boolean = false): AppDatabase {
            val builder = if (inMemory) {
                Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            } else {
                Room.databaseBuilder(context, AppDatabase::class.java, NAME)
            }
            // Future schema changes must ship explicit Migrations; never wipe player progress.
            return builder.build()
        }
    }
}
