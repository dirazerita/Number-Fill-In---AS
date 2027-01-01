package com.jodmdia.numberfillin.review

import android.app.Activity
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory
import com.jodmdia.numberfillin.ads.AdsManager
import com.jodmdia.numberfillin.analytics.Analytics
import com.jodmdia.numberfillin.common.RecentErrors
import com.jodmdia.numberfillin.data.GameRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReviewPrompter @Inject constructor(
    private val store: DataStore<Preferences>,
    private val games: GameRepository,
    private val ads: AdsManager,
    private val analytics: Analytics,
    private val errors: RecentErrors,
    private val clock: Clock,
) {
    /** Called on the result screen. Does nothing unless every rule of [ReviewPolicy] is met. */
    suspend fun maybeAsk(activity: Activity) {
        val now = clock.millis()
        val last = store.data.first()[LAST_PROMPT]
        if (!ReviewPolicy.mayAsk(games.solveCount(), last, now, ads.adJustShown(), errors.justShown())) return
        try {
            val manager = ReviewManagerFactory.create(activity)
            val info = manager.requestReview()
            store.edit { it[LAST_PROMPT] = now }
            analytics.reviewPromptShown()
            manager.launchReview(activity, info)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // No Play Store or no connection. The player should not notice.
        }
    }

    private companion object {
        val LAST_PROMPT = longPreferencesKey("last_review_prompt")
    }
}
