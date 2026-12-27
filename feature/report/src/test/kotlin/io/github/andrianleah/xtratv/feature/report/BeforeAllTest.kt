package io.github.andrianleah.xtratv.feature.report

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.testing.FakeReports
import io.github.andrianleah.xtratv.core.testing.TvMode
import io.github.andrianleah.xtratv.core.testing.press
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** The report of a crash comes before the app, or doesn't come at all. */
@RunWith(RobolectricTestRunner::class)
class BeforeAllTest {
    @get:Rule val compose = createComposeRule()

    /** How often the app was made: a Following that crashes must not have begun. */
    private var made = 0
    private var begun = 0
    private var language = Locale.ENGLISH
    private var back = {}

    private fun show(reports: FakeReports, wanted: Boolean = true) = compose.setContent {
        val dispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
        SideEffect { back = dispatcher::onBackPressed }
        TvMode {
            BeforeAll(reports, wanted, language, onApp = { begun++ }) {
                SideEffect { made++ }
                Box(Modifier.testTag("app"))
            }
        }
    }

    private fun assertApp() = compose.onNodeWithTag("app").assertExists().let { }
    private fun assertNoPage() = compose.onNodeWithText(TITLE).assertDoesNotExist()

    @Test
    fun whereItIsntWantedTheAppIsThereInTheFirstFrameAndTheCrashWaits() {
        val reports = FakeReports(waiting = true)
        reports.found.complete(FakeReports.CRASHED)
        compose.mainClock.autoAdvance = false
        show(reports, wanted = false)
        assertApp()
        compose.mainClock.advanceTimeBy(1_000)
        assertNoPage()
        assertTrue(reports.shown.isEmpty())
        assertEquals("it was there from the first", 0, begun)
    }

    @Test
    fun theAppHasntBegunUntilContinue() {
        val reports = FakeReports(waiting = true)
        show(reports)
        compose.waitForIdle()
        assertEquals(0, made)
        assertNoPage()

        reports.found.complete(FakeReports.CRASHED)
        compose.waitForIdle()
        compose.onNodeWithText(TITLE).assertExists()
        compose.waitUntil(5_000) { reports.shown.isNotEmpty() }
        assertEquals(setOf(FakeReports.CRASHED), reports.shown)
        assertTrue("Android may make the screen again", reports.left.isEmpty())
        assertEquals(0 to 0, made to begun)

        compose.press(Key.DirectionCenter)
        assertApp()
        assertNoPage()
        assertEquals(1, begun)
        assertEquals(listOf(FakeReports.CRASHED), reports.left)
    }

    @Test
    fun backGoesOnToTheAppToo() {
        val reports = FakeReports(waiting = true)
        reports.found.complete(FakeReports.CRASHED)
        show(reports)
        compose.waitForIdle()
        compose.runOnIdle { back() }
        compose.waitForIdle()
        assertApp()
        assertEquals(1, begun)
    }

    /** Or the next start would take it for a page that failed, and keep the next crash to itself. */
    @Test
    fun itIsLeftEvenBeforeItsCodeIsDrawn() {
        val reports = FakeReports(waiting = true)
        reports.found.complete(FakeReports.CRASHED)
        compose.mainClock.autoAdvance = false
        show(reports)
        repeat(20) { if (compose.onAllNodesWithText(TITLE).fetchSemanticsNodes().isEmpty()) compose.mainClock.advanceTimeByFrame() }
        assertTrue("the code isn't there yet", reports.shown.isEmpty())
        compose.runOnUiThread { back() }
        assertEquals(listOf(FakeReports.CRASHED), reports.left)
    }

    @Test
    fun withNothingToShowAfterAllItGoesOn() {
        val reports = FakeReports(waiting = true)
        show(reports)
        reports.found.complete(null)
        compose.waitForIdle()
        assertApp()
        assertNoPage()
        assertTrue(reports.shown.isEmpty())
        assertEquals(1, begun)
    }

    /** The app is in the language last chosen in Settings, whatever the TV's. */
    @Test
    fun itIsInTheAppsLanguage() {
        language = Locale.ITALIAN
        val reports = FakeReports(waiting = true)
        reports.found.complete(FakeReports.CRASHED)
        show(reports)
        compose.waitForIdle()
        compose.onNodeWithText("Xtra TV si è chiusa all’improvviso").assertExists()
        compose.onNodeWithText("Continua").assertExists()
    }

    private companion object {
        const val TITLE = "Xtra TV closed unexpectedly"
    }
}
