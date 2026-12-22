package com.arrowescape.game

import android.app.Application
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

open class ArrowEscapeApp : Application() {
    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        container = createContainer()
        ProcessLifecycleOwner.get().lifecycle.addObserver(container.sounds)
        appScope.launch { container.settings.settings.collect { container.sounds.apply(it) } }
    }

    protected open fun createContainer(): AppContainer = AppContainer(this)
}
