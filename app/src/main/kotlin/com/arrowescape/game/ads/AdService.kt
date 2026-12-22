package com.arrowescape.game.ads

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

sealed interface RewardOutcome {
    /** The user watched the ad to the end. [token] is unique per ad view and used for idempotent granting. */
    data class Earned(val token: String) : RewardOutcome
    /** The ad was closed before the reward. No reward is granted. */
    data object Skipped : RewardOutcome
    data class Unavailable(val reason: AdUnavailableReason) : RewardOutcome
}

enum class AdUnavailableReason { OFFLINE, NO_FILL, DISABLED, NO_CONSENT }

/**
 * Abstraction over the ad network so gameplay never depends on it.
 * Production uses [AdMobAdService]; tests use [FakeAdService]; ENABLE_ADS=false uses [NoAdsService].
 */
interface AdService {
    val adsEnabled: Boolean
    val rewardedReady: StateFlow<Boolean>
    val privacyOptionsRequired: StateFlow<Boolean>

    /** Requests consent (UMP) if needed, then initialises the SDK and preloads ads. Never blocks gameplay. */
    fun start(activity: Activity)

    fun preloadRewarded()

    /** Shows a rewarded ad. [onOutcome] is invoked exactly once. */
    fun showRewarded(activity: Activity, onOutcome: (RewardOutcome) -> Unit)

    /** Shows an interstitial if one is ready; [onFinished] is always invoked exactly once, ad or not. */
    fun showInterstitial(activity: Activity, onFinished: () -> Unit)

    fun showPrivacyOptions(activity: Activity, onDone: () -> Unit)

    @Composable
    fun Banner(modifier: Modifier)
}

/** Guarantees a callback runs at most once even if the SDK reports the same event twice. */
class OnceCallback<T>(private val block: (T) -> Unit) {
    private val fired = AtomicBoolean(false)
    operator fun invoke(value: T) {
        if (fired.compareAndSet(false, true)) block(value)
    }
    val hasFired: Boolean get() = fired.get()
}

fun newRewardToken(): String = UUID.randomUUID().toString()

/**
 * Interstitials only between levels, never during play: not before level [firstLevel],
 * at most every [everyNCompletions] completions and at least [minIntervalMs] apart.
 */
class InterstitialPolicy(
    private val firstLevel: Int = 6,
    private val everyNCompletions: Int = 3,
    private val minIntervalMs: Long = 120_000,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var completionsSinceLast = 0
    private var lastShownAt = Long.MIN_VALUE / 2

    fun onLevelCompleted() { completionsSinceLast++ }

    fun shouldShow(levelId: Int): Boolean =
        levelId >= firstLevel && completionsSinceLast >= everyNCompletions && clock() - lastShownAt >= minIntervalMs

    fun onShown() {
        completionsSinceLast = 0
        lastShownAt = clock()
    }
}
