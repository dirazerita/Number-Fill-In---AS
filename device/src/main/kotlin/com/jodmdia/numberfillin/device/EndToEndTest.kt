package com.jodmdia.numberfillin.device

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EndToEndTest {
    private val app = AppRobot()

    @Before
    fun start() {
        app.clear()
        app.launch()
        app.skipTutorial()
    }

    @After
    fun portrait() {
        app.device.setOrientationNatural()
        app.device.unfreezeRotation()
    }

    @Test
    fun killedAppKeepsEveryMove() {
        app.openFirstPuzzle()
        app.placeNumbers(4)
        // No pause: the process dies right after the last tap has reached the app.
        app.kill()
        app.launch()
        app.text("Continue").click()
        app.tag("grid")
        assertEquals(4, app.usedNumbers().size)
    }

    @Test
    fun rotationKeepsTheGrid() {
        app.openFirstPuzzle()
        app.placeNumbers(3)
        val before = app.usedNumbers()
        app.device.setOrientationLandscape()
        app.device.waitForIdle()
        app.tag("grid")
        assertEquals(before, app.usedNumbers())
        app.device.setOrientationNatural()
        app.device.waitForIdle()
        assertEquals(before, app.usedNumbers())
    }

    @Test
    fun undoTakesBackOneNumber() {
        app.openFirstPuzzle()
        app.placeNumbers(2)
        app.tap("Undo")
        app.device.waitForIdle()
        assertEquals(1, app.usedNumbers().size)
        app.tap("Redo")
        app.device.waitForIdle()
        assertEquals(2, app.usedNumbers().size)
    }

    @Test
    fun hintExplainsFirst() {
        app.openFirstPuzzle()
        app.tap("Hint")
        assertTrue(app.sees("Hints left: 2"))
        app.text("Place the number").click()
        app.device.waitForIdle()
        assertEquals(1, app.usedNumbers().size)
    }

    @Test
    fun everyPageOpens() {
        for ((row, proof) in listOf("Calendar" to "Longest streak, in days", "Statistics" to "Best times", "How to play" to "Start playing", "Settings" to "Large print")) {
            app.scrollTo(row).click()
            app.device.waitForIdle()
            app.scrollTo(proof)
            app.tap("Back")
            assertTrue(app.sees("Puzzle library"))
        }
        app.scrollTo("Daily puzzle").click()
        app.tag("grid")
        app.device.pressBack()
        assertTrue(app.sees("Puzzle library"))
    }
}
