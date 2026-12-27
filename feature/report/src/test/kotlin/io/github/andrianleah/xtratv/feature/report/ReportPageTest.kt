package io.github.andrianleah.xtratv.feature.report

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.report.Report
import io.github.andrianleah.xtratv.core.settings.AppLanguage
import io.github.andrianleah.xtratv.core.settings.WithLanguage
import io.github.andrianleah.xtratv.core.testing.FakeReports
import io.github.andrianleah.xtratv.core.testing.TvMode
import io.github.andrianleah.xtratv.core.testing.press
import io.github.andrianleah.xtratv.core.testing.scan
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale
import java.util.TimeZone

/** The places are those of the drawings under "Crash reports", in their px. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReportPageTest {
    @get:Rule val compose = createComposeRule()

    private val zone = TimeZone.getDefault()
    private var left = 0
    private var shown = 0

    @Before
    fun inItaly() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Rome"))
        Settings.System.putString(ApplicationProvider.getApplicationContext<Context>().contentResolver, Settings.System.TIME_12_24, "24")
    }

    @After fun asItWas() = TimeZone.setDefault(zone)

    /** Its picture stays in `build/pictures`, to look at beside the drawing. */
    private fun show(report: Report, afterCrash: Boolean, picture: String? = null) {
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    Box(Modifier.background(MaterialTheme.colorScheme.background)) { ReportPage(report, afterCrash, onShown = { shown++ }, onLeave = { left++ }) }
                }
            }
        }
        compose.waitForIdle()
        compose.waitUntil(5_000) { shown > 0 }
        if (picture == null) return
        val file = File("build/pictures/$picture.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun place(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot

    private fun assertPlace(x: Float, top: Float, text: String) {
        assertEquals(text, x, place(text).left, 1f)
        assertEquals(text, top, place(text).top, 1f)
    }

    private fun assertCode(report: Report) {
        val code = compose.onNodeWithTag("code")
        assertEquals(Rect(1028f, 152f, 1804f, 928f), code.fetchSemanticsNode().boundsInRoot)
        assertEquals(report.link, scan(code.captureToImage()))
    }

    @Test
    fun afterACrashItSaysSoAndWhatToDoWithTheCode() {
        show(FakeReports.CRASHED, afterCrash = true, picture = "after-a-crash")
        assertPlace(116f, 338f, "Xtra TV closed unexpectedly")
        assertPlace(204f, 545f, "Scan the code with your phone")
        assertPlace(204f, 629f, "Read the report there, then choose how to send it")
        assertPlace(116f, 718f, "Nothing is sent until you do. The report says nothing about your account, the channels you watch or what you search for.")
        compose.onNodeWithText("Continue").assertIsFocused()
        assertEquals(822f, place("Continue").top, 1f)
        assertCode(FakeReports.CRASHED)
    }

    @Test
    fun fromSettingsItSaysWhichCrashItHas() {
        show(FakeReports.CRASHED, afterCrash = false, picture = "last-crash")
        place("Report a problem")
        place("Read the report there, then choose how to send it")
        place("It has the crash of December 27 at 08:16. It says nothing about your account, the channels you watch or what you search for.")
        compose.onNodeWithText("Done").assertIsFocused()
        assertCode(FakeReports.CRASHED)
    }

    @Test
    fun withoutACrashItAsksWhatIsWrong() {
        show(FakeReports.NOTHING_CRASHED, afterCrash = false, picture = "no-crash")
        place("Report a problem")
        place("Write what is wrong, then choose how to send it")
        place("The report has the version of Xtra TV and the model of this TV. It says nothing about your account, the channels you watch or what you search for.")
        compose.onNodeWithText("Done").assertIsFocused()
        assertCode(FakeReports.NOTHING_CRASHED)
    }

    @Test
    fun okLeavesItAndNoOtherKeyTakesTheFocusFromTheButton() {
        show(FakeReports.CRASHED, afterCrash = true)
        listOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown).forEach {
            compose.press(it)
            compose.onNodeWithText("Continue").assertIsFocused()
        }
        assertEquals(0, left)
        compose.press(Key.DirectionCenter)
        assertEquals(1, left)
        assertEquals(1, shown)
    }

    /** The longest words, in the column's width: the page stays inside the screen's margins, and its texts keep off the code. */
    @Test
    fun itFitsInEveryLanguage() {
        var locale by mutableStateOf(Locale.ENGLISH)
        var afterCrash by mutableStateOf(true)
        compose.setContent { TvMode { XtraTvTheme { WithLanguage(locale) { ReportPage(FakeReports.CRASHED, afterCrash, onShown = {}, onLeave = {}) } } } }
        for (language in AppLanguage.entries.mapNotNull { it.tag }) for (crash in listOf(true, false)) {
            compose.runOnIdle {
                locale = Locale.forLanguageTag(language)
                afterCrash = crash
            }
            compose.waitForIdle()
            val texts = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
            assertTrue("$language: ${texts.maxOf { it.bottom }}", texts.minOf { it.top } >= 56f + 120f + 40f && texts.maxOf { it.bottom } <= 1080f - 56f)
            assertTrue("$language: ${texts.maxOf { it.right }}", texts.maxOf { it.right } <= 948f)
        }
    }
}
