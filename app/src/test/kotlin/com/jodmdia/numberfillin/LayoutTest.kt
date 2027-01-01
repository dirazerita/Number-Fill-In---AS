package com.jodmdia.numberfillin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import com.jodmdia.numberfillin.ui.FillInTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Opens every screen in every language on a small phone, at the normal and at the largest font size. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-port-xhdpi", application = android.app.Application::class)
class LayoutTest(private val language: String, private val scale: Float) {
    @get:Rule
    val compose = createComposeRule()

    private fun nodes(matcher: SemanticsMatcher): List<SemanticsNode> =
        compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false)

    @Test
    fun `no text is cut off and every control is big enough`() {
        RuntimeEnvironment.setQualifiers("+$language")
        val names = Screens.all.keys.toList()
        var index by mutableIntStateOf(0)
        RuntimeEnvironment.setFontScale(scale)
        compose.setContent { key(index) { FillInTheme(dark = false) { Screens.all.getValue(names[index])() } } }
        val problems = ArrayList<String>()
        for (i in names.indices) {
            index = i
            compose.waitForIdle()
            for (node in nodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult))) {
                val results = ArrayList<TextLayoutResult>()
                node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
                val layout = results.firstOrNull() ?: continue
                // Black is what text gets when a screen forgets the page's ink. It cannot be read on the dark page.
                val color = layout.layoutInput.style.color
                if (color == Color.Unspecified || color == Color.Black) problems += "${names[i]}: no ink colour: ${layout.layoutInput.text}"
                cutOff(node, layout)?.let { problems += "${names[i]}: $it: ${layout.layoutInput.text}" }
            }
            val minimum = with(compose.density) { 48 * density } - 1f
            for (node in nodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))) {
                val touch = node.touchBoundsInRoot
                val visible = node.boundsInRoot
                // Rows that are half scrolled out of view report only their visible part.
                if (visible.width < node.size.width - 1 || visible.height < node.size.height - 1) continue
                if (touch.width < minimum || touch.height < minimum) {
                    val label = node.config.getOrNull(SemanticsProperties.ContentDescription) ?: node.config.getOrNull(SemanticsProperties.Text)
                    problems += "${names[i]}: small target ${touch.width / compose.density.density} x ${touch.height / compose.density.density} dp: $label"
                }
            }
            for (node in nodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))) {
                val spoken = spokenText(node)
                if (spoken.isBlank()) problems += "${names[i]}: a control has no label"
            }
        }
        assertEquals("$language at $scale:\n" + problems.joinToString("\n"), 0, problems.size)
    }

    /**
     * What is wrong with a piece of text, or null. Not the same as hasVisualOverflow: for short text that
     * is also true when the space offered was wider than the text.
     */
    private fun cutOff(node: SemanticsNode, layout: TextLayoutResult): String? {
        val text = layout.layoutInput.text.text
        val lines = 0 until layout.lineCount
        if (lines.any { layout.isLineEllipsized(it) } || layout.multiParagraph.didExceedMaxLines) return "cut off"
        if (layout.multiParagraph.height > node.size.height + 1) return "cut off at the bottom"
        if (lines.any { layout.getLineRight(it) - layout.getLineLeft(it) > node.size.width + 1 }) return "cut off at the side"
        // Japanese may break anywhere. Elsewhere a break between two letters or digits splits a word.
        val splitWord = language != "ja" && lines.drop(1).any {
            val start = layout.getLineStart(it)
            text[start].isLetterOrDigit() && text[start - 1].isLetterOrDigit()
        }
        return if (splitWord) "a word is split" else null
    }

    private fun spokenText(node: SemanticsNode): String {
        val own = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString() +
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }
        return own + node.children.joinToString("") { spokenText(it) }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}, font scale {1}")
        fun languages(): List<Array<Any>> = listOf("en-rUS", "en-rGB", "de", "fr", "nl", "es", "it", "pt-rBR", "ja")
            .flatMap { listOf(arrayOf<Any>(it, 1f), arrayOf<Any>(it, 2f)) }
    }
}
