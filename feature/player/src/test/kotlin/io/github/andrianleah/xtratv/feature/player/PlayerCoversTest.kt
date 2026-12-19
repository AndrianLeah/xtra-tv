package io.github.andrianleah.xtratv.feature.player

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockups "Player — skipping an ad", "Player — the stream has ended", "Raid — stayed, the stream ended" and "Player — bonus claimed". */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PlayerCoversTest {
    @get:Rule val compose = createComposeRule()

    /** The ad wait is the one message: a 260 shape with the loading indicator, the title at 64 and the body at 28. */
    @Test
    fun skippingAnAdIsTheStateMessage() {
        compose.setContent { XtraTvTheme { SkippingAd() } }
        val shape = compose.onNodeWithTag("state-message").fetchSemanticsNode().boundsInRoot
        assertEquals(260f, shape.width, 1f)
        assertEquals(260f, shape.height, 1f)
        compose.onNodeWithText("Skipping an ad").assertExists()
        compose.onNodeWithText("Looking for an ad-free copy of the stream. Usually a few seconds.").assertExists()
    }

    /** The end of a stream is the one message too, whoever's it is: 260, then the title 48 below. */
    @Test
    fun theEndIsTheStateMessageAt260() {
        compose.setContent { XtraTvTheme { Ended("Luna is offline", "The stream has ended.", {}, login = "luna") } }
        val shape = compose.onNodeWithTag("state-message").fetchSemanticsNode().boundsInRoot
        assertEquals(260f, shape.width, 1f)
        val title = compose.onNodeWithText("Luna is offline").fetchSemanticsNode().boundsInRoot
        assertEquals(48f, title.top - shape.bottom, 2f)
    }

    /** The burst is 160, the pill 92 high, as the design file's PointsClaimed. */
    @Test
    fun thePointsBurstIs160AndThePillIs92() {
        compose.setContent { XtraTvTheme { PointsClaimed(50, androidx.compose.ui.Modifier) } }
        compose.waitForIdle()
        val burst = compose.onNodeWithTag("points-burst", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val pill = compose.onNodeWithTag("points-pill", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(160f, burst.height, 1f)
        assertEquals(92f, pill.height, 1f)
    }

    private val zapped = mutableListOf<ZapDirection>()
    private var raidedPresses = 0
    private val zap = ZapArrowsState(ZapEntry("anna", "anna", null), ZapEntry("pixelpasta", "pixelpasta", null, "Just Chatting", 1_900)) { zapped += it }

    private fun showEnded(raided: ZapEntry?, zap: ZapArrowsState = this.zap) {
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                Ended("lunaplays is offline", "The stream has ended. Keep watching:", {}, zap, login = "lunaplays", raided = raided, onRaided = { raidedPresses++ })
            }
        }
        compose.waitForIdle()
    }

    /** The raid went to the list's next stream: it shows once, as the raid, and Next makes room. */
    @Test
    fun aRaidToTheNextStreamShowsItOnce() {
        val driftwave = ZapEntry("driftwave", "driftwave", null, "Forza Horizon 5", 1_100)
        showEnded(driftwave, ZapArrowsState(ZapEntry("anna", "anna", null), driftwave) { zapped += it })
        compose.onAllNodesWithText("driftwave").assertCountEquals(1)
        compose.onNodeWithContentDescription("Next stream: driftwave").assertDoesNotExist()
        compose.onNodeWithText("driftwave").assertIsFocused()
    }

    /** After Stay here: the raid's channel first and focused, then the next stream of the list; the previous one makes room. */
    @Test
    fun theEndScreenPutsTheRaidFirstAndFocused() {
        showEnded(ZapEntry("driftwave", "driftwave", null, "Forza Horizon 5", 1_100))
        compose.onNodeWithText("The stream has ended. Its raid went to driftwave:").assertExists()
        compose.onNodeWithText("The stream has ended. Keep watching:").assertDoesNotExist()
        compose.onNodeWithText("Raid · Forza Horizon 5 · 1.1K").assertExists()
        compose.onNodeWithText("driftwave").assertIsFocused()
        compose.onNodeWithContentDescription("Previous stream: anna").assertDoesNotExist()
        val raided = compose.onNodeWithText("driftwave").fetchSemanticsNode().boundsInRoot
        val next = compose.onNodeWithContentDescription("Next stream: pixelpasta").fetchSemanticsNode().boundsInRoot
        assertTrue("the raid first: $raided, $next", raided.right < next.left)
        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals(1, raidedPresses)
        assertEquals(emptyList<ZapDirection>(), zapped)
    }

    @Test
    fun withoutARaidTheEndScreenIsTodays() {
        showEnded(raided = null)
        compose.onNodeWithText("The stream has ended. Keep watching:").assertExists()
        compose.onNodeWithContentDescription("Previous stream: anna").assertExists()
        compose.onNodeWithContentDescription("Next stream: pixelpasta").assertIsFocused()
        compose.onNodeWithText("Raid", substring = true).assertDoesNotExist()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals(listOf(ZapDirection.Next), zapped)
        assertEquals(0, raidedPresses)
    }
}
