package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.Collator
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ChoicesTest {
    @get:Rule val compose = createComposeRule()

    private val collator = Collator.getInstance(Locale.ENGLISH)
    private val names = mapOf(
        StreamLanguage.IT to "Italiano", StreamLanguage.EN to "English", StreamLanguage.DE to "Deutsch", StreamLanguage.OTHER to "Other",
    )
    private fun name(language: StreamLanguage) = names[language] ?: language.name

    private fun text(vararg parts: String, languages: Set<StreamLanguage>): String {
        var result = ""
        compose.setContent { result = choiceText(*parts, languages = languages) }
        compose.waitForIdle()
        return result
    }

    @Test
    fun theAppLanguageComesFirst() {
        val list = panelLanguages(StreamLanguage.IT, collator, ::name)
        assertEquals(StreamLanguage.entries.size, list.size)
        assertEquals(StreamLanguage.IT, list.first())
        assertEquals(StreamLanguage.OTHER, list.last())
        val rest = list.drop(1).dropLast(1)
        assertEquals(rest.sortedWith { a, b -> collator.compare(name(a), name(b)) }, rest)
    }

    @Test
    fun noAppLanguageKeepsTheOrder() {
        val list = panelLanguages(null, collator, ::name)
        assertEquals(StreamLanguage.OTHER, list.last())
        val rest = list.dropLast(1)
        assertEquals(rest.sortedWith { a, b -> collator.compare(name(a), name(b)) }, rest)
    }

    @Test
    fun choiceTextNamesOneLanguage() {
        assertEquals("Most viewers · Italiano", text("Most viewers", languages = setOf(StreamLanguage.IT)))
    }

    @Test
    fun choiceTextCountsSeveral() {
        assertEquals("Most viewers · 2 languages", text("Most viewers", languages = setOf(StreamLanguage.IT, StreamLanguage.EN)))
    }

    @Test
    fun choiceTextWithoutLanguages() {
        assertEquals("Most viewers", text("Most viewers", languages = emptySet()))
    }
}
