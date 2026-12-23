package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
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
import io.github.andrianleah.xtratv.core.testing.TvMode
import io.github.andrianleah.xtratv.core.testing.press
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Mockups "Browse — Live, the next channels loading below" and "… didn't load, Try again focused": a grid that keeps loading. */
@RunWith(RobolectricTestRunner::class)
class StreamGridTest {
    @get:Rule val compose = createComposeRule()
    private var asks = 0
    private var retries = 0

    /** s1 … s8: two rows of four; s5 starts the last row. */
    private val streams = (1..8).map(::stream)

    /** s1 … s40: ten rows of four; s9 starts the third. */
    private val many = (1..40).map(::stream)

    private fun stream(n: Int) = LiveStream("$n", "s$n", "S$n", null, "title", "Art", 1_000, null, null)

    /** The same streams with [login]'s now at [to], as after some minutes in a list sorted by viewers. */
    private fun List<LiveStream>.moved(login: String, to: Int): List<LiveStream> {
        val moving = single { it.login == login }
        return (this - moving).toMutableList().apply { add(to, moving) }
    }

    private fun show(more: More = More.Idle, takeFocus: Boolean = true, failed: String = "Couldn't load more channels") = compose.setContent {
        TvMode {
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
            TvMode { XtraTvTheme { StreamGrid(streams, null, more = more, onRetryMore = { more = More.Loading }) {} } }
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
            TvMode { XtraTvTheme { StreamGrid(streams, null, more = more, onMore = { asks++; more = More.Loading }) {} } }
        }
        compose.press(Key.DirectionDown)
        assertEquals(1, asks)
        compose.runOnIdle { more = More.Idle }
        compose.waitForIdle()
        assertEquals(2, asks)
    }

    /** A list asked again on return can put the focused card in its last row without the focus moving: Down needs the next page all the same. */
    @Test
    fun movedToTheLastRowAsksForMore() {
        var list by mutableStateOf(streams)
        compose.setContent { TvMode { XtraTvTheme { StreamGrid(list, null, more = More.Idle, onMore = { asks++ }) {} } } }
        compose.press(Key.DirectionRight)
        compose.onNodeWithTag("card-s2").assertIsFocused()
        assertEquals("the first row asks nothing", 0, asks)

        compose.runOnIdle { list = streams.moved("s2", to = 6) }
        compose.waitForIdle()
        compose.onNodeWithTag("card-s2").assertIsFocused()
        assertEquals(1, asks)
    }

    /**
     * Back from a stream, its card (the second of its row) has the focus and its row is the first on screen; then the list comes
     * again in a new order. The grid would follow the first card of that row, wherever it went: the focused one stays in sight.
     */
    @Test
    fun aNewOrderKeepsTheFocusedCardInSight() {
        var list by mutableStateOf(many)
        compose.setContent { TvMode { XtraTvTheme { StreamGrid(list, "s10") {} } } }
        compose.waitForIdle()
        compose.onNodeWithTag("card-s10").assertIsFocused()

        compose.runOnIdle { list = many.moved("s9", to = 20) }
        compose.assertFocusedAndWhole("card-s10")
    }

    /** The other way round: the first card of the row stays, and the focused one falls some rows, under the bottom of the screen. */
    @Test
    fun aFocusedCardThatFallsStaysInSight() {
        var list by mutableStateOf(many)
        compose.setContent { TvMode { XtraTvTheme { StreamGrid(list, "s10") {} } } }
        compose.waitForIdle()
        compose.onNodeWithTag("card-s10").assertIsFocused()

        compose.runOnIdle { list = many.moved("s10", to = 30) }
        compose.assertFocusedAndWhole("card-s10")
    }

    /** A focused card the new order leaves in sight, in another place, moves nothing: the grid stays at its first row. */
    @Test
    fun aNewOrderLeavesTheGridWhereTheFocusedCardIsInSight() {
        var list by mutableStateOf(many)
        compose.setContent { TvMode { XtraTvTheme { StreamGrid(list, "s2") {} } } }
        compose.waitForIdle()
        compose.onNodeWithTag("card-s2").assertIsFocused()
        val top = compose.onNodeWithTag("card-s1").getUnclippedBoundsInRoot().top

        compose.runOnIdle { list = many.moved("s2", to = 6) }
        compose.assertFocusedAndWhole("card-s2")
        assertEquals(top.value, compose.onNodeWithTag("card-s1").getUnclippedBoundsInRoot().top.value, 0.5f)
    }

    /** A next page that lands while the grid is still scrolling to the card just focused lets it finish: the row above stays in sight. */
    @Test
    fun aNextPageLeavesTheGridScrolling() {
        var list by mutableStateOf(many.take(16))
        compose.setContent { TvMode { XtraTvTheme { StreamGrid(list, null) {} } } }
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("card-s5").assertIsFocused()

        compose.mainClock.autoAdvance = false
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle { list = many }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.mainClock.autoAdvance = true

        compose.assertFocusedAndWhole("card-s9")
        assertTrue("the row above", compose.shows("card-s5"))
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
        compose.setContent { TvMode { XtraTvTheme { StreamGrid(streams, null, takeFocus = take) {} } } }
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

/** A node the focus can never land on: it has no focus state at all. */
internal val notFocusable = SemanticsMatcher.keyNotDefined(SemanticsProperties.Focused)

/** [card] has the focus and is on the screen from top to bottom. */
internal fun ComposeContentTestRule.assertFocusedAndWhole(card: String) {
    waitForIdle()
    onNodeWithTag(card).assertIsFocused().assertIsDisplayed()
    val bounds = onNodeWithTag(card).getUnclippedBoundsInRoot()
    val screen = onRoot().getUnclippedBoundsInRoot()
    assertTrue("$card at $bounds in $screen", bounds.top >= screen.top && bounds.bottom <= screen.bottom)
}

/** Whether [tag]'s card is on the screen: one scrolled far enough away is not even composed. */
internal fun ComposeContentTestRule.shows(tag: String): Boolean =
    onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() && onNodeWithTag(tag).isDisplayed()
