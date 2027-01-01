package com.jodmdia.numberfillin.ads

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Real ads with the GMA Next-Gen SDK. Nothing is requested before consent allows it.
 * All state lives on the main thread; SDK callbacks arrive on other threads and are moved over.
 */
class GoogleAdsManager(
    private val context: Context,
    private val ids: AdUnitIds,
    private val store: AdHistoryStore,
    private val events: AdEvents,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) : AdsManager {

    private class Ready<T>(val ad: T, val loadedAt: Long)

    /** One preloaded ad of a format. */
    private inner class Shelf<T : Any>(private val load: (AdLoadCallback<T>) -> Unit) {
        private var ready: Ready<T>? = null
        private var loading = false
        private var lastFailure: Long? = null

        val current: Ready<T>? get() = ready

        fun take(): T? = ready?.ad.also { ready = null }

        fun fill(maxAge: Long) {
            val now = clock()
            if (!initialized || loading) return
            if (ready?.let { now - it.loadedAt in 0..maxAge } == true) return
            if (lastFailure?.let { now - it in 0..RETRY_AFTER } == true) return
            loading = true
            load(
                object : AdLoadCallback<T> {
                    override fun onAdLoaded(ad: T) {
                        onMain {
                            loading = false
                            lastFailure = null
                            ready = Ready(ad, clock())
                        }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        onMain {
                            loading = false
                            lastFailure = clock()
                        }
                    }
                },
            )
        }
    }

    private val mutableState = MutableStateFlow(AdsState())
    override val state: StateFlow<AdsState> = mutableState.asStateFlow()

    private val consent by lazy { Consent(context) { onMain { consentChanged() } } }
    private val historyLock = Mutex()
    private var history: AdHistory? = null
    private var launched = false
    private var initializing = false
    private var initialized = false
    private val initializedState = MutableStateFlow(false)
    private var taskRunning = false
    private var showing = false
    private var lastClosedAt: Long? = null

    private val interstitial = Shelf<InterstitialAd> { InterstitialAd.load(AdRequest.Builder(ids.interstitial).build(), it) }
    private val rewarded = Shelf<RewardedAd> { RewardedAd.load(AdRequest.Builder(ids.rewarded).build(), it) }
    private val appOpen = Shelf<AppOpenAd> { AppOpenAd.load(AdRequest.Builder(ids.appOpen).build(), it) }

    private fun onMain(action: () -> Unit) {
        scope.launch(Dispatchers.Main) { action() }
    }

    override fun start(activity: Activity) {
        if (!launched) {
            launched = true
            update { it.launched() }
        }
        consent.request(activity)
    }

    override fun showPrivacyOptions(activity: Activity) = consent.showOptions(activity)

    private fun consentChanged() {
        mutableState.value = consent.state()
        if (!mutableState.value.adsAllowed || initialized || initializing) return
        initializing = true
        scope.launch {
            withContext(Dispatchers.IO) {
                MobileAds.initialize(context, InitializationConfig.Builder(ids.app).build())
                // The app is rated for everyone, so its ads have to be as well.
                MobileAds.setRequestConfiguration(
                    RequestConfiguration.Builder()
                        .setMaxAdContentRating(RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_G)
                        .build(),
                )
            }
            withContext(Dispatchers.Main) {
                initialized = true
                initializedState.value = true
                preload()
            }
        }
    }

    private fun preload() {
        if (!mutableState.value.adsAllowed) return
        interstitial.fill(AdPolicy.MAX_AD_AGE)
        rewarded.fill(AdPolicy.MAX_AD_AGE)
        appOpen.fill(AdPolicy.MAX_APP_OPEN_AGE)
    }

    private suspend fun history(): AdHistory = historyLock.withLock { history ?: store.load().also { history = it } }

    private fun update(change: (AdHistory) -> AdHistory) {
        scope.launch {
            historyLock.withLock {
                val next = change(history ?: store.load())
                history = next
                store.save(next)
            }
        }
    }

    override fun userActed() {
        update { it.acted() }
        onMain { preload() }
    }

    override fun puzzleSolved() = update { it.solved() }

    override fun setTaskRunning(running: Boolean) {
        taskRunning = running
    }

    override fun adJustShown(): Boolean = lastClosedAt?.let { clock() - it in 0..JUST_SHOWN } == true

    override suspend fun showAfterResult(activity: Activity, puzzleMillis: Long) = withContext(Dispatchers.Main) {
        val loadedAt = interstitial.current?.loadedAt ?: clock()
        val request = AdRequestContext(AdMoment.AFTER_RESULT, clock(), loadedAt, puzzleMillis = puzzleMillis, taskRunning = taskRunning)
        if (!allowed(FullScreenFormat.INTERSTITIAL, PLACEMENT_RESULT, request)) return@withContext
        val ad = interstitial.take() ?: return@withContext
        show(FullScreenFormat.INTERSTITIAL) { closed ->
            ad.adEventCallback = object : InterstitialAdEventCallback {
                override fun onAdDismissedFullScreenContent() = closed()
                override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = closed()
                override fun onAdImpression() = events.impression("interstitial", PLACEMENT_RESULT)
            }
            ad.show(activity)
        }
    }

    override suspend fun showForHints(activity: Activity): RewardOutcome = withContext(Dispatchers.Main) {
        val loadedAt = rewarded.current?.loadedAt ?: clock()
        val request = AdRequestContext(AdMoment.HINT_REQUEST, clock(), loadedAt, taskRunning = true)
        val decision = AdPolicy.decide(FullScreenFormat.REWARDED, history(), request)
        if (decision is AdDecision.Block) {
            events.blocked("rewarded", PLACEMENT_HINT, decision.reason.name.lowercase())
            return@withContext if (decision.reason == BlockReason.FIRST_SESSION) RewardOutcome.GIFT else RewardOutcome.UNAVAILABLE
        }
        val ad = rewarded.take() ?: return@withContext RewardOutcome.UNAVAILABLE
        var earned = false
        show(FullScreenFormat.REWARDED) { closed ->
            ad.adEventCallback = object : RewardedAdEventCallback {
                override fun onAdDismissedFullScreenContent() = closed()
                override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = closed()
                override fun onAdImpression() = events.impression("rewarded", PLACEMENT_HINT)
            }
            ad.show(activity) { onMain { earned = true } }
        }
        if (earned) RewardOutcome.EARNED else RewardOutcome.NOT_EARNED
    }

    override suspend fun showOnReturn(activity: Activity, awayMillis: Long) = withContext(Dispatchers.Main) {
        if (showing) return@withContext
        val loadedAt = appOpen.current?.loadedAt ?: clock()
        val request = AdRequestContext(AdMoment.RETURN_TO_APP, clock(), loadedAt, awayMillis = awayMillis, taskRunning = taskRunning)
        if (!allowed(FullScreenFormat.APP_OPEN, PLACEMENT_RETURN, request)) {
            preload()
            return@withContext
        }
        val ad = appOpen.take() ?: return@withContext preload()
        show(FullScreenFormat.APP_OPEN) { closed ->
            ad.adEventCallback = object : AppOpenAdEventCallback {
                override fun onAdDismissedFullScreenContent() = closed()
                override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = closed()
                override fun onAdImpression() = events.impression("app_open", PLACEMENT_RETURN)
            }
            ad.show(activity)
        }
    }

    private suspend fun allowed(format: FullScreenFormat, placement: String, request: AdRequestContext): Boolean {
        if (!mutableState.value.adsAllowed) return false
        val decision = AdPolicy.decide(format, history(), request)
        if (decision is AdDecision.Block) events.blocked(format.name.lowercase(), placement, decision.reason.name.lowercase())
        return decision == AdDecision.Allow
    }

    private suspend fun show(format: FullScreenFormat, start: (closed: () -> Unit) -> Unit) {
        val done = CompletableDeferred<Unit>()
        showing = true
        update { it.shown(format, clock()) }
        try {
            start { done.complete(Unit) }
            done.await()
            // Callbacks of the same ad that were posted before "closed" run first.
            withContext(Dispatchers.Main) { }
        } finally {
            showing = false
            lastClosedAt = clock()
            preload()
        }
    }

    @Composable
    override fun Banner(modifier: Modifier) {
        val current by state.collectAsStateWithLifecycle()
        val ready by initializedState.collectAsStateWithLifecycle()
        if (current.adsAllowed) {
            BannerArea(ids.banner, ready, modifier) { events.impression("banner", PLACEMENT_PLAY) }
        }
    }

    @Composable
    override fun NativeRow(modifier: Modifier) {
        val current by state.collectAsStateWithLifecycle()
        val ready by initializedState.collectAsStateWithLifecycle()
        if (current.adsAllowed && ready) {
            NativeAdRow(ids.native, modifier) { events.impression("native", PLACEMENT_LIBRARY) }
        }
    }

    private companion object {
        const val RETRY_AFTER = 60_000L
        const val JUST_SHOWN = 15_000L
        const val PLACEMENT_RESULT = "result_next"
        const val PLACEMENT_HINT = "hint_dialog"
        const val PLACEMENT_RETURN = "return_to_app"
        const val PLACEMENT_PLAY = "play_banner"
        const val PLACEMENT_LIBRARY = "library_list"
    }
}
