package com.jodmdia.numberfillin.device

import android.graphics.Point
import android.graphics.Rect
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

const val APP = "com.jodmdia.numberfillin"

/** Uses the app like a player. Finds things by what is written on the screen, in English. */
class AppRobot {
    val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    init {
        // An animated ad never lets the screen come to rest, so do not wait long for that.
        Configurator.getInstance().waitForIdleTimeout = 500
    }

    fun shell(command: String): String = device.executeShellCommand(command)

    fun clear() {
        shell("pm clear $APP")
    }

    fun launch() {
        shell("am start -W -n $APP/.MainActivity")
        check(device.wait(Until.hasObject(By.pkg(APP).depth(0)), TIMEOUT)) { "The app did not come up" }
        closeConsentForm()
    }

    /** Google's form can show where the network is up. It is not part of this app. */
    fun closeConsentForm() {
        val consent = device.wait(Until.findObject(By.text(Pattern.compile("Consent|Do not consent|Manage options"))), 1_500) ?: return
        consent.click()
    }

    fun kill() {
        shell("am force-stop $APP")
    }

    /** The object, once it has stopped moving. Null when it is not there in time. */
    private fun steady(selector: BySelector, timeout: Long = TIMEOUT): UiObject2? {
        val end = SystemClock.uptimeMillis() + timeout
        var last: Rect? = null
        do {
            val now = device.findObject(selector)
            val bounds = now?.let { runCatching { it.visibleBounds }.getOrNull() }
            if (bounds != null && bounds == last) return now
            last = bounds
            Thread.sleep(300)
        } while (SystemClock.uptimeMillis() < end || last != null && SystemClock.uptimeMillis() < end + TIMEOUT)
        return null
    }

    /** Where to tap, or null when the object is gone by now. */
    private fun place(found: UiObject2?): Point? = found?.let { runCatching { it.visibleCenter }.getOrNull() }

    fun text(value: String): UiObject2 = checkNotNull(steady(By.text(value))) {
        "\"$value\" is not on the screen. Seen: " + device.findObjects(By.pkg(APP)).mapNotNull { it.text ?: it.contentDescription }.take(40)
    }

    fun sees(value: String): Boolean = device.wait(Until.hasObject(By.text(value)), TIMEOUT)

    fun tap(label: String) = checkNotNull(steady(By.desc(label))) { "No control \"$label\"" }.click()

    fun tag(name: String): UiObject2 = checkNotNull(steady(By.res(name))) { "No \"$name\" on the screen" }

    /** Leaves the practice puzzle that a new player sees first. */
    fun skipTutorial() {
        if (device.wait(Until.hasObject(By.text("How to play")), 3_000) && device.hasObject(By.res("instruction"))) {
            tap("Back")
        }
        check(sees("Puzzle library"))
    }

    fun openFirstPuzzle() {
        scrollTo("9 × 9").click()
        text("Puzzle 1").click()
        tag("grid")
    }

    fun scrollTo(label: String): UiObject2 {
        repeat(6) {
            steady(By.text(label), 1_500)?.let { return it }
            device.findObject(By.scrollable(true))?.scroll(Direction.DOWN, 0.6f)
        }
        return text(label)
    }

    /** The digits in the grid by place, read from the words for screen readers. Printed digits do not count. */
    fun digits(): Map<String, Char> {
        tag("grid")
        device.waitForIdle()
        // A digit can also be "in conflict": the tests place any number that fits, not the right one.
        return device.findObjects(By.desc(Pattern.compile("Row \\d+, column \\d+, digit \\d(?!, printed).*")))
            .mapNotNull { runCatching { it.contentDescription }.getOrNull() }
            .associate { it.substringBefore(", digit") to it.substringAfter("digit ").first() }
    }

    /** The digits, once they are no longer [before]. */
    fun digitsAfter(before: Map<String, Char>): Map<String, Char> {
        repeat(20) {
            val now = digits()
            if (now != before) return now
            Thread.sleep(250)
        }
        return before
    }

    /**
     * Places [count] numbers and waits for each one to stand in the grid. Any number that fits will do:
     * these tests are about storage and handling, the engine tests are about being right.
     */
    fun placeNumbers(count: Int) = repeat(count) {
        val before = digits()
        tapFittingNumber()
        check(digitsAfter(before).size > before.size) { "The number did not arrive. Grid: $before" }
    }

    /** Selects an open space, taps a number that fits it and returns at once. */
    fun tapFittingNumber() {
        for (cell in device.findObjects(By.desc(Pattern.compile("Row \\d+, column \\d+, empty"))).mapNotNull(::place)) {
            device.click(cell.x, cell.y)
            // The words for screen readers follow the picture with a short delay.
            Thread.sleep(600)
            val at = place(steady(By.desc(Pattern.compile("[0-9 ]+, fits the marked space")), 600)) ?: continue
            device.click(at.x, at.y)
            return
        }
        error("No number fits anywhere")
    }

    companion object {
        const val TIMEOUT = 15_000L
    }
}
