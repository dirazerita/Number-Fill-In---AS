package com.jodmdia.numberfillin.ads

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Ad unit ids of this build. Debug builds get Google's sample ids, release builds the owner's. */
data class AdUnitIds(
    val app: String,
    val banner: String,
    val interstitial: String,
    val rewarded: String,
    val native: String,
    val appOpen: String,
)

data class AdsState(
    /** Consent is settled and ads may be requested. */
    val adsAllowed: Boolean = false,
    /** The consent platform asks for a "Privacy options" entry in the settings. */
    val privacyOptionsRequired: Boolean = false,
    /** Consent also covers usage statistics. */
    val analyticsAllowed: Boolean = false,
)

enum class RewardOutcome {
    /** The reward callback of the ad ran. */
    EARNED,

    /** No ad may be shown in the first session, so the hints are a gift. */
    GIFT,

    /** The player closed the ad early. */
    NOT_EARNED,
    UNAVAILABLE,
}

/** Receives ad events for statistics. */
interface AdEvents {
    fun impression(format: String, placement: String)
    fun blocked(format: String, placement: String, reason: String)
}

/** Keeps [AdHistory] across launches. */
interface AdHistoryStore {
    suspend fun load(): AdHistory
    suspend fun save(history: AdHistory)
}

/** Everything the app knows about ads. Screens never touch the ads SDK. */
interface AdsManager {
    val state: StateFlow<AdsState>

    /** Asks for consent and then prepares ads. Call on every launch. */
    fun start(activity: Activity)

    fun showPrivacyOptions(activity: Activity)

    /** A meaningful action: opened a puzzle, placed a number, used a hint. */
    fun userActed()

    fun puzzleSolved()

    /** True while an unsolved puzzle is on the screen. */
    fun setTaskRunning(running: Boolean)

    /** Shows an interstitial if the policy allows it and one is ready. Returns when the app may go on. */
    suspend fun showAfterResult(activity: Activity, puzzleMillis: Long)

    suspend fun showForHints(activity: Activity): RewardOutcome

    suspend fun showOnReturn(activity: Activity, awayMillis: Long)

    /** True when a full-screen ad was on the screen a moment ago. */
    fun adJustShown(): Boolean

    /** Banner in an area of fixed height, 16 dp away from the content above it. Empty without consent. */
    @Composable
    fun Banner(modifier: Modifier)

    /** One labelled native ad as a list row. Empty until an ad has loaded. */
    @Composable
    fun NativeRow(modifier: Modifier)
}

/** For tests and previews. */
class NoOpAdsManager(state: AdsState = AdsState()) : AdsManager {
    override val state: StateFlow<AdsState> = MutableStateFlow(state)
    override fun start(activity: Activity) = Unit
    override fun showPrivacyOptions(activity: Activity) = Unit
    override fun userActed() = Unit
    override fun puzzleSolved() = Unit
    override fun setTaskRunning(running: Boolean) = Unit
    override suspend fun showAfterResult(activity: Activity, puzzleMillis: Long) = Unit
    override suspend fun showForHints(activity: Activity): RewardOutcome = RewardOutcome.UNAVAILABLE
    override suspend fun showOnReturn(activity: Activity, awayMillis: Long) = Unit
    override fun adJustShown(): Boolean = false

    @Composable
    override fun Banner(modifier: Modifier) = Unit

    @Composable
    override fun NativeRow(modifier: Modifier) = Unit
}
