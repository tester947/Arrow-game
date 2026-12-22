package com.arrowescape.game

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.arrowescape.game.ads.AdMobAdService
import com.arrowescape.game.ads.AdService
import com.arrowescape.game.ads.InterstitialPolicy
import com.arrowescape.game.ads.NoAdsService
import com.arrowescape.game.audio.SoundManager
import com.arrowescape.game.data.BackupManager
import com.arrowescape.game.data.LevelRepository
import com.arrowescape.game.data.ProgressRepository
import com.arrowescape.game.data.SettingsRepository
import com.arrowescape.game.data.db.AppDatabase
import com.arrowescape.game.notifications.ReminderScheduler
import com.arrowescape.game.util.ConnectivityMonitor
import java.time.LocalDate

private val Context.settingsStore by preferencesDataStore(name = "settings")

/** Manual dependency container. Tests subclass it to swap ads, database or clock. */
open class AppContainer(protected val context: Context) {
    open val database: AppDatabase by lazy { AppDatabase.build(context) }
    open val settings: SettingsRepository by lazy { SettingsRepository(context.settingsStore) }
    open val levels: LevelRepository by lazy { LevelRepository(context.assets) }
    open val progress: ProgressRepository by lazy { ProgressRepository(database) }
    open val backup: BackupManager by lazy { BackupManager(database, settings) }
    open val connectivity: ConnectivityMonitor by lazy { ConnectivityMonitor(context) }
    open val ads: AdService by lazy {
        if (BuildConfig.ENABLE_ADS) AdMobAdService(context, connectivity) else NoAdsService
    }
    open val interstitialPolicy: InterstitialPolicy by lazy { InterstitialPolicy() }
    open val sounds: SoundManager by lazy { SoundManager(context) }
    open val reminders: ReminderScheduler by lazy { ReminderScheduler(context) }

    /** Today's date as an epoch day; overridable so tests can move time. */
    open fun today(): Long = LocalDate.now().toEpochDay()
}
