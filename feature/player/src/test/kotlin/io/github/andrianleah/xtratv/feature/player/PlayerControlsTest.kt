package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.player.Quality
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
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.shared.Panel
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

    private fun showOn(side: ChatSide, chatWidth: Int, stream: LiveStream = watchedStream) = compose.setContent {
        XtraTvTheme {
            Controls(stream, "luna", emptyList(), null, Panel.None, ControlsLayout.Beside, side, chatWidth = chatWidth, onOpen = {})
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

    private fun showWithHeart(follow: FollowState, layout: ControlsLayout = ControlsLayout.Beside, stream: LiveStream = watchedStream, chatWidth: Int = 480) = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme {
            Controls(stream, "luna", emptyList(), null, Panel.None, layout, ChatSide.Right, chatWidth = chatWidth, onOpen = {}, follow = follow)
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

    /** Beside the narrow chat the live buttons and the heart leave "Luna" room: the block stays in the band under the bar (988 on). */
    @Test
    @Config(qualifiers = "it-w960dp-h540dp-xhdpi")
    fun aLiveStreamKeepsTheChannelBelowBesideTheNarrowChat() {
        showWithHeart(FollowState.Shown("42", followed = false), chatWidth = 384)
        compose.waitForIdle()
        val name = compose.onNodeWithText("Luna").getUnclippedBoundsInRoot()
        assertTrue("the name starts at ${name.top}", name.top.value >= 988 / 2f - 0.01f)
    }

    /**
     * Live, the details line holds the uptime, which ticks every second: it never asks for width, or the block would
     * jump by itself near the threshold. A short name with a details line far too long stays below, the line cut.
     */
    @Test
    fun aLongLiveDetailsLineKeepsTheBlockBelow() {
        showOn(ChatSide.Right, 576, watchedStream.copy(displayName = "Luna", category = "Just Chatting and ".repeat(8)))
        compose.waitForIdle()
        val name = compose.onNodeWithText("Luna").getUnclippedBoundsInRoot()
        assertTrue("the name starts at ${name.top}", name.top.value >= 988 / 2f - 0.01f)
    }

    /** Under the bar the channel's block is centred on the buttons' row (988 to 1068), its picture 88 high though the row is 80. */
    @Test
    fun theBlockIsCentredOnTheButtons() {
        show()
        compose.waitForIdle()
        val block = compose.onNodeWithTag("channel-block").getUnclippedBoundsInRoot()
        val chat = compose.onNodeWithContentDescription("Chat").getUnclippedBoundsInRoot()
        assertEquals(88 / 2f, block.bottom.value - block.top.value, 0.01f)
        assertEquals((chat.top.value + chat.bottom.value) / 2, (block.top.value + block.bottom.value) / 2, 0.51f)
    }

    /** With the chat on the left the video starts at 576: the moved block keeps the x it has under the bar, 48 into the video. */
    @Test
    fun theMovedBlockFollowsTheVideoWithTheChatOnTheLeft() {
        showOn(ChatSide.Left, 576, watchedStream.copy(displayName = widestName))
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        assertEquals((576 + 48) / 2f, compose.onNodeWithTag("channel-block").getUnclippedBoundsInRoot().left.value, 0.51f)
        val first = compose.onNodeWithContentDescription("Chat").getUnclippedBoundsInRoot()
        val last = compose.onNodeWithContentDescription("Info").getUnclippedBoundsInRoot()
        assertEquals("the buttons' centre is the video's", (576 + 1920) / 4f, (first.left.value + last.right.value) / 2, 0.51f)
    }

    /**
     * Beside the narrow chat the video starts at 108, too high for the block and the title row (88 + 12 + the row) to be
     * centred in the band above it: they start at the 16 px floor, on the video's top, the title row 12 under the block.
     */
    @Test
    fun theMovedStackStartsSixteenFromTheTopBesideTheNarrowChat() {
        showOn(ChatSide.Right, 384, watchedStream.copy(displayName = widestName))
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        assertEquals(16 / 2f, compose.onNodeWithTag("channel-block").getUnclippedBoundsInRoot().top.value, 0.51f)
        assertEquals((16 + 88 + 12) / 2f, compose.onNodeWithTag("title-row").getUnclippedBoundsInRoot().top.value, 0.51f)
    }

    /** The moved title row (to 154) lies on the video from 108: the scrim starts at the video's top, as wide as it. */
    @Test
    fun aScrimLiesAtTheVideosTopUnderTheMovedTitleRowBesideTheNarrowChat() {
        showOn(ChatSide.Right, 384, watchedStream.copy(displayName = widestName))
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        val scrim = compose.onNodeWithTag("scrim-top").getUnclippedBoundsInRoot()
        assertEquals(listOf(0f, 108 / 2f, 1536 / 2f, (108 + 260) / 2f), listOf(scrim.left.value, scrim.top.value, scrim.right.value, scrim.bottom.value))
    }

    @Test
    fun noTopScrimWhereTheTitleRowEndsAboveTheVideoOrTheBlockStaysBelow() {
        showOn(ChatSide.Right, 576, watchedStream.copy(displayName = widestName))
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        compose.assertTheTopScrimIsNotShown()
    }

    @Test
    fun noTopScrimWhenTheBlockStaysBelow() {
        showOn(ChatSide.Right, 384)
        compose.waitForIdle()
        compose.assertTheTopScrimIsNotShown()
    }

    /** Moving the block only places it elsewhere: when the controls open the focus is on Chat, as ever. */
    @Test
    @Config(qualifiers = "de-w960dp-h540dp-xhdpi")
    fun theFocusStartsOnChatWhenTheBlockMoves() {
        showWithHeart(FollowState.Shown("42", followed = false), stream = watchedStream.copy(displayName = widestName), chatWidth = 576)
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        compose.onNodeWithContentDescription("Chat").assertIsFocused()
    }

    /** A new source (Back to live, a rewind, a recovery) has no tracks yet, and the choice made before stays: its name shows, and nothing crashes. */
    @Test
    fun aChosenQualityKeepsItsNameWhileNoneIsKnown() {
        compose.setContent {
            XtraTvTheme {
                Controls(watchedStream, "luna", emptyList(), Quality(720, 60f), Panel.None, ControlsLayout.Beside, ChatSide.Right, chatWidth = 480, onOpen = {})
            }
        }
        compose.onNodeWithText("720p60").assertExists()
    }

    /** A recording may lack the chosen quality: the button never names another one. */
    @Test
    fun aChosenQualityTheStreamLacksKeepsItsName() {
        compose.setContent {
            XtraTvTheme {
                Controls(watchedStream, "luna", listOf(Quality(1080, 60f), Quality(480, 30f)), Quality(720, 60f), Panel.None, ControlsLayout.Beside, ChatSide.Right, chatWidth = 480, onOpen = {})
            }
        }
        compose.onNodeWithText("720p60").assertExists()
        compose.onNodeWithText("1080p60").assertDoesNotExist()
    }
}
