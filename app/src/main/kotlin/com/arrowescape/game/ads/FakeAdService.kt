package com.arrowescape.game.ads

import android.app.Activity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Deterministic ad provider for automated tests (unit, Compose and emulator E2E).
 * Each behaviour from the AdMob test matrix can be scripted: fill/no-fill, offline,
 * skipped reward, duplicate SDK callbacks and interstitial failures.
 */
class FakeAdService : AdService {
    enum class Mode { FILL, NO_FILL, OFFLINE, SKIP, DUPLICATE_CALLBACK }

    var rewardedMode = Mode.FILL
    var bannerFill = true
    var interstitialFails = false
    var rewardedShows = 0
        private set
    var interstitialShows = 0
        private set
    var started = false
        private set

    override val adsEnabled = true
    private val ready = MutableStateFlow(true)
    override val rewardedReady: StateFlow<Boolean> = ready
    override val privacyOptionsRequired: StateFlow<Boolean> = MutableStateFlow(false)

    override fun start(activity: Activity) { started = true }
    override fun preloadRewarded() { ready.value = rewardedMode == Mode.FILL || rewardedMode == Mode.SKIP || rewardedMode == Mode.DUPLICATE_CALLBACK }

    override fun showRewarded(activity: Activity, onOutcome: (RewardOutcome) -> Unit) {
        val once = OnceCallback(onOutcome)
        rewardedShows++
        when (rewardedMode) {
            Mode.FILL -> once(RewardOutcome.Earned(newRewardToken()))
            Mode.NO_FILL -> once(RewardOutcome.Unavailable(AdUnavailableReason.NO_FILL))
            Mode.OFFLINE -> once(RewardOutcome.Unavailable(AdUnavailableReason.OFFLINE))
            Mode.SKIP -> once(RewardOutcome.Skipped)
            Mode.DUPLICATE_CALLBACK -> {
                // Simulates an SDK that reports the same reward twice: the token is identical,
                // and OnceCallback + the Room reward ledger must turn it into a single grant.
                val token = newRewardToken()
                once(RewardOutcome.Earned(token))
                once(RewardOutcome.Earned(token))
                onOutcome(RewardOutcome.Earned(token))
            }
        }
    }

    override fun showInterstitial(activity: Activity, onFinished: () -> Unit) {
        if (!interstitialFails) interstitialShows++
        onFinished()
    }

    override fun showPrivacyOptions(activity: Activity, onDone: () -> Unit) = onDone()

    @Composable
    override fun Banner(modifier: Modifier) {
        if (!bannerFill) return
        Box(modifier.fillMaxWidth().height(50.dp).testTag("banner_ad"), contentAlignment = Alignment.Center) {
            Text("Test banner")
        }
    }
}
