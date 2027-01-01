package com.jodmdia.numberfillin

import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.jodmdia.numberfillin.ads.AdsManager
import com.jodmdia.numberfillin.analytics.Analytics
import com.jodmdia.numberfillin.common.RecentErrors
import com.jodmdia.numberfillin.common.SessionStats
import com.jodmdia.numberfillin.data.SettingsRepository
import com.jodmdia.numberfillin.data.Switch
import com.jodmdia.numberfillin.data.ThemeChoice
import com.jodmdia.numberfillin.print.PuzzlePrinter
import com.jodmdia.numberfillin.ui.FillInTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(private val repository: SettingsRepository) : ViewModel() {
    /** Null until the stored settings are read. */
    val settings = repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun tutorialSeen() {
        viewModelScope.launch { repository.set(Switch.TUTORIAL_SEEN, true) }
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var ads: AdsManager
    @Inject lateinit var analytics: Analytics
    @Inject lateinit var printer: PuzzlePrinter
    @Inject lateinit var errors: RecentErrors
    @Inject lateinit var sessionStats: SessionStats

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { viewModel.settings.value == null }
        enableEdgeToEdge()
        ads.start(this)
        lifecycleScope.launch { ads.state.collect { analytics.setAllowed(it.analyticsAllowed) } }

        setContent {
            val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return@setContent
            val dark = when (settings.theme) {
                ThemeChoice.SYSTEM -> isSystemInDarkTheme()
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
            }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }
            FillInTheme(dark = dark, highContrast = settings.highContrast) {
                AppNavigation(ads, printer, errors, showTutorial = !settings.tutorialSeen, onTutorialSeen = viewModel::tutorialSeen)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // A rotation also stops and starts the activity, but it was never away.
        val away = leftAt?.let { SystemClock.elapsedRealtime() - it }
        leftAt = null
        if (away != null) lifecycleScope.launch { ads.showOnReturn(this@MainActivity, away) }
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations || isFinishing) return
        leftAt = SystemClock.elapsedRealtime()
        sessionStats.takeCount().takeIf { it > 0 }?.let(analytics::sessionCoreCount)
    }

    private companion object {
        /** When the app went to the background. Lives with the process, so a fresh start is never a "return". */
        var leftAt: Long? = null
    }
}
