package io.github.andrianleah.xtratv.feature.player.shared

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.player.Quality
import androidx.compose.runtime.Composable
import io.github.andrianleah.xtratv.core.twitch.Chapter
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockup "Player — quality, 720p60 focused, Source chosen". */
@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PlayerPanelsTest {
    @get:Rule val compose = createComposeRule()

    private val source = Quality(1080, 60f)
    private val hd = Quality(720, 60f)

    private fun show(selected: Quality?, playing: Quality? = null) {
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { QualityPanel(listOf(source, hd), selected, playing, Modifier) {} }
        }
        compose.waitForIdle()
    }

    /** The rows are the group's rows: 80 high, the chosen one says so, with no subtitle under it. */
    @Test
    fun theQualityRowsAreTheGroupsRows() {
        show(selected = source)
        compose.onNodeWithText("1080p60 · Source").assertIsSelected()
        compose.onNodeWithText("720p60").assertIsNotSelected()
        compose.onNodeWithText("Auto").assertIsNotSelected()
        compose.onNodeWithText("Saved as your default", substring = true).assertDoesNotExist()
        val row = compose.onNodeWithText("720p60").fetchSemanticsNode().boundsInRoot
        assertEquals(80f, row.height, 1f)
    }

    @Test
    fun autoIsTheChosenWhenNothingIsPicked() {
        show(selected = null)
        compose.onNodeWithText("Auto").assertIsSelected()
        compose.onNodeWithText("720p60").assertIsNotSelected()
    }

    @Test
    fun speedLabelUsesTheLocale() {
        assertEquals("1.25×", speedLabel(1.25f, java.util.Locale.ENGLISH))
        assertEquals("1,25×", speedLabel(1.25f, java.util.Locale.ITALIAN))
        assertEquals("1,5×", speedLabel(1.5f, java.util.Locale.ITALIAN))
        assertEquals("1×", speedLabel(1f, java.util.Locale.ENGLISH))
        assertEquals("2×", speedLabel(2f, java.util.Locale.ITALIAN))
    }

    @Test
    fun theSpeedPanelChecksTheChosenSpeed() {
        compose.setContent { XtraTvTheme { SpeedPanel(1.25f, onPick = {}, onClose = {}, modifier = Modifier) } }
        compose.waitForIdle()
        compose.onNodeWithText("Speed").assertExists()
        compose.onNodeWithText("1.25×").assertIsSelected()
        compose.onNodeWithText("1×").assertIsNotSelected()
        compose.onNodeWithText("1.5×").assertIsNotSelected()
        compose.onNodeWithText("2×").assertIsNotSelected()
    }

    @Composable
    private fun Lengths(out: MutableList<String>) {
        out += chapterLength(11_220_000)
        out += chapterLength(2_100_000)
        out += chapterLength(7_500_000)
    }

    @Test
    fun theLengthReadsInHoursAndMinutes() {
        val out = mutableListOf<String>()
        compose.setContent { XtraTvTheme { Lengths(out) } }
        compose.waitForIdle()
        assertEquals(listOf("3 h 07 min", "35 min", "2 h 05 min"), out)
    }

    @Test
    fun theChaptersPanelListsTheCategoriesAndPicks() {
        val chapters = listOf(Chapter("Just Chatting", 0, 7_500_000, null), Chapter("Art", 7_500_000, 2_100_000, null))
        val picked = mutableListOf<Chapter>()
        compose.setContent { XtraTvTheme { ChaptersPanel(chapters, chapters[0], { picked += it }, Modifier) } }
        compose.waitForIdle()
        compose.onNodeWithText("Chapters").assertExists()
        compose.onNodeWithText("Now · from 0:00 · 2 h 05 min").assertExists()
        compose.onNodeWithText("from 2:05:00 · 35 min").assertExists()
        compose.onNodeWithText("Art").performClick()
        assertEquals(listOf(chapters[1]), picked)
    }

    @Test
    fun theChosenQualityHasTheFocus() {
        show(selected = hd)
        compose.onNodeWithText("720p60").assertIsFocused()
    }

    /** Chosen on the live stream, missing from its recording: the remote still finds a row. */
    @Test
    fun autoHasTheFocusWhenTheVideoLacksTheChosenQuality() {
        show(selected = Quality(480, 30f))
        compose.onNodeWithText("Auto").assertIsFocused()
    }

    @Test
    fun autoSaysWhatPlaysNow() {
        show(selected = null, playing = Quality(720, 60f))
        compose.onNodeWithText("now 720p60", substring = true, useUnmergedTree = true).assertExists()
    }
}
