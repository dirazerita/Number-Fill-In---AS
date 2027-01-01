package com.jodmdia.numberfillin.device

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Writes the list of code that the app needs for its start and the first puzzle. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = APP, includeInStartupProfile = true) {
        val app = AppRobot()
        app.launch()
        app.skipTutorial()
        app.openFirstPuzzle()
        if (app.usedNumbers().isEmpty()) app.placeNumbers(3)
        app.device.pressBack()
        app.device.pressBack()
    }
}

/** Measures a cold start with the baseline profile. Numbers from an emulator are only a rough guide. */
@RunWith(AndroidJUnit4::class)
class StartupTest {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun coldStart() = rule.measureRepeated(
        packageName = APP,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        startupMode = StartupMode.COLD,
        iterations = 8,
        setupBlock = { pressHome() },
    ) { startActivityAndWait() }
}
