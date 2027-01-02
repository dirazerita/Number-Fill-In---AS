package com.jodmdia.numberfillin.device

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/** Needs a network and a build with Google's sample ads, which say "Test" on them. */
@RunWith(AndroidJUnit4::class)
class AdsTest {
    @Test
    fun sampleBannerShowsBelowTheNumberList() {
        val app = AppRobot()
        app.clear()
        app.launch()
        app.skipTutorial()
        app.openFirstPuzzle()
        val sample = Pattern.compile(".*\\btest (ad|mode).*", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        val ad = app.device.wait(Until.findObject(By.text(sample)), 40_000) ?: app.device.findObject(By.desc(sample))
        // The ad keeps changing its own views, so a view can be gone before its words are read.
        fun words(view: UiObject2?) = runCatching { view?.let { it.text ?: it.contentDescription } }.getOrNull()
        val seen = app.device.findObjects(By.pkg(APP)).mapNotNull(::words).filterNot { it.startsWith("Row ") }.takeLast(25)
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString("seen", "RESULT banner: ${words(ad)}, screen: $seen") })
        assertNotNull("No sample ad. Seen: $seen", ad)
    }
}
