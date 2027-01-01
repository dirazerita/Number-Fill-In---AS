package com.jodmdia.numberfillin

import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.jodmdia.numberfillin.ads.AdsManager
import com.jodmdia.numberfillin.calendar.CalendarRouteScreen
import com.jodmdia.numberfillin.common.RecentErrors
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.home.HomeActions
import com.jodmdia.numberfillin.home.HomeRouteScreen
import com.jodmdia.numberfillin.howto.HowToScreen
import com.jodmdia.numberfillin.library.LibraryRouteScreen
import com.jodmdia.numberfillin.play.PlayRouteScreen
import com.jodmdia.numberfillin.print.PuzzlePrinter
import com.jodmdia.numberfillin.result.ResultRouteScreen
import com.jodmdia.numberfillin.settings.LicencesScreen
import com.jodmdia.numberfillin.settings.SettingsRouteScreen
import com.jodmdia.numberfillin.stats.StatisticsRouteScreen
import com.jodmdia.numberfillin.ui.Page
import kotlinx.coroutines.launch

@Composable
fun AppNavigation(
    ads: AdsManager,
    printer: PuzzlePrinter,
    errors: RecentErrors,
    /** True for a new player, who gets the practice puzzle first. */
    showTutorial: Boolean,
    onTutorialSeen: () -> Unit,
    navigation: NavHostController = rememberNavController(),
) {
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()

    fun print(ids: List<PuzzleId>) {
        val context = activity ?: return
        scope.launch {
            if (!printer.print(context, ids)) {
                errors.note()
                Toast.makeText(context, R.string.print_unavailable, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun openPuzzle(id: PuzzleId) = navigation.navigate(PlayRoute(id.key)) { launchSingleTop = true }

    fun home() {
        navigation.popBackStack<HomeRoute>(inclusive = false)
    }

    NavHost(
        navController = navigation,
        startDestination = HomeRoute,
        modifier = Modifier.background(Page.colors.paper).semantics { testTagsAsResourceId = true },
        enterTransition = { fadeIn(tween(FADE)) },
        exitTransition = { fadeOut(tween(FADE)) },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { fadeOut(tween(FADE)) },
    ) {
        composable<HomeRoute> {
            if (showTutorial) {
                // First start: the practice puzzle stands in for the home page until it is left.
                HowToScreen(onBack = onTutorialSeen, onStart = {
                    onTutorialSeen()
                    openPuzzle(PuzzleId.Pack(9, com.jodmdia.numberfillin.engine.Level.EASY, 1))
                })
            } else {
                HomeRouteScreen(
                    object : HomeActions {
                        override fun play(id: PuzzleId) = openPuzzle(id)
                        override fun library(size: Int) = navigation.navigate(LibraryRoute(size))
                        override fun calendar() = navigation.navigate(CalendarRoute)
                        override fun statistics() = navigation.navigate(StatisticsRoute)
                        override fun settings() = navigation.navigate(SettingsRoute)
                        override fun howTo() = navigation.navigate(HowToRoute)
                    },
                )
            }
        }
        composable<LibraryRoute> {
            LibraryRouteScreen(
                onBack = navigation::navigateUp,
                onPlay = ::openPuzzle,
                onPrint = ::print,
                nativeAd = { ads.NativeRow(it) },
            )
        }
        composable<PlayRoute> {
            PlayRouteScreen(
                ads = ads,
                onBack = navigation::navigateUp,
                onSolved = { result -> navigation.navigate(result) { popUpTo<PlayRoute> { inclusive = true } } },
                onPrint = { print(listOf(it)) },
                onHowTo = { navigation.navigate(HowToRoute) },
            )
        }
        composable<ResultRoute> { entry ->
            ResultRouteScreen(
                result = entry.toRoute(),
                onNext = { id -> navigation.navigate(PlayRoute(id.key)) { popUpTo<ResultRoute> { inclusive = true } } },
                onPrint = { print(listOf(it)) },
                onHome = ::home,
            )
        }
        composable<CalendarRoute> { CalendarRouteScreen(navigation::navigateUp, ::openPuzzle) }
        composable<StatisticsRoute> { StatisticsRouteScreen(navigation::navigateUp) }
        composable<SettingsRoute> { SettingsRouteScreen(navigation::navigateUp, { navigation.navigate(LicencesRoute) }) }
        composable<LicencesRoute> { LicencesScreen(navigation::navigateUp) }
        composable<HowToRoute> {
            HowToScreen(onBack = { navigation.navigateUp() }, onStart = {
                home()
                navigation.navigate(LibraryRoute(9))
            })
        }
    }
}

private const val FADE = 160
