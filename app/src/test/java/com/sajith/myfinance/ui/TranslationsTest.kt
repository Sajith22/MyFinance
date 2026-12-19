package com.sajith.myfinance.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** Catches a missing translation, or one that would crash the app when its values are filled in. */
class TranslationsTest {

    private val placeholder = Regex("""%(?:(\d+)\$)?([sd])""")

    /** Every text by name, with each form of a plural on its own. */
    private fun texts(folder: String): Map<String, Element> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/$folder/strings.xml")).documentElement
        fun elements(tag: String) = root.getElementsByTagName(tag).let { list ->
            List(list.length) { list.item(it) as Element }
        }
        return (elements("string").associateBy { it.getAttribute("name") } +
            elements("item").associateBy {
                (it.parentNode as Element).getAttribute("name") + "/" + it.getAttribute("quantity")
            }).filterValues { it.getAttribute("translatable") != "false" }
    }

    private fun placeholders(text: String) = placeholder.findAll(text).map { it.value }.toSet()

    @Test
    fun everyTranslation_hasTheSameTextsWithTheSameValues() {
        val english = texts("values")
        assertTrue(english.size > 200)

        listOf("values-si", "values-ta").forEach { folder ->
            val translated = texts(folder)
            assertEquals(folder, english.keys, translated.keys)
            english.forEach { (name, text) ->
                assertEquals(
                    "$folder $name", placeholders(text.textContent), placeholders(translated.getValue(name).textContent)
                )
            }
        }
    }

    @Test
    fun everyTextWithValues_canBeFilledIn() {
        listOf("values", "values-si", "values-ta").forEach { folder ->
            texts(folder).filterValues { it.getAttribute("formatted") != "false" }.forEach { (name, element) ->
                val found = placeholder.findAll(element.textContent).toList()
                val values = found.sortedBy { it.groupValues[1] }.distinctBy { it.groupValues[1] }
                    .map { if (it.groupValues[2] == "d") 5 else "x" }
                val result = runCatching { String.format(Locale.ROOT, element.textContent, *values.toTypedArray()) }
                assertTrue("$folder $name: ${result.exceptionOrNull()}", result.isSuccess)
            }
        }
    }
}
