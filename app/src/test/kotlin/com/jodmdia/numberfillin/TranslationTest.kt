package com.jodmdia.numberfillin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every launch language has every text, and none of them fell back to English. */
class TranslationTest {
    private val languages = listOf("de", "fr", "nl", "es", "it", "pt-rBR", "ja")
    private val modules = listOf("src/main/res", "../core/ads/src/main/res")

    private fun texts(module: String, folder: String): Map<String, String> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(module, "$folder/strings.xml")).documentElement
        val result = LinkedHashMap<String, String>()
        for (i in 0 until root.childNodes.length) {
            val node = root.childNodes.item(i) as? Element ?: continue
            result[node.getAttribute("name")] = node.textContent.trim()
        }
        return result
    }

    private val placeholder = Regex("%\\d\\$[sd]|%%")

    @Test
    fun `all languages are complete`() {
        for (module in modules) {
            val english = texts(module, "values")
            for (language in languages + "en-rGB") {
                val other = texts(module, "values-$language")
                assertEquals("$module $language", english.keys, other.keys)
                for ((name, text) in english) {
                    val value = other.getValue(name)
                    assertTrue("$language $name is empty", value.isNotEmpty())
                    assertEquals(
                        "$language $name placeholders",
                        placeholder.findAll(text).map { it.value }.sorted().toList(),
                        placeholder.findAll(value).map { it.value }.sorted().toList(),
                    )
                }
            }
        }
    }

    @Test
    fun `no English text is left`() {
        for (module in modules) {
            val english = texts(module, "values")
            for (language in languages) {
                val same = texts(module, "values-$language").filter { (name, text) -> text == english[name] && text.any { it.isLetter() && it !in "ds" } }
                assertEquals(language, SAME_WORD[language].orEmpty().intersect(english.keys), same.keys)
            }
        }
    }

    private companion object {
        /** Words that are spelled the same in both languages. */
        val SAME_WORD = mapOf(
            "de" to setOf("zoom", "vibration", "version"),
            "fr" to setOf("level_expert", "print_solution", "print_solutions", "zoom", "stats_hours_minutes", "vibration", "version"),
            "nl" to setOf("level_expert", "hint", "zoom"),
            "es" to setOf("zoom", "stats_hours_minutes"),
            "it" to setOf("zoom", "stats_hours_minutes"),
            "pt-rBR" to setOf("zoom", "stats_hours_minutes"),
        )
    }
}
