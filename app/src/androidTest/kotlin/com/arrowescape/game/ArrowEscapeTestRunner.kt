package com.arrowescape.game

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import com.arrowescape.game.ads.AdService
import com.arrowescape.game.ads.FakeAdService
import com.arrowescape.game.util.ConnectivityMonitor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Instrumentation runner that boots the app with deterministic ads (no live ad inventory in CI). */
class ArrowEscapeTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(cl, E2EApp::class.java.name, context)
}

class E2EConnectivity(context: Context) : ConnectivityMonitor(context) {
    val forcedOnline = MutableStateFlow(true)
    override fun isOnline(): Boolean = forcedOnline.value
    override val online: Flow<Boolean> get() = forcedOnline
}

/** Real Room database and DataStore on disk (so restarts are realistic); only ads and connectivity are scripted. */
class E2EContainer(context: Context) : AppContainer(context) {
    val fakeAds = FakeAdService()
    override val ads: AdService get() = fakeAds
    val fakeConnectivity by lazy { E2EConnectivity(context) }
    override val connectivity: ConnectivityMonitor get() = fakeConnectivity
}

class E2EApp : ArrowEscapeApp() {
    override fun createContainer(): AppContainer = E2EContainer(this)
}
