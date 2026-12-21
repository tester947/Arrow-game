package com.arrowescape.game

import android.content.Context
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.arrowescape.game.ads.AdService
import com.arrowescape.game.ads.FakeAdService
import com.arrowescape.game.data.SettingsRepository
import com.arrowescape.game.data.db.AppDatabase
import com.arrowescape.game.util.ConnectivityMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.util.UUID

/** Connectivity that tests can flip to simulate airplane mode. */
class FakeConnectivity(context: Context) : ConnectivityMonitor(context) {
    val state = MutableStateFlow(true)
    override fun isOnline(): Boolean = state.value
    override val online: Flow<Boolean> get() = state
}

/** In-memory database, isolated DataStore, scripted ads and a controllable clock. */
class TestContainer(context: Context) : AppContainer(context) {
    override val database: AppDatabase by lazy { AppDatabase.build(context, inMemory = true) }
    override val settings: SettingsRepository by lazy {
        val file = File(context.filesDir, "test-${UUID.randomUUID()}.preferences_pb")
        SettingsRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) { file })
    }
    val fakeAds = FakeAdService()
    override val ads: AdService get() = fakeAds
    val fakeConnectivity by lazy { FakeConnectivity(context) }
    override val connectivity: ConnectivityMonitor get() = fakeConnectivity
    var day: Long = 20_000L
    override fun today(): Long = day
}

class TestApp : ArrowEscapeApp() {
    override fun onCreate() {
        WorkManagerTestInitHelper.initializeTestWorkManager(this, Configuration.Builder().build())
        super.onCreate()
    }

    override fun createContainer(): AppContainer = TestContainer(this)
}
