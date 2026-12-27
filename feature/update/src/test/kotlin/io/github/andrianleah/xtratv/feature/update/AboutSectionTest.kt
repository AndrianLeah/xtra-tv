package io.github.andrianleah.xtratv.feature.update

import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.navigation.Route
import io.github.andrianleah.xtratv.core.navigation.ReportRoute
import io.github.andrianleah.xtratv.core.navigation.UpdateRoute
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.LocaleStrings
import io.github.andrianleah.xtratv.core.settings.SectionShape
import io.github.andrianleah.xtratv.core.settings.SettingItem
import io.github.andrianleah.xtratv.core.testing.FakeReports
import io.github.andrianleah.xtratv.core.update.ReleaseSource
import io.github.andrianleah.xtratv.core.update.UpdateChecker
import io.github.andrianleah.xtratv.core.update.Version
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class AboutSectionTest {
    private val at = Instant.parse("2026-12-14T17:02:00Z").toEpochMilli()

    private val locale = MutableStateFlow(Locale.ENGLISH)

    private val reports = FakeReports()
    private var use24Hour = true
    private var now = Instant.ofEpochMilli(at)

    private fun section(source: ReleaseSource) = aboutSection(
        LocaleStrings(ApplicationProvider.getApplicationContext(), locale), UpdateChecker(source, { Version(0, 3, 2) }, clock = { at }), { Version(0, 3, 2) }, reports,
        use24Hour = { use24Hour }, now = { now }, zone = ZoneOffset.UTC,
    )

    private class Navigations : ActionScope {
        val routes = mutableListOf<Pair<Route, Boolean>>()
        override fun navigate(route: Route, clearBackStack: Boolean) { routes += route to clearBackStack }
    }

    private fun action(section: io.github.andrianleah.xtratv.core.settings.SettingsSection, index: Int) = section.items[index] as SettingItem.Action

    /** The colour and the shape the design file gives this section (Settings — section focused). */
    @Test
    fun theSectionHasItsOwnColourAndShape() {
        val section = section { null }
        assertEquals(3 to SectionShape.Cookie9, section.colour to section.shape)
    }

    /** Mockup "Settings — About". */
    @Test
    fun aboutListsItsRows() {
        val items = section { null }.items
        assertEquals(
            listOf(R.string.about_version, R.string.about_check_now, R.string.update_auto, R.string.about_report, R.string.about_licence, R.string.about_credits),
            items.map {
                when (it) {
                    is SettingItem.Heading -> error("no heading here")
                    is SettingItem.Action -> it.title
                    is SettingItem.Switch -> it.setting.title
                    is SettingItem.Choice -> it.setting.title
                    is SettingItem.Options<*> -> it.setting.title
                }
            },
        )
    }

    @Test
    fun theRowsFollowTheLanguage() = runTest {
        val about = section { null }
        action(about, 1).run(Navigations())
        reports.last.value = FakeReports.CRASHED
        val english = listOf(1, 3, 4, 5).map { action(about, it).detail.first() }
        locale.value = Locale.ITALIAN
        assertEquals("Aggiornata · controllato oggi alle 17:02", action(about, 1).detail.first())
        val italian = listOf(1, 3, 4, 5).map { action(about, it).detail.first() }
        assertNotEquals(english, italian)
        assertEquals("Ultima chiusura improvvisa: 27 dic, 07:16", italian[1])
    }

    /** Mockup "Settings — About, after a crash": when the last crash was, or nothing. */
    @Test
    fun aProblemIsReportedFromHere() = runTest {
        val about = section { null }
        val report = action(about, 3)
        assertEquals(null, report.detail.first())
        reports.last.value = FakeReports.CRASHED
        assertEquals("Last crash: Dec 27, 07:16", report.detail.first())
        val navigations = Navigations()
        report.run(navigations)
        assertEquals(listOf<Pair<Route, Boolean>>(ReportRoute to false), navigations.routes)
    }

    @Test
    fun checkNowShowsTheResult() = runTest {
        val about = section { null }
        val check = action(about, 1)
        check.run(Navigations())
        assertEquals("Up to date · checked today at 17:02", check.detail.first())
        assertEquals("0.3.2", action(about, 0).detail.first())
    }

    /** The time is written as the TV's clock is set, not as its language habitually does. */
    @Test
    fun theTimeFollowsTheTvsClock() = runTest {
        use24Hour = false
        locale.value = Locale.US
        val about = section { null }
        action(about, 1).run(Navigations())
        assertEquals("Up to date · checked today at 5:02 PM", action(about, 1).detail.first()?.replace('\u202F', ' '))
    }

    /** The app stays open overnight: yesterday's check says its day. */
    @Test
    fun aCheckFromAnotherDaySaysWhichDay() = runTest {
        val about = section { null }
        action(about, 1).run(Navigations())
        now = Instant.parse("2026-12-15T08:00:00Z")
        assertEquals("Up to date · checked on Dec 14 at 17:02", action(about, 1).detail.first())
    }

    @Test
    fun checkNowOpensTheOffer() = runTest {
        val about = section { newer }
        val navigations = Navigations()
        action(about, 1).run(navigations)
        assertEquals(listOf<Pair<Route, Boolean>>(UpdateRoute to false), navigations.routes)
        assertEquals("Xtra TV 0.4.0 available", action(about, 1).detail.first())
    }

    /** Review Focus 1. */
    @Test
    fun unreachableSaysCouldNotCheck() = runTest {
        val about = section { throw IOException("offline") }
        action(about, 1).run(Navigations())
        assertEquals("Couldn’t check", action(about, 1).detail.first())
    }

    /** A check that stops (the screen went) leaves the row as it was: here the earlier "Up to date", not a blank. */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aCancelledUpdateCheckLeavesTheAboutRowAsItWas() = runTest {
        var hang = false
        val about = section { if (hang) awaitCancellation() else null }
        val check = action(about, 1)
        check.run(Navigations())
        val before = check.detail.first()
        hang = true
        val running = launch(UnconfinedTestDispatcher(testScheduler)) { check.run(Navigations()) }
        assertEquals("Checking…", check.detail.first())
        running.cancelAndJoin()
        assertEquals(before, check.detail.first())
    }
}
