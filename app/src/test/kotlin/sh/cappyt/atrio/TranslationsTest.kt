package sh.cappyt.atrio

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.w3c.dom.Element

/** Each language holds each text, with the format arguments of the English one. */
class TranslationsTest {
    private val res = File("src/main/res")
    private val languages = listOf("it", "de", "fr", "es", "pt", "pt-rPT", "cs", "sk", "pl", "da")

    /** The quantities that a whole number can have. */
    private val quantities = mapOf(
        "cs" to setOf("one", "few", "other"),
        "sk" to setOf("one", "few", "other"),
        "pl" to setOf("one", "few", "many", "other"),
    )

    /** Name, or name and quantity, to text. The texts of the debug gallery and the ones that do not translate are left out. */
    private fun texts(folder: String): Map<String, String> = buildMap {
        for (file in File(res, folder).listFiles { f -> f.name.startsWith("strings_") }.orEmpty()) {
            val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
            val nodes = root.childNodes
            for (i in 0 until nodes.length) {
                val node = nodes.item(i) as? Element ?: continue
                val name = node.getAttribute("name")
                if (name.startsWith("design_gallery_") || node.getAttribute("translatable") == "false") continue
                if (node.tagName != "plurals") {
                    put(name, node.textContent)
                } else {
                    val items = node.getElementsByTagName("item")
                    for (n in 0 until items.length) (items.item(n) as Element).let { put("$name#${it.getAttribute("quantity")}", it.textContent) }
                }
            }
        }
    }

    private fun arguments(text: String) = Regex("%(\\d\\$)?[.\\d]*[sdf%]").findAll(text).map { it.value }.sorted().toList()

    private val english = texts("values")

    @Test
    fun eachLanguageHasEachTextWithItsArguments() {
        for (language in languages) {
            val texts = texts("values-$language")
            assertEquals(english.keys.map { it.substringBefore('#') }.toSet(), texts.keys.map { it.substringBefore('#') }.toSet(), language)
            for ((key, text) in texts) {
                val source = english[key] ?: english.getValue(key.substringBefore('#') + "#other")
                assertEquals(arguments(source), arguments(text), "$language $key")
                assertTrue(text.isNotBlank(), "$language $key")
            }
        }
    }

    @Test
    fun eachPluralHasTheQuantitiesOfItsLanguage() {
        val plurals = english.keys.filter { '#' in it }.map { it.substringBefore('#') }.toSet()
        for (language in languages) {
            val keys = texts("values-$language").keys
            for (name in plurals) for (quantity in quantities[language] ?: setOf("one", "other")) {
                assertTrue("$name#$quantity" in keys, "$language $name#$quantity")
            }
        }
    }

    /** An apostrophe or a quote with no escape ends or breaks the text in Android. */
    @Test
    fun theQuotesAreEscaped() {
        for (folder in listOf("values") + languages.map { "values-$it" }) for ((key, text) in texts(folder)) {
            assertTrue(Regex("(?<!\\\\)['\"]").find(text) == null, "$folder $key: $text")
        }
    }

    @Test
    fun noFolderIsForgotten() {
        val folders = res.listFiles { f -> File(f, "strings_home.xml").exists() }.orEmpty().map { it.name }.toSet()
        assertEquals(languages.map { "values-$it" }.toSet() + "values", folders)
    }
}
