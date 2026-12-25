package no.trm.mobil

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Verifies strict 1:1 parity and Android XML safety between English (values/strings.xml)
 * and Norwegian Bokmål (values-nb/strings.xml) string resources.
 */
class StringsResourceParityTest {

    private data class RawXmlResources(
        val strings: Map<String, String>,
        val duplicateStringKeys: List<String>,
        val plurals: Map<String, Map<String, String>>,
        val duplicatePluralKeys: List<String>
    )

    private val placeholderRegex = Regex("""%(?:(\d+)\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z]""")

    private fun parseRaw(file: File): RawXmlResources {
        assertTrue("Expected strings resource file to exist: ${file.path}", file.isFile)
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = false
        val doc = factory.newDocumentBuilder().parse(file)
        doc.documentElement.normalize()

        val strings = LinkedHashMap<String, String>()
        val dupStrings = mutableListOf<String>()
        val stringNodes = doc.getElementsByTagName("string")
        for (i in 0 until stringNodes.length) {
            val el = stringNodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            assertTrue("Found <string> with blank name in ${file.path}", name.isNotBlank())
            if (strings.containsKey(name)) dupStrings.add(name)
            strings[name] = el.textContent ?: ""
        }

        val plurals = LinkedHashMap<String, Map<String, String>>()
        val dupPlurals = mutableListOf<String>()
        val pluralNodes = doc.getElementsByTagName("plurals")
        for (i in 0 until pluralNodes.length) {
            val el = pluralNodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            assertTrue("Found <plurals> with blank name in ${file.path}", name.isNotBlank())
            if (plurals.containsKey(name)) dupPlurals.add(name)
            val items = LinkedHashMap<String, String>()
            val itemNodes = el.getElementsByTagName("item")
            for (j in 0 until itemNodes.length) {
                val itemEl = itemNodes.item(j) as? Element ?: continue
                val qty = itemEl.getAttribute("quantity")
                assertTrue("Found <item> with blank quantity in <plurals name=\"$name\">", qty.isNotBlank())
                items[qty] = itemEl.textContent ?: ""
            }
            plurals[name] = items
        }

        return RawXmlResources(strings, dupStrings, plurals, dupPlurals)
    }

    private fun extractPlaceholders(rawText: String): List<String> {
        // Strip escaped literal percent signs (%%) before matching format specifiers.
        val withoutEscapedPercent = rawText.replace("%%", "")
        return placeholderRegex.findAll(withoutEscapedPercent).map { it.value }.sorted().toList()
    }

    private fun hasUnescapedApostrophe(rawText: String): Boolean {
        for (i in rawText.indices) {
            if (rawText[i] == '\'') {
                var backslashes = 0
                var j = i - 1
                while (j >= 0 && rawText[j] == '\\') {
                    backslashes++
                    j--
                }
                if (backslashes % 2 == 0) return true
            }
        }
        return false
    }

    @Test
    fun englishAndNorwegianStringsXmlExistParseAndHaveIdenticalKeys() {
        val enFile = TestStringResources.resolveStringsXml("en")
        val nbFile = TestStringResources.resolveStringsXml("nb")
        val en = parseRaw(enFile)
        val nb = parseRaw(nbFile)

        assertTrue("English strings.xml should not be empty", en.strings.isNotEmpty())
        assertTrue("Norwegian strings.xml should not be empty", nb.strings.isNotEmpty())
        assertEquals("Duplicate <string> keys in values/strings.xml", emptyList<String>(), en.duplicateStringKeys)
        assertEquals("Duplicate <string> keys in values-nb/strings.xml", emptyList<String>(), nb.duplicateStringKeys)
        assertEquals("Duplicate <plurals> keys in values/strings.xml", emptyList<String>(), en.duplicatePluralKeys)
        assertEquals("Duplicate <plurals> keys in values-nb/strings.xml", emptyList<String>(), nb.duplicatePluralKeys)

        val missingInNb = en.strings.keys - nb.strings.keys
        val extraInNb = nb.strings.keys - en.strings.keys
        assertEquals("Strings present in EN but missing in NB", emptySet<String>(), missingInNb)
        assertEquals("Strings present in NB but missing in EN", emptySet<String>(), extraInNb)

        val missingPluralsInNb = en.plurals.keys - nb.plurals.keys
        val extraPluralsInNb = nb.plurals.keys - en.plurals.keys
        assertEquals("Plurals present in EN but missing in NB", emptySet<String>(), missingPluralsInNb)
        assertEquals("Plurals present in NB but missing in EN", emptySet<String>(), extraPluralsInNb)
    }

    @Test
    fun pluralsHaveIdenticalQuantitySetsAndPlaceholdersMatchAcrossLocales() {
        val en = parseRaw(TestStringResources.resolveStringsXml("en"))
        val nb = parseRaw(TestStringResources.resolveStringsXml("nb"))

        for ((key, enVal) in en.strings) {
            val nbVal = nb.strings[key] ?: continue
            assertEquals(
                "Format placeholder mismatch for <string name=\"$key\"> (EN='$enVal', NB='$nbVal')",
                extractPlaceholders(enVal),
                extractPlaceholders(nbVal)
            )
        }

        val expectedQuantities = setOf("one", "other")
        for ((key, enItems) in en.plurals) {
            val nbItems = nb.plurals[key] ?: continue
            assertEquals("Unexpected quantity set in EN <plurals name=\"$key\">", expectedQuantities, enItems.keys)
            assertEquals("Quantity set mismatch for <plurals name=\"$key\">", enItems.keys, nbItems.keys)
            for ((qty, enVal) in enItems) {
                val nbVal = nbItems[qty] ?: continue
                assertEquals(
                    "Format placeholder mismatch for <plurals name=\"$key\" quantity=\"$qty\"> (EN='$enVal', NB='$nbVal')",
                    extractPlaceholders(enVal),
                    extractPlaceholders(nbVal)
                )
            }
        }
    }

    @Test
    fun zeroUnescapedApostrophesInEitherStringsXml() {
        for (locale in listOf("en", "nb")) {
            val parsed = parseRaw(TestStringResources.resolveStringsXml(locale))
            val badStrings = parsed.strings.filterValues { hasUnescapedApostrophe(it) }.keys
            assertEquals("Unescaped apostrophe found in <string> ($locale)", emptySet<String>(), badStrings)

            val badPlurals = mutableListOf<String>()
            for ((key, items) in parsed.plurals) {
                for ((qty, value) in items) {
                    if (hasUnescapedApostrophe(value)) {
                        badPlurals.add("$key[$qty]")
                    }
                }
            }
            assertEquals("Unescaped apostrophe found in <plurals> ($locale)", emptyList<String>(), badPlurals)
        }
    }
}
