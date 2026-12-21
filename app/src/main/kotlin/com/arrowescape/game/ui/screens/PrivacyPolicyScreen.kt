package com.arrowescape.game.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.arrowescape.game.BuildConfig
import com.arrowescape.game.R
import com.arrowescape.game.ui.components.SimpleTopBar

/** Bundled privacy policy (readable offline) plus a link to the hosted copy required by Google Play. */
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val text = remember { runCatching { context.assets.open("privacy_policy.txt").bufferedReader().use { it.readText() } }.getOrDefault("") }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().testTag("privacy_screen")) {
        SimpleTopBar(stringResource(R.string.privacy_policy), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            if (BuildConfig.PRIVACY_POLICY_URL.isNotBlank()) {
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, BuildConfig.PRIVACY_POLICY_URL.toUri())) }
                }) { Text(stringResource(R.string.open_online)) }
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("privacy_text"))
        }
    }
}
