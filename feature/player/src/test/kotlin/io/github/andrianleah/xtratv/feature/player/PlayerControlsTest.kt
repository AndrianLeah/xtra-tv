package io.github.andrianleah.xtratv.feature.player

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Texts as wide as on a TV; otherwise every letter is a pixel.
class PlayerControlsTest {
    @get:Rule val compose = createComposeRule()

    private fun show() = compose.setContent {
        XtraTvTheme {
            Controls(watchedStream, "luna", emptyList(), null, Panel.None, ControlsLayout.Beside, ChatSide.Right, chatWidth = 480, onOpen = {})
        }
    }

    /** Mockup: the title starts 150 px from the left, after "LIVE". */
    @Test
    fun theTitleStartsWhereTheMockupSays() {
        show()
        assertEquals(75.dp.value, compose.onNodeWithText("title").getUnclippedBoundsInRoot().left.value, 2f)
    }

    /** "В ЭФИРЕ" is twice as long: the title moves instead of going under it. */
    @Test
    @Config(qualifiers = "ru-w960dp-h540dp-xhdpi")
    fun aLongLiveBadgeMovesTheTitle() {
        show()
        val badge = compose.onNodeWithTag("live-badge").getUnclippedBoundsInRoot()
        assertTrue(compose.onNodeWithText("title").getUnclippedBoundsInRoot().left > badge.right)
    }
}
