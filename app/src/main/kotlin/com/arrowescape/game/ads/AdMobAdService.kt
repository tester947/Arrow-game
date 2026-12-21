package com.arrowescape.game.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.arrowescape.game.BuildConfig
import com.arrowescape.game.util.ConnectivityMonitor
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Google Mobile Ads implementation.
 *
 * - Collects consent with the User Messaging Platform (GDPR / US state privacy) before any ad request.
 * - Initialises the SDK off the main thread, once.
 * - Ad unit ids come from BuildConfig (GitHub Variables), defaulting to Google's test ids.
 * - Every failure path degrades to "no ad" so gameplay continues.
 */
class AdMobAdService(
    private val appContext: Context,
    private val connectivity: ConnectivityMonitor,
) : AdService {
    override val adsEnabled = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val consent: ConsentInformation = UserMessagingPlatform.getConsentInformation(appContext)
    private val initStarted = AtomicBoolean(false)
    private val sdkReady = MutableStateFlow(false)

    private var rewardedAd: RewardedAd? = null
    private var rewardedLoading = false
    private var interstitialAd: InterstitialAd? = null
    private var interstitialLoading = false

    private val _rewardedReady = MutableStateFlow(false)
    override val rewardedReady: StateFlow<Boolean> = _rewardedReady
    private val _privacyRequired = MutableStateFlow(false)
    override val privacyOptionsRequired: StateFlow<Boolean> = _privacyRequired

    override fun start(activity: Activity) {
        val params = ConsentRequestParameters.Builder().build()
        consent.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) log("Consent form: ${error.message}")
                    updatePrivacyState()
                    if (consent.canRequestAds()) initializeSdk()
                }
            },
            { error ->
                log("Consent update failed: ${error.message}")
                // Offline or blocked: use any consent collected in a previous session.
                if (consent.canRequestAds()) initializeSdk()
            },
        )
        // Consent from a previous session lets us start loading in parallel.
        if (consent.canRequestAds()) initializeSdk()
    }

    private fun updatePrivacyState() {
        _privacyRequired.value =
            consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    private fun initializeSdk() {
        if (!initStarted.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            MobileAds.initialize(appContext) {
                scope.launch {
                    sdkReady.value = true
                    preloadRewarded()
                    preloadInterstitial()
                }
            }
        }
    }

    private fun request(): AdRequest = AdRequest.Builder().build()

    override fun preloadRewarded() {
        if (!sdkReady.value || rewardedAd != null || rewardedLoading || !connectivity.isOnline()) return
        rewardedLoading = true
        RewardedAd.load(appContext, BuildConfig.ADMOB_REWARDED_ID, request(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                rewardedAd = ad
                rewardedLoading = false
                _rewardedReady.value = true
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                log("Rewarded failed to load: ${error.code} ${error.message}")
                rewardedLoading = false
                _rewardedReady.value = false
            }
        })
    }

    private fun preloadInterstitial() {
        if (!sdkReady.value || interstitialAd != null || interstitialLoading || !connectivity.isOnline()) return
        interstitialLoading = true
        InterstitialAd.load(appContext, BuildConfig.ADMOB_INTERSTITIAL_ID, request(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                interstitialAd = ad
                interstitialLoading = false
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                log("Interstitial failed to load: ${error.code} ${error.message}")
                interstitialLoading = false
            }
        })
    }

    override fun showRewarded(activity: Activity, onOutcome: (RewardOutcome) -> Unit) {
        val once = OnceCallback(onOutcome)
        when {
            !consent.canRequestAds() && sdkReady.value.not() && consent.isConsentFormAvailable -> {
                once(RewardOutcome.Unavailable(AdUnavailableReason.NO_CONSENT)); return
            }
            !connectivity.isOnline() -> { once(RewardOutcome.Unavailable(AdUnavailableReason.OFFLINE)); return }
        }
        val ad = rewardedAd
        if (ad == null) {
            preloadRewarded()
            once(RewardOutcome.Unavailable(AdUnavailableReason.NO_FILL))
            return
        }
        rewardedAd = null
        _rewardedReady.value = false
        val token = newRewardToken()
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                once(if (earned) RewardOutcome.Earned(token) else RewardOutcome.Skipped)
                preloadRewarded()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                log("Rewarded failed to show: ${error.message}")
                once(RewardOutcome.Unavailable(AdUnavailableReason.NO_FILL))
                preloadRewarded()
            }
        }
        ad.show(activity) { earned = true }
    }

    override fun showInterstitial(activity: Activity, onFinished: () -> Unit) {
        val once = OnceCallback<Unit> { onFinished() }
        val ad = interstitialAd
        if (ad == null) {
            preloadInterstitial()
            once(Unit)
            return
        }
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                once(Unit)
                preloadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                once(Unit)
                preloadInterstitial()
            }
        }
        ad.show(activity)
    }

    override fun showPrivacyOptions(activity: Activity, onDone: () -> Unit) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            updatePrivacyState()
            onDone()
        }
    }

    @Composable
    override fun Banner(modifier: Modifier) {
        val ready by sdkReady.collectAsState()
        if (!ready) return
        val context = LocalContext.current
        val density = LocalDensity.current
        val widthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp().value.toInt() }
        var visible by remember { mutableStateOf(false) }
        val adView = remember(widthDp) {
            AdView(context).apply {
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
                adUnitId = BuildConfig.ADMOB_BANNER_ID
                adListener = object : AdListener() {
                    override fun onAdLoaded() { visible = true }
                    override fun onAdFailedToLoad(error: LoadAdError) { visible = false } // no-fill: hide
                }
                visibility = View.VISIBLE
                loadAd(request())
            }
        }
        DisposableEffect(adView) { onDispose { adView.destroy() } }
        AndroidView(
            modifier = if (visible) modifier.fillMaxWidth().testTag("banner_ad") else Modifier,
            factory = { FrameLayout(it).apply { addView(adView) } },
        )
    }

    private fun log(msg: String) {
        if (BuildConfig.DEBUG) Log.d("ArrowEscapeAds", msg)
    }
}
