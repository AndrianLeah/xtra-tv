package io.github.andrianleah.xtratv.feature.report

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.testing.FakeReports
import io.github.andrianleah.xtratv.core.testing.TvMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The page that Settings opens: the last crash, or none. */
@RunWith(RobolectricTestRunner::class)
class FromSettingsTest {
    @get:Rule val compose = createComposeRule()

    private fun show(reports: FakeReports) {
        compose.setContent { TvMode { XtraTvTheme { FromSettings(reports, onLeave = {}) } } }
        compose.waitForIdle()
    }

    @Test
    fun itHasTheLastCrashWhichThenCountsAsShown() {
        val reports = FakeReports(last = FakeReports.CRASHED)
        show(reports)
        compose.onNodeWithText("Read the report there, then choose how to send it").assertExists()
        compose.waitUntil(5_000) { reports.shown.isNotEmpty() }
        assertEquals(setOf(FakeReports.CRASHED), reports.shown)
    }

    @Test
    fun withoutOneItHasTheVersionAndTheTvAndACrashThatIsFoundMeanwhileTakesItsPlace() {
        val reports = FakeReports()
        show(reports)
        compose.onNodeWithText("Write what is wrong, then choose how to send it").assertExists()
        compose.runOnIdle { reports.last.value = FakeReports.CRASHED }
        compose.onNodeWithText("Read the report there, then choose how to send it").assertExists()
    }
}
