package com.arrowescape.game.ui.screens

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arrowescape.game.R
import com.arrowescape.game.ads.RewardOutcome
import com.arrowescape.game.data.RewardKind
import com.arrowescape.game.data.Settings
import com.arrowescape.game.data.db.WalletEntity
import com.arrowescape.game.ui.LocalAppContainer
import com.arrowescape.game.ui.components.SimpleTopBar
import com.arrowescape.game.ui.components.WalletChips
import com.arrowescape.game.ui.theme.BoardThemes
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class HintPack(val count: Int, val price: Int)

val HINT_PACKS = listOf(HintPack(3, 120), HintPack(10, 350))

/** Screen 12: earned coins, hint packs, board themes, daily reward link and optional ad rewards. No real-money purchases. */
@Composable
fun ShopScreen(
    rewardGranted: StateFlow<Boolean>?,
    onRewardConsumed: () -> Unit,
    onBack: () -> Unit,
    onAdUnavailable: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val activity = LocalActivity.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val wallet by container.progress.wallet.collectAsStateWithLifecycle(WalletEntity())
    val owned by container.progress.ownedThemes.collectAsStateWithLifecycle(setOf("classic"))
    val settings by container.settings.settings.collectAsStateWithLifecycle(Settings())
    val granted = rewardGranted?.collectAsState()?.value ?: false
    LaunchedEffect(granted) {
        if (granted) {
            snackbar.showSnackbar(resources.getString(R.string.shop_ad_reward, RewardKind.COINS.coins))
            onRewardConsumed()
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().testTag("shop_screen")) {
        SimpleTopBar(stringResource(R.string.shop), onBack) { WalletChips(wallet.coins, wallet.hints, Modifier.padding(end = 8.dp)) }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text(stringResource(R.string.shop_hint_packs), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(HINT_PACKS) { pack ->
                ShopRow(stringResource(R.string.shop_hint_pack, pack.count)) {
                    Button(
                        enabled = wallet.coins >= pack.price,
                        onClick = {
                            scope.launch {
                                if (container.progress.buyHints(pack.count, pack.price)) {
                                    snackbar.showSnackbar(resources.getString(R.string.shop_purchase_done))
                                }
                            }
                        },
                        modifier = Modifier.testTag("buy_hints_${pack.count}"),
                    ) { Text(stringResource(R.string.shop_buy_for, pack.price)) }
                }
            }
            item { Text(stringResource(R.string.shop_themes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(BoardThemes.all, key = { it.id }) { theme ->
                ShopRow(stringResource(theme.nameRes), preview = {
                    Row { theme.arrows.take(4).forEach { Box(Modifier.size(14.dp).background(it, RoundedCornerShape(3.dp))); Spacer(Modifier.width(3.dp)) } }
                }) {
                    when {
                        settings.selectedTheme == theme.id -> OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.testTag("theme_${theme.id}_selected")) {
                            Text(stringResource(R.string.shop_selected))
                        }
                        theme.id in owned -> OutlinedButton(onClick = { scope.launch { container.settings.setTheme(theme.id) } }, modifier = Modifier.testTag("theme_${theme.id}_use")) {
                            Text(stringResource(R.string.shop_select))
                        }
                        else -> Button(
                            enabled = wallet.coins >= theme.price,
                            onClick = {
                                scope.launch {
                                    if (container.progress.buyTheme(theme.id, theme.price)) container.settings.setTheme(theme.id)
                                }
                            },
                            modifier = Modifier.testTag("theme_${theme.id}_buy"),
                        ) { Text(stringResource(R.string.shop_buy_for, theme.price)) }
                    }
                }
            }
            if (container.ads.adsEnabled) {
                item { Text(stringResource(R.string.shop_free_coins), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                item {
                    OutlinedButton(
                        onClick = {
                            val act = activity ?: return@OutlinedButton
                            container.ads.showRewarded(act) { outcome ->
                                when (outcome) {
                                    is RewardOutcome.Earned -> scope.launch {
                                        if (container.progress.grantAdReward(outcome.token, RewardKind.COINS)) {
                                            snackbar.showSnackbar(resources.getString(R.string.shop_ad_reward, RewardKind.COINS.coins))
                                        }
                                    }
                                    RewardOutcome.Skipped -> Unit
                                    is RewardOutcome.Unavailable -> onAdUnavailable(outcome.reason.name)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("watch_ad_coins"),
                    ) { Text(stringResource(R.string.shop_watch_ad_coins, RewardKind.COINS.coins)) }
                }
            }
        }
        SnackbarHost(snackbar)
        container.ads.Banner(Modifier)
    }
}

@Composable
private fun ShopRow(title: String, preview: @Composable () -> Unit = {}, action: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                preview()
            }
            action()
        }
    }
}
