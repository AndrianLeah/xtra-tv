package io.github.andrianleah.xtratv.feature.player.clip

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ClipEndedTest {
    @get:Rule val compose = createComposeRule()

    /** Pair 62: the message block's centre is 8 above the screen's (the file draws it 7 above). */
    @Test
    fun theMessageBlockStandsWhereTheFileDrawsIt() {
        compose.setContent { XtraTvTheme { ClipEnded(playback = null, onReplay = {}, onLeave = {}) } }
        compose.waitForIdle()
        val shape = compose.onNodeWithTag("state-message").fetchSemanticsNode().boundsInRoot
        val buttons = compose.onNodeWithText("Replay").fetchSemanticsNode().boundsInRoot
        assertEquals(540f - 8f, (shape.top + buttons.bottom) / 2, 1f)
    }
}
