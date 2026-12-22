package com.arrowescape.game

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.arrowescape.game.ui.ArrowEscapeRoot
import com.arrowescape.game.ui.LocalAppContainer

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as ArrowEscapeApp).container
        // Consent + ads start in the background; gameplay never waits for them.
        container.ads.start(this)
        setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                ArrowEscapeRoot()
            }
        }
    }
}
