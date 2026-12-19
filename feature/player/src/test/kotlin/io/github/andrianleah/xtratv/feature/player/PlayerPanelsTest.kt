package io.github.andrianleah.xtratv.feature.player

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.player.Quality
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockup "Player — quality, 720p60 focused, Source chosen". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PlayerPanelsTest {
    @get:Rule val compose = createComposeRule()

    private val source = Quality(1080, 60f)
    private val hd = Quality(720, 60f)

    private fun show(selected: Quality?) {
        compose.setContent { XtraTvTheme { QualityPanel(listOf(source, hd), selected, mediaPlayer = null, Modifier) {} } }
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
}
