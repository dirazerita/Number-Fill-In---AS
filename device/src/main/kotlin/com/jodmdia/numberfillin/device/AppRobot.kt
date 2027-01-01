package com.jodmdia.numberfillin.device

import android.graphics.Point
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

const val APP = "com.jodmdia.numberfillin"

/** Uses the app like a player. Finds things by what is written on the screen, in English. */
class AppRobot {
    val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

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

    fun text(value: String): UiObject2 = checkNotNull(device.wait(Until.findObject(By.text(value)), TIMEOUT)) {
        "\"$value\" is not on the screen. Seen: " + device.findObjects(By.pkg(APP)).mapNotNull { it.text ?: it.contentDescription }.take(40)
    }

    fun sees(value: String): Boolean = device.wait(Until.hasObject(By.text(value)), TIMEOUT)

    fun tap(label: String) = checkNotNull(device.wait(Until.findObject(By.desc(label)), TIMEOUT)) { "No control \"$label\"" }.click()

    fun tag(name: String): UiObject2 = checkNotNull(device.wait(Until.findObject(By.res(name)), TIMEOUT)) { "No \"$name\" on the screen" }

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
            device.findObject(By.text(label))?.let { return it }
            device.findObject(By.scrollable(true))?.scroll(Direction.DOWN, 0.6f)
        }
        return text(label)
    }

    /** Numbers that the list shows as used, read from the words for screen readers. */
    fun usedNumbers(): Set<String> {
        val used = HashSet<String>()
        val list = tag("number_list")
        repeat(4) { list.scroll(Direction.UP, 1f) }
        repeat(6) {
            device.findObjects(By.desc(Pattern.compile("[0-9 ]+, used"))).forEach { used += it.contentDescription }
            if (!tag("number_list").scroll(Direction.DOWN, 0.7f)) {
                device.waitForIdle()
                device.findObjects(By.desc(Pattern.compile("[0-9 ]+, used"))).forEach { used += it.contentDescription }
                return used
            }
            device.waitForIdle()
        }
        return used
    }

    /**
     * Taps cells until [count] numbers were placed. Any number that fits will do: these tests are about
     * storage and handling, the engine tests are about being right.
     */
    fun placeNumbers(count: Int) {
        var placed = 0
        val grid = tag("grid").visibleBounds
        val cell = grid.width() / 9
        for (row in 0 until 9) for (column in 0 until 9) {
            if (placed == count) return
            device.click(grid.left + column * cell + cell / 2, grid.top + row * cell + cell / 2)
            device.waitForIdle()
            val fitting = device.wait(Until.findObject(By.desc(Pattern.compile("[0-9 ]+, fits the marked space"))), 400) ?: continue
            fitting.click()
            device.waitForIdle()
            placed++
        }
        check(placed == count) { "Only $placed of $count numbers could be placed" }
    }

    fun center(): Point = Point(device.displayWidth / 2, device.displayHeight / 2)

    companion object {
        const val TIMEOUT = 15_000L
    }
}
