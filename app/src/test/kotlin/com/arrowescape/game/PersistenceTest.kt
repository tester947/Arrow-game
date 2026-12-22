package com.arrowescape.game

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.arrowescape.game.data.BackupManager
import com.arrowescape.game.data.ProgressRepository
import com.arrowescape.game.data.RewardKind
import com.arrowescape.game.data.SettingsRepository
import com.arrowescape.game.data.db.AppDatabase
import com.arrowescape.game.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PersistenceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun settingsPersistAcrossRestarts() = runTest {
        val file = File(context.filesDir, "persist-test.preferences_pb").apply { delete() }
        val job1 = SupervisorJob()
        val scope1 = CoroutineScope(Dispatchers.IO + job1)
        val repo1 = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope1) { file })
        repo1.setMusic(false)
        repo1.setVibration(false)
        repo1.setTheme("ocean")
        repo1.setOnboardingDone(true)
        job1.cancelAndJoin()
        // A new DataStore instance on the same file simulates an app restart.
        val scope2 = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val repo2 = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope2) { file })
        val s = repo2.settings.first()
        assertFalse(s.musicOn)
        assertFalse(s.vibrationOn)
        assertTrue(s.sfxOn)
        assertEquals("ocean", s.selectedTheme)
        assertTrue(s.onboardingDone)
        scope2.cancel()
    }

    @Test
    fun roomProgressSurvivesReopen() = runTest {
        val name = "reopen-test.db"
        context.deleteDatabase(name)
        val db1 = androidx.room.Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        ProgressRepository(db1).apply {
            ensureInitialized()
            recordCampaignCompletion(1, 0, 7, 5_000, 0, 0)
            recordCampaignCompletion(2, 1, 9, 6_000, 0, 0)
        }
        db1.close()
        val db2 = androidx.room.Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        val repo = ProgressRepository(db2)
        assertEquals(3, repo.highestUnlockedLevel(1000))
        assertEquals(2, repo.levelProgress(2)!!.stars)
        assertEquals(100 + 25 + 20, repo.wallet.first().coins)
        db2.close()
    }

    @Test
    fun backupRoundTripRestoresEverything_andRejectsGarbage() = runTest {
        val db = AppDatabase.build(context, inMemory = true)
        val file = File(context.filesDir, "backup-test.preferences_pb").apply { delete() }
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { file })
        val repo = ProgressRepository(db)
        val backup = BackupManager(db, settings)
        repo.ensureInitialized()
        repo.recordCampaignCompletion(1, 0, 7, 5_000, 0, 0)
        repo.recordDailyCompletion(300, 10, 0, 20, 40_000, 0, 0)
        repo.grantAdReward("t", RewardKind.COINS)
        repo.buyTheme("ocean", 200)
        settings.setTheme("ocean")
        val json = backup.export()
        val walletBefore = repo.wallet.first()

        repo.deleteAll()
        settings.clear()
        assertTrue(repo.progress.first().isEmpty())

        assertTrue(backup.restore(json))
        assertEquals(1, repo.progress.first().size)
        assertEquals(walletBefore, repo.wallet.first())
        assertEquals(listOf(300L), repo.dailyHistory.first().map { it.epochDay })
        assertTrue("ocean" in repo.ownedThemes.first())
        assertEquals("ocean", settings.current().selectedTheme)

        assertFalse(backup.restore("not json"))
        assertFalse(backup.restore("""{"format":"other","createdAt":0}"""))
        assertEquals(1, repo.progress.first().size)
        db.close()
        scope.cancel()
    }

    @Test
    fun dailyReminderSchedulesAndCancels() {
        val scheduler = ReminderScheduler(context)
        scheduler.setEnabled(true)
        val wm = WorkManager.getInstance(context)
        val infos = wm.getWorkInfosForUniqueWork(ReminderScheduler.WORK_NAME).get()
        assertEquals(1, infos.size)
        assertEquals(WorkInfo.State.ENQUEUED, infos.first().state)
        scheduler.setEnabled(false)
        assertEquals(WorkInfo.State.CANCELLED, wm.getWorkInfosForUniqueWork(ReminderScheduler.WORK_NAME).get().first().state)
    }
}
