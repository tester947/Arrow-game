package com.arrowescape.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arrowescape.game.R
import com.arrowescape.game.data.ProgressRepository
import com.arrowescape.game.data.db.WalletEntity
import com.arrowescape.game.ui.LocalAppContainer
import com.arrowescape.game.ui.components.WalletChips
import com.arrowescape.game.ui.theme.Gold
import kotlinx.coroutines.launch

/** Screen 3: continue, campaign, daily challenge, daily reward, profile, settings, shop, coins and hints. */
@Composable
fun HomeScreen(
    onPlayLevel: (Int) -> Unit,
    onCampaign: () -> Unit,
    onDaily: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    onShop: () -> Unit,
) {
    val container = LocalAppContainer.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val wallet by container.progress.wallet.collectAsStateWithLifecycle(WalletEntity())
    val progress by container.progress.progress.collectAsStateWithLifecycle(emptyList())
    val online by container.connectivity.online.collectAsStateWithLifecycle(true)
    val total = container.levels.levelCount
    var continueLevel by remember { mutableIntStateOf(1) }
    LaunchedEffect(progress) { continueLevel = container.progress.highestUnlockedLevel(total) }

    val today = container.today()
    val canClaim = wallet.lastDailyRewardDay != today
    val nextStreak = if (wallet.lastDailyRewardDay == today - 1) wallet.dailyRewardStreak + 1 else 1
    val allDone = progress.size >= total

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().testTag("home_screen")) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                WalletChips(wallet.coins, wallet.hints)
            }
            if (!online) {
                Row(Modifier.padding(top = 8.dp).testTag("offline_badge"), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CloudOff, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.offline_badge), style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { onPlayLevel(continueLevel) },
                modifier = Modifier.fillMaxWidth().height(64.dp).testTag("continue_button"),
            ) {
                Icon(Icons.Filled.PlayArrow, null)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (allDone) stringResource(R.string.all_levels_done) else stringResource(R.string.continue_level, continueLevel),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Icons.Filled.Map, stringResource(R.string.campaign), "campaign_button", onCampaign, Modifier.weight(1f))
                Tile(Icons.Filled.CalendarMonth, stringResource(R.string.daily_challenge), "daily_button", onDaily, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Card(Modifier.fillMaxWidth().testTag("daily_reward_card")) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CardGiftcard, null, tint = Gold, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.daily_reward), fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(R.string.daily_reward_streak, if (canClaim) nextStreak else wallet.dailyRewardStreak),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (canClaim && nextStreak % 7 == 0) Text(stringResource(R.string.daily_reward_bonus_hint), style = MaterialTheme.typography.bodySmall, color = Gold)
                    }
                    Button(
                        enabled = canClaim,
                        onClick = {
                            scope.launch {
                                container.progress.claimDailyReward(today)?.let {
                                    container.sounds.play(com.arrowescape.game.audio.Sfx.COIN)
                                    snackbar.showSnackbar(resources.getString(R.string.shop_ad_reward, it.coins))
                                }
                            }
                        },
                        modifier = Modifier.testTag("claim_daily_reward"),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold),
                    ) {
                        Text(
                            if (canClaim) stringResource(R.string.daily_reward_claim, ProgressRepository.loginRewardCoins(nextStreak))
                            else stringResource(R.string.daily_reward_claimed),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Icons.Filled.Storefront, stringResource(R.string.shop), "shop_button", onShop, Modifier.weight(1f))
                Tile(Icons.Filled.Person, stringResource(R.string.profile), "profile_button", onProfile, Modifier.weight(1f))
                Tile(Icons.Filled.Settings, stringResource(R.string.settings), "settings_button", onSettings, Modifier.weight(1f))
            }
        }
        SnackbarHost(snackbar)
        container.ads.Banner(Modifier)
    }
}

@Composable
private fun Tile(icon: ImageVector, label: String, tag: String, onClick: () -> Unit, modifier: Modifier) {
    FilledTonalButton(onClick = onClick, modifier = modifier.height(84.dp).testTag(tag)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null)
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
