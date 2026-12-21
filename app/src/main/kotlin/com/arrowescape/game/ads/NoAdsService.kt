package com.arrowescape.game.ads

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Used when ENABLE_ADS=false: no SDK calls, rewarded options are hidden, interstitials are skipped. */
object NoAdsService : AdService {
    override val adsEnabled = false
    override val rewardedReady: StateFlow<Boolean> = MutableStateFlow(false)
    override val privacyOptionsRequired: StateFlow<Boolean> = MutableStateFlow(false)
    override fun start(activity: Activity) = Unit
    override fun preloadRewarded() = Unit
    override fun showRewarded(activity: Activity, onOutcome: (RewardOutcome) -> Unit) =
        onOutcome(RewardOutcome.Unavailable(AdUnavailableReason.DISABLED))
    override fun showInterstitial(activity: Activity, onFinished: () -> Unit) = onFinished()
    override fun showPrivacyOptions(activity: Activity, onDone: () -> Unit) = onDone()

    @Composable
    override fun Banner(modifier: Modifier) = Unit
}
