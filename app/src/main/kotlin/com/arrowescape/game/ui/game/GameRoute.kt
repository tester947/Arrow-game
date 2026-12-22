package com.arrowescape.game.ui.game

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.arrowescape.game.R
import com.arrowescape.game.ads.RewardOutcome
import com.arrowescape.game.data.RewardKind
import com.arrowescape.game.data.Settings
import com.arrowescape.game.data.db.WalletEntity
import com.arrowescape.game.ui.LocalAppContainer
import com.arrowescape.game.ui.theme.BoardThemes
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Wires [GameScreen] to its ViewModel, the wallet, settings and the ad service. */
@Composable
fun GameRoute(
    mode: GameMode,
    rewardGranted: StateFlow<Boolean>?,
    onRewardConsumed: () -> Unit,
    onExitHome: () -> Unit,
    onLevelMap: () -> Unit,
    onNextLevel: (Int) -> Unit,
    onAdUnavailable: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val vm: GameViewModel = viewModel(
        key = mode.toString(),
        factory = viewModelFactory { initializer { GameViewModel(container, mode) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val wallet by container.progress.wallet.collectAsStateWithLifecycle(WalletEntity())
    val settings by container.settings.settings.collectAsStateWithLifecycle(Settings())
    val granted = rewardGranted?.collectAsState()?.value ?: false

    LaunchedEffect(granted) {
        if (granted) {
            vm.onRewardGranted()
            onRewardConsumed()
        }
    }
    LaunchedEffect(Unit) { container.ads.preloadRewarded() }

    val title = when (mode) {
        is GameMode.Campaign -> stringResource(R.string.game_title, mode.levelId, state.puzzle?.let { difficultyLabel(it.difficulty) } ?: "")
        is GameMode.Daily -> stringResource(
            R.string.daily_title,
            LocalDate.ofEpochDay(mode.epochDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
        )
    }
    val total = container.levels.levelCount
    val chrome = GameChrome(
        title = title,
        coins = wallet.coins,
        hints = wallet.hints,
        theme = BoardThemes.byId(settings.selectedTheme),
        soundOn = settings.sfxOn,
        vibrationOn = settings.vibrationOn,
        adsEnabled = container.ads.adsEnabled,
        hasNextLevel = mode is GameMode.Campaign && mode.levelId < total,
        isDaily = mode is GameMode.Daily,
    )

    GameScreen(
        state = state,
        chrome = chrome,
        actions = GameActions(
            onTap = vm::tap,
            onUndo = vm::undo,
            onRestart = vm::restart,
            onPause = vm::pause,
            onResume = vm::resume,
            onHint = vm::openHintDialog,
            onUseHint = vm::useHint,
            onBuyHint = vm::buyAndUseHint,
            onWatchAdForHint = {
                vm.closeHintDialog()
                val act = activity ?: return@GameActions
                container.ads.showRewarded(act) { outcome ->
                    when (outcome) {
                        is RewardOutcome.Earned -> scope.launch {
                            if (container.progress.grantAdReward(outcome.token, RewardKind.HINT)) vm.onRewardGranted()
                        }
                        RewardOutcome.Skipped -> Unit
                        is RewardOutcome.Unavailable -> onAdUnavailable(outcome.reason.name)
                    }
                }
            },
            onCloseHint = vm::closeHintDialog,
            onDismissHint = vm::dismissHint,
            onExitHome = onExitHome,
            onNext = {
                val m = mode as? GameMode.Campaign ?: return@GameActions
                val policy = container.interstitialPolicy
                val act = activity
                if (act != null && container.ads.adsEnabled && policy.shouldShow(m.levelId)) {
                    policy.onShown()
                    container.ads.showInterstitial(act) { onNextLevel(m.levelId + 1) }
                } else {
                    onNextLevel(m.levelId + 1)
                }
            },
            onReplay = vm::restart,
            onLevelMap = onLevelMap,
            onUndoFailure = vm::undoFailure,
            onHintAfterFailure = vm::hintAfterFailure,
            onToggleSound = { on -> scope.launch { container.settings.setSfx(on); container.settings.setMusic(on) } },
            onToggleVibration = { on -> scope.launch { container.settings.setVibration(on) } },
        ),
    )
}
