package io.github.andrianleah.xtratv.language

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every language has every text of every module, with the same placeholders and the plural forms its grammar needs. */
class TranslationsTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

    private val folders = listOf(
        "values-it", "values-es", "values-pt", "values-fr", "values-de", "values-nl", "values-pl", "values-tr", "values-ru", "values-uk",
        "values-ja", "values-ko", "values-b+zh+Hans", "values-b+zh+Hant",
    )

    private val modules = listOf("app", "core", "feature").flatMap { dir ->
        val base = File(root, dir)
        (if (File(base, "src").exists()) listOf(base) else base.listFiles().orEmpty().toList()).map { File(it, "src/main/res") }
    }.filter { File(it, "values/strings.xml").exists() }

    /** A text by name; a plural's forms by `name#form`. */
    private fun texts(file: File): Map<String, String> {
        if (!file.exists()) return emptyMap()
        val resources = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        return buildMap {
            for (i in 0 until resources.childNodes.length) {
                val node = resources.childNodes.item(i) as? Element ?: continue
                if (node.getAttribute("translatable") == "false") continue
                val name = node.getAttribute("name")
                if (node.tagName == "string") put(name, node.textContent)
                if (node.tagName == "plurals") {
                    val forms = node.getElementsByTagName("item")
                    for (f in 0 until forms.length) (forms.item(f) as Element).let { put("$name#${it.getAttribute("quantity")}", it.textContent) }
                }
            }
        }
    }

    private fun forms(folder: String): Set<String> = when (folder) {
        "values-ru", "values-uk", "values-pl" -> setOf("one", "few", "many", "other")
        "values-ja", "values-ko", "values-b+zh+Hans", "values-b+zh+Hant" -> setOf("other")
        else -> setOf("one", "other")
    }

    /** The forms a language may add: the romance ones say a million their own way ("1,2 M de vues"). */
    private fun optionalForms(folder: String): Set<String> = when (folder) {
        "values-it", "values-es", "values-pt", "values-fr" -> setOf("many")
        else -> emptySet()
    }

    /** What `String.format` fills in: `%s`, `%d`, `%1$s`, `%2$02d`; `%%` is a percent sign. */
    private fun placeholders(text: String) =
        Regex("""%(\d+\$)?[-+0-9.,]*[a-zA-Z]""").findAll(text.replace("%%", "")).map { it.value }.sorted().toList()

    @Test
    fun everyPlaceholderIsSeen() {
        assertEquals(listOf("%d"), placeholders("%d min"))
        assertEquals(listOf("%s"), placeholders("Now · %s"))
        assertEquals(listOf("%1\$d", "%2\$02d"), placeholders("%1\$d h %2\$02d min"))
        assertEquals(listOf("%1\$s"), placeholders("%%%1\$s, 50% off"))
    }

    @Test
    fun everyLanguageHasEveryText() {
        assertTrue("modules found: $modules", modules.size >= 9)
        val problems = mutableListOf<String>()
        for (module in modules) {
            val english = texts(File(module, "values/strings.xml"))
            for (folder in folders) {
                val expected = english.keys.filter { "#" !in it } +
                    english.keys.filter { it.endsWith("#other") }.flatMap { key -> forms(folder).map { key.substringBefore("#") + "#$it" } }
                val there = texts(File(module, "$folder/strings.xml"))
                val where = "${module.relativeTo(root).path.substringBefore("src")}$folder"
                (expected.toSet() - there.keys).forEach { problems += "$where: $it is missing" }
                val optional = english.keys.filter { it.endsWith("#other") }.flatMap { key -> optionalForms(folder).map { key.substringBefore("#") + "#$it" } }
                (there.keys - expected.toSet() - optional.toSet()).forEach { problems += "$where: $it is not in English" }
                there.forEach { (key, text) ->
                    val original = english[key] ?: english[key.substringBefore("#") + "#other"] ?: return@forEach
                    if (placeholders(text) != placeholders(original)) problems += "$where: $key has ${placeholders(text)}, not ${placeholders(original)}"
                    if (text.isBlank()) problems += "$where: $key is empty"
                }
            }
        }
        assertEquals(problems.take(20).joinToString("\n"), 0, problems.size)
    }

    /** Every text is typed with ’ like the rest of the app: `\'` is an Android escape, not a character of the text. */
    @Test
    fun noStringHasAnEscapedApostrophe() {
        val problems = mutableListOf<String>()
        for (module in modules) for (folder in listOf("values") + folders) {
            texts(File(module, "$folder/strings.xml")).forEach { (key, text) ->
                if ("\\'" in text) problems += "${module.relativeTo(root).path.substringBefore("src")}$folder: $key has \\'"
            }
        }
        assertEquals(problems.joinToString("\n"), 0, problems.size)
    }

    /** Browse's "Followed" (the categories you follow) and Following's title are two screens: the words differ in every language. */
    @Test
    fun browseFollowedDiffersFromFollowingsTitle() {
        fun word(module: String, folder: String, key: String) = texts(File(root, "feature/$module/src/main/res/$folder/strings.xml"))[key]
        val problems = (listOf("values") + folders).filter { word("browse", it, "browse_followed").equals(word("following", it, "following_title"), ignoreCase = true) }
        assertEquals("same word in: $problems", 0, problems.size)
    }
}
