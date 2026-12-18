package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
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

    private fun group(build: @Composable () -> ChoiceGroup): ChoiceGroup {
        lateinit var group: ChoiceGroup
        compose.setContent { group = build() }
        compose.waitForIdle()
        return group
    }

    @Test
    @Config(qualifiers = "it")
    fun languageChoiceGroupStartsWithAllLanguagesThenTheAppsLanguage() {
        val group = group { languageChoiceGroup(emptySet()) {} }
        val keys = group.rows.map { it.key }
        assertEquals(listOf("lang-all", "lang-IT"), keys.take(2))
        assertEquals("lang-OTHER", keys.last())
        assertEquals(StreamLanguage.entries.size + 1, keys.size)
        assertEquals(listOf("lang-all"), group.rows.filter { it.chosen }.map { it.key })
    }

    @Test
    fun languageChoiceGroupChoosesTheLanguagesGiven() {
        val group = group { languageChoiceGroup(setOf(StreamLanguage.EN, StreamLanguage.DE)) {} }
        assertEquals(setOf("lang-EN", "lang-DE"), group.rows.filter { it.chosen }.map { it.key }.toSet())
    }

    @Test
    fun eachGroupKeepsItsRowKeys() {
        lateinit var groups: List<ChoiceGroup>
        compose.setContent {
            groups = listOf(
                streamOrderChoiceGroup(StreamOrder.MostViewers) {}, videoTypeChoiceGroup(VideoType.Archive) {},
                videoOrderChoiceGroup(VideoOrder.Newest) {}, clipPeriodChoiceGroup(ClipPeriod.LastDay) {},
            )
        }
        compose.waitForIdle()
        assertEquals(
            listOf("order-MostViewers", "type-Archive", "video-order-Newest", "period-LastDay"),
            groups.map { it.rows.first().key },
        )
    }

    @Test
    fun aPickCallsBackWithTheValue() {
        val orders = mutableListOf<StreamOrder>()
        val types = mutableListOf<VideoType>()
        val videoOrders = mutableListOf<VideoOrder>()
        val periods = mutableListOf<ClipPeriod>()
        val languages = mutableListOf<StreamLanguage?>()
        lateinit var groups: List<ChoiceGroup>
        compose.setContent {
            groups = listOf(
                streamOrderChoiceGroup(StreamOrder.MostViewers) { orders += it }, videoTypeChoiceGroup(VideoType.Archive) { types += it },
                videoOrderChoiceGroup(VideoOrder.Newest) { videoOrders += it }, clipPeriodChoiceGroup(ClipPeriod.LastDay) { periods += it },
                languageChoiceGroup(emptySet()) { languages += it },
            )
        }
        compose.waitForIdle()
        groups[0].onPick("order-Recommended")
        groups[1].onPick("type-Upload")
        groups[2].onPick("video-order-MostViewed")
        groups[3].onPick("period-AllTime")
        groups[4].onPick("lang-FR")
        groups[4].onPick("lang-all")
        assertEquals(listOf(StreamOrder.Recommended), orders)
        assertEquals(listOf(VideoType.Upload), types)
        assertEquals(listOf(VideoOrder.MostViewed), videoOrders)
        assertEquals(listOf(ClipPeriod.AllTime), periods)
        assertEquals(listOf(StreamLanguage.FR, null), languages)
    }
}
