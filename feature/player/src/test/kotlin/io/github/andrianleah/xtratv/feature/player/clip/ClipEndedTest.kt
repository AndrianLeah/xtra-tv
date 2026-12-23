package io.github.andrianleah.xtratv.feature.player.clip

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.feature.player.shared.OnDemandEnded
import io.github.andrianleah.xtratv.feature.player.vod.VodEnded
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ClipEndedTest {
    @get:Rule val compose = createComposeRule()

    /** The mockups, one line of text: the message block from y 250 of the 1080 frame, the buttons (80 high) from y 736. */
    @Test
    fun aShortMessageSitsWhereTheMockupsDrawIt() {
        compose.setContent { XtraTvTheme { OnDemandEnded(DesignR.drawable.ic_replay, "End of the clip", "Body", "Replay" to {}, "Back" to {}) } }
        compose.waitForIdle()
        val shape = compose.onNodeWithTag("state-message").fetchSemanticsNode().boundsInRoot
        val buttons = compose.onNodeWithText("Replay").fetchSemanticsNode().boundsInRoot
        assertEquals(250f, shape.top, 1f)
        assertEquals(736f, buttons.top, 1f)
    }

    /** Past broadcast and clip: the one end screen, the title and the buttons where the other has them. */
    @Test
    fun bothEndScreensSitAlike() {
        var clip by mutableStateOf(true)
        compose.setContent { XtraTvTheme { if (clip) ClipEnded(null, {}, {}) else VodEnded(null, "luna", {}, {}) } }
        compose.waitForIdle()
        val clipTitle = compose.onNodeWithText("End of the clip").fetchSemanticsNode().boundsInRoot.top
        val clipButtons = compose.onNodeWithText("Replay").fetchSemanticsNode().boundsInRoot.top
        clip = false
        compose.waitForIdle()
        val vodTitle = compose.onNodeWithText("That’s the end of this broadcast").fetchSemanticsNode().boundsInRoot.top
        val vodButtons = compose.onNodeWithText("Watch again").fetchSemanticsNode().boundsInRoot.top
        assertEquals(clipTitle, vodTitle, 1f)
        assertEquals(clipButtons, vodButtons, 1f)
    }

    private fun buttonsFollow(title: String, body: String) {
        compose.setContent { XtraTvTheme { OnDemandEnded(DesignR.drawable.ic_replay, title, body, "Replay" to {}, "Back" to {}) } }
        compose.waitForIdle()
        val text = compose.onNodeWithText(body.ifEmpty { title }).fetchSemanticsNode().boundsInRoot
        val buttons = compose.onNodeWithText("Replay").fetchSemanticsNode().boundsInRoot
        assertEquals(text.bottom + 50f, buttons.top, 1f)
        assertTrue(buttons.bottom <= 1080f)
    }

    /** A long body (three lines of 89 characters; the test font has no real widths, so the lines are broken by hand) pushes the buttons down; nothing is cut and nothing overlaps. */
    @Test
    fun aLongBodyPushesTheButtonsDown() = buttonsFollow("End of the clip", List(3) { "A long clip title ".repeat(5).trim() }.joinToString("\n"))

    /** A title that wraps does the same. */
    @Test
    fun aWrappedTitlePushesTheButtonsDown() = buttonsFollow("A very long title\nthat wraps onto a second line", "Body")
}
