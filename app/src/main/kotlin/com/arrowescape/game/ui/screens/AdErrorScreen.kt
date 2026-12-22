package com.arrowescape.game.ui.screens

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.arrowescape.game.R
import com.arrowescape.game.ads.AdUnavailableReason
import com.arrowescape.game.ads.RewardOutcome
import com.arrowescape.game.data.RewardKind
import com.arrowescape.game.ui.LocalAppContainer
import kotlinx.coroutines.flow.first
import com.arrowescape.game.util.onMain
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Screen 15: shown only when the player asked for an optional rewarded ad and none is available.
 * Offers to retry or to continue without the ad. Gameplay never routes through here.
 */
@Composable
fun AdErrorScreen(kind: RewardKind, initialReason: AdUnavailableReason, onRewarded: () -> Unit, onContinue: () -> Unit) {
    val container = LocalAppContainer.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf(initialReason) }
    var loading by remember { mutableStateOf(false) }
    val offline = reason == AdUnavailableReason.OFFLINE

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(32.dp).testTag("ad_error_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(if (offline) Icons.Filled.CloudOff else Icons.Filled.HourglassEmpty, null, Modifier.size(72.dp))
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(if (offline) R.string.ad_offline_title else R.string.ad_unavailable_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag(if (offline) "ad_error_offline" else "ad_error_unavailable"),
        )
        Spacer(Modifier.height(8.dp))
        Text(stringResource(if (offline) R.string.ad_offline_body else R.string.ad_unavailable_body), textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        if (loading) {
            CircularProgressIndicator()
            Text(stringResource(R.string.ad_loading))
        } else {
            Button(
                onClick = {
                    val act = activity ?: return@Button
                    loading = true
                    scope.launch {
                        container.ads.preloadRewarded()
                        withTimeoutOrNull(8_000) { container.ads.rewardedReady.first { it } }
                        container.ads.showRewarded(act) { outcome ->
                            when (outcome) {
                                is RewardOutcome.Earned -> scope.launch {
                                    container.progress.grantAdReward(outcome.token, kind)
                                    onMain {
                                        loading = false
                                        onRewarded()
                                    }
                                }
                                RewardOutcome.Skipped -> { loading = false; onContinue() }
                                is RewardOutcome.Unavailable -> { loading = false; reason = outcome.reason }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("retry_ad"),
            ) { Text(stringResource(R.string.retry_ad)) }
            OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth().testTag("continue_without_ad")) {
                Text(stringResource(R.string.continue_without_ad))
            }
        }
    }
}
