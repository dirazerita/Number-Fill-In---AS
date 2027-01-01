package com.jodmdia.numberfillin.ads

import android.app.Activity
import android.content.Context
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/** Talks to Google's consent platform (UMP). */
internal class Consent(private val context: Context, private val onChange: () -> Unit) {
    private val information: ConsentInformation = UserMessagingPlatform.getConsentInformation(context)

    /** Runs on every launch. Shows the form when the platform says it is required. */
    fun request(activity: Activity) {
        information.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { onChange() }
                }
                onChange()
            },
            // Offline or an error: the answer from an earlier launch still counts.
            { onChange() },
        )
        onChange()
    }

    fun showOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { onChange() }
    }

    fun state(): AdsState {
        val canRequest = information.canRequestAds()
        val stored = context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
        return AdsState(
            adsAllowed = canRequest,
            privacyOptionsRequired = information.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED,
            analyticsAllowed = canRequest && TcfConsent.allowsStatistics(
                gdprApplies = stored.getInt("IABTCF_gdprApplies", 0),
                purposes = stored.getString("IABTCF_PurposeConsents", "").orEmpty(),
            ),
        )
    }
}

/** Reads the consent string fields that the IAB framework defines. */
object TcfConsent {
    private const val STORE_ON_DEVICE = 1
    private const val MEASURE_CONTENT = 8

    /** Where the GDPR applies, statistics need consent to storage (purpose 1) and to measurement (purpose 8). */
    fun allowsStatistics(gdprApplies: Int, purposes: String): Boolean =
        gdprApplies != 1 || listOf(STORE_ON_DEVICE, MEASURE_CONTENT).all { purposes.getOrNull(it - 1) == '1' }
}
