package com.jodmdia.numberfillin.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    /** Every pair of text colour and background that the app uses. */
    @Test
    fun `text has a contrast of at least 4,5 to 1 in every theme`() {
        for (dark in listOf(false, true)) for (high in listOf(false, true)) {
            val c = pageColors(dark, high)
            val pairs = mapOf(
                "ink on paper" to (c.ink to c.paper),
                "ink on sheet" to (c.ink to c.sheet),
                "ink on cell" to (c.ink to c.cell),
                "ink on selection" to (c.ink to c.selection),
                "ink on match" to (c.ink to c.match),
                "soft ink on paper" to (c.softInk to c.paper),
                "soft ink on sheet" to (c.softInk to c.sheet),
                "soft ink on cell" to (c.softInk to c.cell),
                "soft ink on selection" to (c.softInk to c.selection),
                "soft ink on match" to (c.softInk to c.match),
                "accent on paper" to (c.accent to c.paper),
                "accent on sheet" to (c.accent to c.sheet),
                "text on accent" to (c.onAccent to c.accent),
                "mistake on cell" to (c.mistake to c.cell),
                "mistake on selection" to (c.mistake to c.selection),
                "mistake on match" to (c.mistake to c.match),
                "paper on ink" to (c.paper to c.ink),
            )
            for ((name, pair) in pairs) {
                val value = contrast(pair.first, pair.second)
                assertTrue("$name is $value (dark=$dark, high contrast=$high)", value >= 4.5f)
            }
        }
    }
}
