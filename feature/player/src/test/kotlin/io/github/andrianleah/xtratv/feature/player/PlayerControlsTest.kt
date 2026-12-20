package io.github.andrianleah.xtratv.feature.player

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import io.github.andrianleah.xtratv.core.twitch.FollowState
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

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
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

    private fun showOn(side: ChatSide, chatWidth: Int) = compose.setContent {
        XtraTvTheme {
            Controls(watchedStream, "luna", emptyList(), null, Panel.None, ControlsLayout.Beside, side, chatWidth = chatWidth, onOpen = {})
        }
    }

    /** The narrow chat's video ends at 972, past the bar's top (932): the scrim, 260 high, lies under the bar over the video only. */
    @Test
    fun theScrimLiesUnderTheBarOverTheVideoOnly() {
        showOn(ChatSide.Right, 384)
        compose.waitForIdle()
        val scrim = compose.onNodeWithTag("scrim-beside").getUnclippedBoundsInRoot()
        assertEquals(listOf(0f, 356f, 768f, 486f), listOf(scrim.left.value, scrim.top.value, scrim.right.value, scrim.bottom.value))
    }

    @Test
    fun theScrimFollowsTheVideoToTheRightOfALeftChat() {
        showOn(ChatSide.Left, 384)
        compose.waitForIdle()
        val scrim = compose.onNodeWithTag("scrim-beside").getUnclippedBoundsInRoot()
        assertEquals(listOf(192f, 356f, 960f, 486f), listOf(scrim.left.value, scrim.top.value, scrim.right.value, scrim.bottom.value))
    }

    /** The wide chat's video ends at 918, above the bar: nothing to lay a scrim under. */
    @Test
    fun noScrimWhereTheVideoEndsAboveTheBar() {
        showOn(ChatSide.Right, 576)
        compose.waitForIdle()
        compose.onNodeWithTag("scrim-beside").assertDoesNotExist()
    }

    /** The title row stands at the file's 44 beside every chat width: the video is centred, so no band asks for another top. */
    @Test
    fun theTitleRowStandsAt44BesideEveryChat() {
        val width = mutableIntStateOf(384)
        compose.setContent { XtraTvTheme { Controls(watchedStream, "luna", emptyList(), null, Panel.None, ControlsLayout.Beside, ChatSide.Right, chatWidth = width.intValue, onOpen = {}) } }
        for (chat in listOf(384, 480, 576)) {
            compose.runOnIdle { width.intValue = chat }
            compose.waitForIdle()
            assertEquals("width $chat", 44.px.value, compose.onNodeWithTag("live-badge").getUnclippedBoundsInRoot().top.value, 0.51f)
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

    /** Mockup "Player — live bar: Live": centred at y 956, where the bar always is beside the chat (the video may end past its top, on the scrim). */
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

    private fun showWithHeart(follow: FollowState, layout: ControlsLayout = ControlsLayout.Beside) = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme {
            Controls(watchedStream, "luna", emptyList(), null, Panel.None, layout, ChatSide.Right, chatWidth = 480, onOpen = {}, follow = follow)
        }
    }

    private fun heartFollowsInfo(layout: ControlsLayout) {
        showWithHeart(FollowState.Shown("42", followed = false), layout)
        compose.waitForIdle()
        val info = compose.onNodeWithContentDescription("Info").getUnclippedBoundsInRoot()
        val heart = compose.onNodeWithContentDescription("Follow").getUnclippedBoundsInRoot()
        assertTrue("$layout: heart after Info: ${info.right} of ${heart.left}", heart.left > info.right)
        compose.onNodeWithContentDescription("Info").requestFocus()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Follow").assertIsFocused()
    }

    /** Mockup "Player — Follow focused": the round heart ends the controls, right of Info, one Right away. */
    @Test
    fun theHeartFollowsInfo() = heartFollowsInfo(ControlsLayout.Beside)

    @Test
    fun theHeartFollowsInfoOverTheChat() = heartFollowsInfo(ControlsLayout.OverWithChat)

    @Test
    fun theHeartFollowsInfoWithoutTheChat() = heartFollowsInfo(ControlsLayout.Full)

    /** Review Focus 3. */
    @Test
    fun noHeartWhenHidden() {
        showWithHeart(FollowState.Hidden)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Follow").assertDoesNotExist()
        compose.onNodeWithContentDescription("Following").assertDoesNotExist()
        compose.onNodeWithContentDescription("Try again").assertDoesNotExist()
    }

    /** Beside the chat the buttons start 8 px under the bar (980) and end by 1068; over the video, live, their top is 972. 1 px = 0.5 dp here. */
    @Test
    fun theButtonsStandClearOfTheBar() {
        show()
        compose.waitForIdle()
        for (description in listOf("Chat", "Info")) {
            val button = compose.onNodeWithContentDescription(description).getUnclippedBoundsInRoot()
            assertTrue("$description top ${button.top}", button.top.value >= (980 + 8) / 2f - 0.01f)
            assertTrue("$description bottom ${button.bottom}", button.bottom.value <= 1068 / 2f + 0.01f)
        }
    }

    private fun overTheVideo(layout: ControlsLayout) {
        compose.setContent {
            XtraTvTheme {
                Controls(watchedStream, "luna", emptyList(), null, Panel.None, layout, ChatSide.Right, chatWidth = 480, onOpen = {})
            }
        }
        compose.waitForIdle()
        assertEquals("$layout", 972 / 2f, compose.onNodeWithContentDescription("Info").getUnclippedBoundsInRoot().top.value, 0.51f)
    }

    @Test
    fun theButtonsOverTheVideoStartAt972() = overTheVideo(ControlsLayout.Full)

    @Test
    fun theButtonsOverTheVideoAndTheChatStartAt972() = overTheVideo(ControlsLayout.OverWithChat)
}
