package io.github.andrianleah.xtratv.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import androidx.compose.ui.test.assertCountEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockups "Player — arrows with the controls" and "Player — stream ended, arrows". */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ZapArrowsTest {
    @get:Rule val compose = createComposeRule()

    private val zaps = mutableListOf<ZapDirection>()
    private val anna = ZapEntry("anna", "Anna", null)
    private val zoe = ZapEntry("zoe", "Zoe", null)

    @Composable
    private fun Keys(content: @Composable () -> Unit) {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme { content() }
    }

    private fun controls(previous: ZapEntry?, next: ZapEntry?, layout: ControlsLayout = ControlsLayout.Beside) = compose.setContent {
        Keys {
            Controls(
                watchedStream, "luna", emptyList(), null, Panel.None, layout, ChatSide.Right, chatWidth = 480, onOpen = {},
                zap = ZapArrowsState(previous, next) { zaps += it },
            )
        }
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun bothArrowsShowTheirStreams() {
        controls(anna, zoe)
        compose.onNodeWithText("Anna", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Zoe", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Previous stream: Anna").assertExists()
        compose.onNodeWithContentDescription("Next stream: Zoe").assertExists()
    }

    @Test
    fun onlyTheArrowsThatLeadSomewhere() {
        controls(anna, null)
        compose.onNodeWithContentDescription("Previous stream: Anna").assertExists()
        compose.onNodeWithContentDescription("Next stream", substring = true).assertDoesNotExist()
    }

    /** The controls open on the Chat button; Up leads to the arrows, Left and Right between them, Down back. */
    @Test
    fun okOnAnArrowZaps() {
        controls(anna, zoe)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Chat").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithContentDescription("Next stream: Zoe").assertIsFocused()
        press(Key.DirectionCenter)
        press(Key.DirectionLeft)
        compose.onNodeWithContentDescription("Previous stream: Anna").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf(ZapDirection.Next, ZapDirection.Previous), zaps)
        press(Key.DirectionDown)
        compose.onNodeWithContentDescription("Chat").assertIsFocused()
    }

    @Test
    fun aLonePreviousArrowIsReachedToo() {
        controls(anna, null, ControlsLayout.Full)
        compose.waitForIdle()
        press(Key.DirectionUp)
        compose.onNodeWithContentDescription("Previous stream: Anna").assertIsFocused()
    }

    /** Going on to the next stream is the main choice; Back is below. */
    @Test
    fun theEndedScreenOffersTheNextStreamFirst() {
        var left = 0
        compose.setContent { Keys { Ended("Luna is offline", "The stream has ended.", { left++ }, ZapArrowsState(anna, zoe) { zaps += it }, login = "luna") } }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Next stream: Zoe").assertIsFocused()
        press(Key.DirectionLeft)
        compose.onNodeWithContentDescription("Previous stream: Anna").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf(ZapDirection.Previous), zaps)
        press(Key.DirectionDown)
        compose.onNodeWithText("Back").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(1, left)
    }

    @Test
    fun theEndedScreenWithNoNeighbourGoesBack() {
        compose.setContent { Keys { Ended("Luna is offline", "The stream has ended.", {}, login = "luna") } }
        compose.waitForIdle()
        compose.onNodeWithText("Back").assertIsFocused()
    }

    /** The neighbours say what they stream and to how many, as the cards say viewers (1.2K): "category · viewers". */
    @Test
    fun neighboursShowCategoryAndViewers() {
        val chatting = ZapEntry("zoe", "Zoe", null, category = "Just Chatting", viewers = 1_234)
        compose.setContent { Keys { Ended("Luna is offline", "The stream has ended.", {}, ZapArrowsState(anna, chatting), login = "luna") } }
        compose.onNodeWithText("Just Chatting · 1.2K viewers", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Zoe", useUnmergedTree = true).assertExists()
        // Anna has neither: her card has no second line.
        compose.onAllNodesWithText("viewers", substring = true, useUnmergedTree = true).assertCountEquals(1)
    }

    /** The neighbour is 420 x 132, the picture 88, as the design file draws it; the name is a title and the line under it a small body. */
    @Test
    fun aNeighbourIsTheDesignsCard() {
        val chatting = ZapEntry("zoe", "Zoe", null, category = "Just Chatting", viewers = 1_234)
        compose.setContent { Keys { Ended("Luna is offline", "The stream has ended.", {}, ZapArrowsState(null, chatting), login = "luna") } }
        val card = compose.onNodeWithContentDescription("Next stream: Zoe").fetchSemanticsNode().boundsInRoot
        assertEquals(420f, card.width, 1f)
        assertEquals(132f, card.height, 1f)
        val name = compose.onNodeWithText("Zoe", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val meta = compose.onNodeWithText("Just Chatting · 1.2K viewers", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(name.left, meta.left, 1f)
        assertTrue("the second line is under the name", meta.top >= name.bottom - 1f)
    }

    /** The arrows are 88 high with a 64 picture and a 30 chevron (the design file's ZapArrow). */
    @Test
    fun anArrowIs88High() {
        controls(anna, zoe)
        val arrow = compose.onNodeWithContentDescription("Next stream: Zoe").fetchSemanticsNode().boundsInRoot
        assertEquals(88f, arrow.height, 1f)
    }

    /** Pair 34/36, chat hidden: the left arrow starts at 104 from the edge (the file draws 106), the right one ends 100 from it. */
    @Test
    fun theArrowsStandAtTheFilesMarginsWithTheChatHidden() {
        controls(anna, zoe, ControlsLayout.Full)
        compose.waitForIdle()
        val previous = compose.onNodeWithContentDescription("Previous stream: Anna").fetchSemanticsNode().boundsInRoot
        val next = compose.onNodeWithContentDescription("Next stream: Zoe").fetchSemanticsNode().boundsInRoot
        assertEquals(104f, previous.left, 1f)
        assertEquals(1920f - 100f, next.right, 1f)
    }

    @Test
    @Config(qualifiers = "it-w960dp-h540dp-xhdpi")
    fun italianCopy() {
        controls(anna, zoe)
        compose.onNodeWithContentDescription("Diretta precedente: Anna").assertExists()
        compose.onNodeWithContentDescription("Diretta successiva: Zoe").assertExists()
    }
}
