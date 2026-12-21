package com.arrowescape.game.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.arrowescape.game.BuildConfig
import com.arrowescape.game.R
import com.arrowescape.game.ui.LocalAppContainer
import com.arrowescape.game.ui.theme.Gold
import com.arrowescape.game.util.onMain
import kotlinx.coroutines.delay

/** Screen 1: logo animation, database init, progress load, asset validation, then navigate. */
@Composable
fun SplashScreen(onReady: (onboardingDone: Boolean) -> Unit) {
    val container = LocalAppContainer.current
    var step by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    val rise = remember { Animatable(0f) }

    LaunchedEffect(Unit) { rise.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    LaunchedEffect(attempt) {
        failed = false
        step = 0
        container.progress.ensureInitialized() // opens Room, creates wallet/stats rows
        step = 1
        container.progress.highestUnlockedLevel(BuildConfig.LEVEL_COUNT) // warms progress
        val settings = container.settings.current()
        step = 2
        val ok = container.levels.validateAssets(BuildConfig.LEVEL_COUNT)
        if (!ok) {
            failed = true
            return@LaunchedEffect
        }
        container.sounds.preload()
        delay(400)
        onMain { onReady(settings.onboardingDone) }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp).testTag("splash_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(120.dp).graphicsLayer { translationY = (1f - rise.value) * 80f; alpha = rise.value }) {
            val w = size.width
            val path = Path().apply {
                moveTo(w * 0.5f, 0f); lineTo(w * 0.9f, w * 0.42f); lineTo(w * 0.64f, w * 0.42f)
                lineTo(w * 0.64f, w); lineTo(w * 0.36f, w); lineTo(w * 0.36f, w * 0.42f); lineTo(w * 0.1f, w * 0.42f); close()
            }
            drawPath(path, Gold)
            drawCircle(Gold.copy(alpha = 0.2f), radius = w * 0.08f, center = Offset(w * 0.5f, w * 1.1f))
        }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.tagline), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        if (failed) {
            Text(stringResource(R.string.splash_error), textAlign = TextAlign.Center, modifier = Modifier.testTag("splash_error"))
            Spacer(Modifier.height(12.dp))
            Button(onClick = { attempt++ }) { Text(stringResource(R.string.retry)) }
        } else {
            LinearProgressIndicator(progress = { (step + 1) / 3f }, modifier = Modifier.testTag("splash_progress"))
            Spacer(Modifier.height(8.dp))
            Text(
                when (step) {
                    0 -> stringResource(R.string.splash_loading_db)
                    1 -> stringResource(R.string.splash_loading_progress)
                    else -> stringResource(R.string.splash_checking_levels, BuildConfig.LEVEL_COUNT)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
