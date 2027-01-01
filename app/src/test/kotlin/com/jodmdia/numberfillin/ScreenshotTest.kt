package com.jodmdia.numberfillin

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.jodmdia.numberfillin.data.Settings
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.play.PlaySamples
import com.jodmdia.numberfillin.ui.FillInTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PHONE = "w360dp-h740dp-port-xhdpi"
private const val PHONE_LANDSCAPE = "w740dp-h360dp-land-xhdpi"
private const val TABLET = "w1280dp-h800dp-land-hdpi"

/** Reference pictures are in src/test/screenshots. See app/build.gradle.kts for recording and comparing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE, application = android.app.Application::class)
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @OptIn(ExperimentalRoborazziApi::class)
    private fun picture(name: String, dark: Boolean = false, highContrast: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { FillInTheme(dark = dark, highContrast = highContrast, content = content) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            "src/test/screenshots/$name.png",
            roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.005f)),
        )
    }

    private fun assertPlayable() {
        compose.onNodeWithTag("grid").assertIsDisplayed()
        compose.onNodeWithTag("tools").assertIsDisplayed()
        compose.onNodeWithTag("number_list").assertIsDisplayed()
        val list = compose.onNodeWithTag("number_list").getBoundsInRoot()
        assertTrue("the number list has room for two rows: ${list.height}", list.height >= 96.dp)
    }

    @Test
    fun playPhone() {
        picture("play_phone") { Screens.Play(PlaySamples.middle()) }
        assertPlayable()
    }

    @Test
    fun playPhoneLargestFont() {
        RuntimeEnvironment.setFontScale(2f)
        picture("play_phone_font200") { Screens.Play(PlaySamples.middle()) }
        assertPlayable()
    }

    @Test
    fun playPhoneLargestFontLargePrint() {
        RuntimeEnvironment.setFontScale(2f)
        picture("play_phone_font200_large_print") { Screens.Play(PlaySamples.middle(17, Level.EASY), Settings(largePrint = true)) }
        assertPlayable()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun playTablet() {
        picture("play_tablet") { Screens.Play(PlaySamples.middle(15, Level.HARD)) }
        assertPlayable()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun playTabletLargestFont() {
        RuntimeEnvironment.setFontScale(2f)
        picture("play_tablet_font200") { Screens.Play(PlaySamples.middle(15, Level.HARD)) }
        assertPlayable()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun playTabletLeftHandedDark() = picture("play_tablet_left_handed_dark", dark = true) {
        Screens.Play(PlaySamples.middle(13, Level.MEDIUM), Settings(leftHanded = true))
    }

    @Test
    @Config(qualifiers = PHONE_LANDSCAPE)
    fun playPhoneLandscape() {
        picture("play_phone_landscape") { Screens.Play(PlaySamples.middle()) }
        assertPlayable()
    }

    @Test
    fun playPhoneDark() = picture("play_phone_dark", dark = true) { Screens.Play(PlaySamples.middle(13, Level.HARD)) }

    @Test
    fun playPhoneHighContrast() = picture("play_phone_high_contrast", highContrast = true) { Screens.Play(PlaySamples.middle()) }

    @Test
    fun playKeypad() = picture("play_keypad") { Screens.Play(PlaySamples.middle().copy(keypad = true)) }

    @Test
    fun playHint() = picture("play_hint", content = Screens.all.getValue("play_hint_digit"))

    @Test
    fun home() = picture("home", content = Screens.all.getValue("home"))

    @Test
    @Config(qualifiers = TABLET)
    fun homeTablet() = picture("home_tablet", content = Screens.all.getValue("home"))

    @Test
    fun library() = picture("library", content = Screens.all.getValue("library"))

    @Test
    fun result() = picture("result", content = Screens.all.getValue("result"))

    @Test
    fun calendar() = picture("calendar", content = Screens.all.getValue("calendar"))

    @Test
    fun statistics() = picture("statistics", content = Screens.all.getValue("statistics"))

    @Test
    fun settings() = picture("settings", content = Screens.all.getValue("settings"))

    @Test
    fun howTo() = picture("how_to", content = Screens.all.getValue("how_to"))

    @Test
    fun howToGerman() {
        RuntimeEnvironment.setQualifiers("+de")
        picture("how_to_de", content = Screens.all.getValue("how_to"))
    }

    @Test
    fun playJapanese() {
        RuntimeEnvironment.setQualifiers("+ja")
        picture("play_hint_ja", content = Screens.all.getValue("play_hint_elimination"))
    }
}
