package com.jodmdia.numberfillin

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.jodmdia.numberfillin.ads.AdHistory
import com.jodmdia.numberfillin.ads.AdHistoryStore
import com.jodmdia.numberfillin.ads.AdUnitIds
import com.jodmdia.numberfillin.ads.AdsManager
import com.jodmdia.numberfillin.ads.GoogleAdsManager
import com.jodmdia.numberfillin.analytics.Analytics
import com.jodmdia.numberfillin.analytics.FirebaseStatistics
import com.jodmdia.numberfillin.data.AppScope
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun analytics(@ApplicationContext context: Context): Analytics = FirebaseStatistics.createOrNoOp(context)

    @Provides
    @Singleton
    fun ads(
        @ApplicationContext context: Context,
        store: DataStore<Preferences>,
        analytics: Analytics,
        @AppScope scope: CoroutineScope,
    ): AdsManager = GoogleAdsManager(
        context = context,
        ids = AdUnitIds(
            app = BuildConfig.ADMOB_APP_ID,
            banner = BuildConfig.ADMOB_BANNER_ID,
            interstitial = BuildConfig.ADMOB_INTERSTITIAL_ID,
            rewarded = BuildConfig.ADMOB_REWARDED_ID,
            native = BuildConfig.ADMOB_NATIVE_ID,
            appOpen = BuildConfig.ADMOB_APP_OPEN_ID,
        ),
        store = StoredAdHistory(store),
        events = analytics,
        scope = scope,
    )
}

/** Keeps what the ad policy needs to know between launches. */
class StoredAdHistory(private val store: DataStore<Preferences>) : AdHistoryStore {
    override suspend fun load(): AdHistory = store.data.first().let {
        AdHistory(
            launches = it[LAUNCHES] ?: 0,
            coreTaskDone = it[CORE_DONE] ?: false,
            lastInterstitialAt = it[LAST_INTERSTITIAL],
            actionsSinceInterstitial = it[SINCE_INTERSTITIAL] ?: 0,
            actionsSinceFullScreen = it[SINCE_FULL_SCREEN],
        )
    }

    override suspend fun save(history: AdHistory) {
        store.edit {
            it[LAUNCHES] = history.launches
            it[CORE_DONE] = history.coreTaskDone
            history.lastInterstitialAt?.let { time -> it[LAST_INTERSTITIAL] = time }
            it[SINCE_INTERSTITIAL] = history.actionsSinceInterstitial
            history.actionsSinceFullScreen?.let { count -> it[SINCE_FULL_SCREEN] = count }
        }
    }

    private companion object {
        val LAUNCHES = intPreferencesKey("ad_launches")
        val CORE_DONE = booleanPreferencesKey("ad_core_done")
        val LAST_INTERSTITIAL = longPreferencesKey("ad_last_interstitial")
        val SINCE_INTERSTITIAL = intPreferencesKey("ad_since_interstitial")
        val SINCE_FULL_SCREEN = intPreferencesKey("ad_since_full_screen")
    }
}
