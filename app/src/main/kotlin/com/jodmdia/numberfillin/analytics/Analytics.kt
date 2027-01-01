package com.jodmdia.numberfillin.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.jodmdia.numberfillin.ads.AdEvents

/** The complete list of events. None of them holds personal data, free text or a location. */
interface Analytics : AdEvents {
    /** Statistics stay off until consent allows them, and go off again when it is withdrawn. */
    fun setAllowed(allowed: Boolean)

    /** First puzzle ever solved. */
    fun firstCoreAction()

    /** A puzzle was solved. */
    fun coreActionDone(size: Int, level: String, daily: Boolean)

    /** Puzzles solved in the session that just ended. */
    fun sessionCoreCount(count: Int)

    fun reviewPromptShown()
}

object NoOpAnalytics : Analytics {
    override fun setAllowed(allowed: Boolean) = Unit
    override fun firstCoreAction() = Unit
    override fun coreActionDone(size: Int, level: String, daily: Boolean) = Unit
    override fun sessionCoreCount(count: Int) = Unit
    override fun reviewPromptShown() = Unit
    override fun impression(format: String, placement: String) = Unit
    override fun blocked(format: String, placement: String, reason: String) = Unit
}

class FirebaseStatistics(context: Context) : Analytics {
    private val analytics = FirebaseAnalytics.getInstance(context)
    private val crashlytics = FirebaseCrashlytics.getInstance()
    private var allowed = false

    override fun setAllowed(allowed: Boolean) {
        if (this.allowed == allowed) return
        this.allowed = allowed
        analytics.setAnalyticsCollectionEnabled(allowed)
        crashlytics.isCrashlyticsCollectionEnabled = allowed
    }

    override fun firstCoreAction() = log("first_core_action")

    override fun coreActionDone(size: Int, level: String, daily: Boolean) = log("core_action_done") {
        putLong("size", size.toLong())
        putString("level", level)
        putString("source", if (daily) "daily" else "library")
    }

    override fun sessionCoreCount(count: Int) = log("session_core_count") { putLong("count", count.toLong()) }

    override fun reviewPromptShown() = log("review_prompt_shown")

    override fun impression(format: String, placement: String) = log(FirebaseAnalytics.Event.AD_IMPRESSION) {
        putString("format", format)
        putString("placement", placement)
    }

    override fun blocked(format: String, placement: String, reason: String) = log("ad_blocked_by_policy") {
        putString("format", format)
        putString("placement", placement)
        putString("reason", reason)
    }

    private fun log(name: String, fill: Bundle.() -> Unit = {}) {
        if (allowed) analytics.logEvent(name, Bundle().apply(fill))
    }

    companion object {
        /** Real statistics only when the build has a google-services.json, else nothing at all. */
        fun createOrNoOp(context: Context): Analytics =
            if (FirebaseApp.getApps(context).isEmpty()) NoOpAnalytics else FirebaseStatistics(context)
    }
}
