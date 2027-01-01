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
        app.placeNumbers(3)
        val three = app.digits()
        assertTrue(three.isNotEmpty())
        app.tapFittingNumber()
        // No pause: the process dies right after the last tap has reached the app.
        app.kill()
        app.launch()
        app.text("Continue").click()
        val after = app.digitsWhen { it.size > three.size }
        assertEquals("earlier moves", three, after.filterKeys { it in three })
        assertTrue("the last move, $three, $after", after.size > three.size)
    }

    @Test
    fun rotationKeepsTheGrid() {
        app.openFirstPuzzle()
        app.placeNumbers(3)
        val before = app.digits()
        assertTrue(before.isNotEmpty())
        app.device.setOrientationLandscape()
        assertEquals(before, app.digitsWhen { it == before })
        app.device.setOrientationNatural()
        assertEquals(before, app.digitsWhen { it == before })
    }

    @Test
    fun undoTakesBackOneNumber() {
        app.openFirstPuzzle()
        app.placeNumbers(1)
        val one = app.digits()
        app.placeNumbers(1)
        val two = app.digits()
        assertTrue(two.size > one.size)
        app.tap("Undo")
        assertEquals(one, app.digitsWhen { it == one })
        app.tap("Redo")
        assertEquals(two, app.digitsWhen { it == two })
    }

    @Test
    fun hintExplainsFirst() {
        app.openFirstPuzzle()
        app.tap("Hint")
        assertTrue(app.sees("Hints left: 2"))
        assertTrue(app.digits().isEmpty())
        app.text("Place the number").click()
        assertTrue(app.digitsWhen { it.isNotEmpty() }.isNotEmpty())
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
