package io.github.andrianleah.xtratv.feature.player

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.andrianleah.xtratv.core.designsystem.px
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

    private fun show(chatWidth: Int = 480) = compose.setContent {
        XtraTvTheme {
            Controls(watchedStream, "luna", emptyList(), null, Panel.None, ControlsLayout.Beside, ChatSide.Right, chatWidth = chatWidth, onOpen = {})
        }
    }

    private fun badgeTop(chatWidth: Int): Float {
        show(chatWidth)
        compose.waitForIdle()
        return compose.onNodeWithTag("live-badge").getUnclippedBoundsInRoot().top.value
    }

    /** Pair 73: with the narrow chat the video is 864 high and the band above it 108: the title row is centred in it (frame: top 35). */
    @Test
    fun theTitleRowIsCentredInTheBandOverANarrowChat() {
        val top = badgeTop(384)
        val badge = compose.onNodeWithTag("live-badge").getUnclippedBoundsInRoot()
        assertEquals(54.px.value, (badge.top.value + badge.bottom.value) / 2, 0.51f)
        assertEquals(35.px.value, top, 1f)
    }

    /** Pair 74: with the wide chat the band is 162: the row's centre is at 81 (frame: top 62). */
    @Test
    fun theTitleRowIsCentredInTheBandOverAWideChat() {
        badgeTop(576)
        val badge = compose.onNodeWithTag("live-badge").getUnclippedBoundsInRoot()
        assertEquals(81.px.value, (badge.top.value + badge.bottom.value) / 2, 0.51f)
    }

    /** The ad chips stand on the title row's top at every chat width. */
    @Test
    fun theAdChipsFollowTheTitleRow() {
        val chips = mutableMapOf<Int, Float>()
        compose.setContent { XtraTvTheme { for (width in listOf(384, 480, 576)) chips[width] = titleRowTop(width).value } }
        compose.waitForIdle()
        for (width in listOf(384, 480, 576)) assertEquals("width $width", badgeTopFor(width), chips.getValue(width), 1f)
    }

    private fun badgeTopFor(chatWidth: Int): Float = when (chatWidth) { 384 -> 35.px.value; 480 -> 44.px.value; else -> 62.px.value }

    /** The normal chat keeps the row at 44 where frames 29, 35, 40 and 41 draw it. */
    @Test
    fun theNormalChatKeepsTheTitleRowAtTheFilesTop() {
        assertEquals(44.px.value, badgeTop(480), 0.51f)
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

    /** Mockup "Player — live bar: Live": centred at y 956, below the video (which ends at 945), as when behind. */
    @Test
    fun theLiveBarIsBelowTheVideo() {
        show()
        val bar = compose.onNodeWithTag("seek-bar").getUnclippedBoundsInRoot()
        assertEquals(478f, (bar.top.value + bar.bottom.value) / 2, 1f)
    }

    /** The focused thumb reaches past the bar's end: "IN DIRETTA" leaves it room, and "LIVE" ends at the margin. */
    @Test
    @Config(qualifiers = "it-w960dp-h540dp-xhdpi")
    fun aLongLiveMarkLeavesTheThumbRoom() {
        show()
        val bar = compose.onNodeWithTag("seek-bar").getUnclippedBoundsInRoot()
        val mark = compose.onNodeWithTag("live-mark").getUnclippedBoundsInRoot()
        assertTrue("${mark.left} after ${bar.right}", mark.left.value >= bar.right.value + 8)
        assertEquals((1920 - 480 - 56) / 2f, mark.right.value, 1f)
    }
}
