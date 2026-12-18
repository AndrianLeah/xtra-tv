package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockups "Browse — Live, the next channels loading below" and "… didn't load, Try again focused": a grid that keeps loading. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class StreamGridTest {
    @get:Rule val compose = createComposeRule()
    private var asks = 0
    private var retries = 0

    /** s1 … s8: two rows of four; s5 starts the last row. */
    private val streams = (1..8).map { LiveStream("$it", "s$it", "S$it", null, "title", "Art", 1_000, null, null) }

    private fun show(more: More = More.Idle, takeFocus: Boolean = true, failed: String = "Couldn't load more channels") = compose.setContent {
        TvKeys {
            XtraTvTheme {
                StreamGrid(streams, null, takeFocus = takeFocus, more = more, onMore = { asks++ }, moreFailed = failed, onRetryMore = { retries++ }) {}
            }
        }
    }

    @Test
    fun focusOnTheLastRowAsksForMore() {
        show()
        compose.press(Key.DirectionRight, times = 2)
        compose.onNodeWithTag("card-s3").assertIsFocused()
        assertEquals("the first row asks nothing", 0, asks)

        compose.press(Key.DirectionLeft, times = 2)
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("card-s5").assertIsFocused()
        assertEquals(1, asks)
        // The cards recompose every second (their uptime): that asks nothing more.
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        assertEquals(1, asks)
    }

    @Test
    fun loadingShowsPlaceholders() {
        show(More.Loading)
        compose.onAllNodesWithTag("more-placeholder").assertCountEquals(4)
        compose.onAllNodesWithTag("more-placeholder").fetchSemanticsNodes().indices.forEach {
            compose.onAllNodesWithTag("more-placeholder")[it].assert(notFocusable)
        }
        compose.press(Key.DirectionDown, times = 2)
        compose.onNodeWithTag("card-s5").assertIsFocused()
    }

    @Test
    fun aFailureOffersTryAgain() {
        show(More.Failed)
        compose.onNodeWithText("Couldn't load more channels").assertExists()
        compose.onNodeWithTag("more-failed").assertExists()
        compose.press(Key.DirectionRight)
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("card-s6").assertIsFocused()
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("more-retry").assertIsFocused()
        assertEquals("a failed list asks only through Try again", 0, asks)

        compose.press(Key.DirectionCenter)
        assertEquals(1, retries)
        compose.onNodeWithTag("card-s6").assertIsFocused()
    }

    /** Pressing Try again shows the placeholders, which take the button away: the focus goes back to the card it came from. */
    @Test
    fun tryAgainGivesTheFocusBack() {
        var more by mutableStateOf(More.Failed)
        compose.setContent {
            TvKeys { XtraTvTheme { StreamGrid(streams, null, more = more, onRetryMore = { more = More.Loading }) {} } }
        }
        compose.press(Key.DirectionDown)
        compose.press(Key.DirectionRight, times = 2)
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("more-retry").assertIsFocused()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithTag("more-retry").assertDoesNotExist()
        compose.onAllNodesWithTag("more-placeholder").assertCountEquals(4)
        compose.onNodeWithTag("card-s7").assertIsFocused()
    }

    /** A next page made only of streams already there leaves the focus on the last row: it asks again. */
    @Test
    fun stillOnTheLastRowAsksAgain() {
        var more by mutableStateOf(More.Idle)
        compose.setContent {
            TvKeys { XtraTvTheme { StreamGrid(streams, null, more = more, onMore = { asks++; more = More.Loading }) {} } }
        }
        compose.press(Key.DirectionDown)
        assertEquals(1, asks)
        compose.runOnIdle { more = More.Idle }
        compose.waitForIdle()
        assertEquals(2, asks)
    }

    @Test
    fun theEndShowsNothingMore() {
        show(More.End)
        compose.onAllNodesWithTag("more-placeholder").assertCountEquals(0)
        compose.onNodeWithTag("more-failed").assertDoesNotExist()
        compose.onNodeWithTag("more-retry").assertDoesNotExist()
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("card-s5").assertIsFocused()
        assertEquals("the end asks nothing", 0, asks)
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("card-s5").assertIsFocused()
    }

    @Test
    fun noFocusWhenNotTaking() {
        show(takeFocus = false)
        compose.onAllNodes(isFocused()).assertCountEquals(0)
        assertEquals(0, asks)
    }

    /** Asked later (the panel over it closed and a tab was pressed), the grid takes the focus: the first card. */
    @Test
    fun takingFocusLaterFocusesTheFirstCard() {
        var take by mutableStateOf(false)
        compose.setContent { TvKeys { XtraTvTheme { StreamGrid(streams, null, takeFocus = take) {} } } }
        compose.waitForIdle()
        compose.onAllNodes(isFocused()).assertCountEquals(0)
        compose.runOnIdle { take = true }
        compose.waitForIdle()
        compose.onNodeWithTag("card-s1").assertIsFocused()
    }

    /** Mockup "Browse — Live, the next channels didn't load": the message 60 under the cards, Try again 24 under it. */
    @Test
    fun theFailedRowSitsAsDrawn() {
        show(More.Failed)
        compose.assertFailedRowUnder("card-s5")
    }
}

/** The failed row as the mockup draws it: `more-top` from the last row of cards to the message, `more-button` to Try again. */
internal fun ComposeContentTestRule.assertFailedRowUnder(card: String) {
    waitForIdle()
    val cards = onNodeWithTag(card).getUnclippedBoundsInRoot()
    val text = onNodeWithTag("more-failed").getUnclippedBoundsInRoot()
    val button = onNodeWithTag("more-retry").getUnclippedBoundsInRoot()
    assertEquals("the last row to the message", 60.px.value, (text.top - cards.bottom).value, 0.5f)
    assertEquals("the message to Try again", 24.px.value, (button.top - text.bottom).value, 0.5f)
}

/** Key input from the first frame, as on a TV remote: in touch mode, cards cannot take the focus. */
@Composable
internal fun TvKeys(content: @Composable () -> Unit) {
    val inputMode = LocalInputModeManager.current
    SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
    content()
}

/** Presses [key] on the remote [times] times. */
internal fun ComposeContentTestRule.press(key: Key, times: Int = 1) {
    waitForIdle()
    repeat(times) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }
}

/** A node the focus can never land on: it has no focus state at all. */
internal val notFocusable = SemanticsMatcher.keyNotDefined(SemanticsProperties.Focused)

/** Whether [tag]'s card is on the screen: one scrolled far enough away is not even composed. */
internal fun ComposeContentTestRule.shows(tag: String): Boolean =
    onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() && onNodeWithTag(tag).isDisplayed()
