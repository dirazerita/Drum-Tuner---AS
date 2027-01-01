package com.jodmdia.drumtuner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every launch language has every text, with the same placeholders and without left-over English. */
class TranslationTest {
    private val resources = File("src/main/res")
    private val languages = listOf("de", "fr", "es", "pt-rBR", "it", "ja")

    /** Words that are the same on purpose: units, symbols, names and loanwords used by players. */
    private val sameOnPurpose = setOf(
        "value_hz", "unit_hz", "inches", "bpm", "notes_letters", "notes_german", "notes_solfege", "a4_value", "tab_kit", "start",
        "tempo", "sensitivity_normal", "pause_mic", "drum_snare", "value_cents", "version", "tolerance_normal", "drum_rack_tom", "saved_pitch",
        // "Note" and "hertz" are the same words in French, "fine" and "privacy" in Italian.
        "tuner_reading_description", "voice_reading", "tolerance_fine", "settings_privacy",
    )

    private fun texts(folder: String): Map<String, String> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(resources, "$folder/strings.xml")).documentElement
        val all = LinkedHashMap<String, String>()
        for (i in 0 until root.childNodes.length) {
            val node = root.childNodes.item(i) as? Element ?: continue
            if (node.getAttribute("translatable") == "false") continue
            val name = node.getAttribute("name")
            if (node.tagName == "string") all[name] = node.textContent
            val items = node.getElementsByTagName("item")
            for (n in 0 until items.length) {
                val item = items.item(n) as Element
                all["$name:${item.getAttribute("quantity").ifEmpty { n.toString() }}"] = item.textContent
            }
        }
        return all
    }

    private fun placeholders(text: String) = Regex("%\\d\\$[sd]").findAll(text).map { it.value }.sorted().toList()

    @Test
    fun `all languages are complete`() {
        val english = texts("values")
        assertTrue(english.size > 230)
        for (language in languages) {
            val other = texts("values-$language")
            val needed = english.keys.filterNot { language == "ja" && it.endsWith(":one") }
            assertEquals(language, emptyList<String>(), needed - other.keys)
            for (key in needed) {
                assertTrue("$language $key", other.getValue(key).isNotBlank())
                assertEquals("$language $key", placeholders(english.getValue(key)), placeholders(other.getValue(key)))
            }
        }
    }

    @Test
    fun `no English is left over`() {
        val english = texts("values")
        for (language in languages) {
            val same = texts("values-$language").filter { (key, text) -> english[key] == text && key !in sameOnPurpose }
            assertEquals(language, emptyMap<String, String>(), same)
        }
    }
}
