package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.testing.TvMode
import io.github.andrianleah.xtratv.core.testing.press
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A channel's or a category's videos and clips: video cards in four columns that keep loading. */
@RunWith(RobolectricTestRunner::class)
class CardGridTest {
    @get:Rule val compose = createComposeRule()
    private var asks = 0
    private var retries = 0

    /** v1 … v8: two rows of four; v5 starts the last row. */
    private val videos = (1..8).map { "v$it" }

    private fun show(more: More = More.Idle, takeFocus: Boolean = true, focusKey: String? = null) = compose.setContent {
        TvMode {
            XtraTvTheme {
                CardGrid(
                    videos, key = { it }, focusKey = focusKey, takeFocus = takeFocus, top = 0.px,
                    more = more, onMore = { asks++ }, moreFailed = "Couldn't load more videos", onRetryMore = { retries++ },
                ) { video, modifier -> Card(video, modifier) }
            }
        }
    }

    @Composable
    private fun Card(video: String, modifier: Modifier) =
        VideoCard(title = video, meta = "", previewUrl = null, duration = "1:00", age = null, watched = null, brandHex = null, onClick = {}, modifier = modifier)

    @Test
    fun focusOnTheLastRowAsksForMore() {
        show()
        compose.press(Key.DirectionRight, times = 2)
        compose.onNodeWithTag("v3").assertIsFocused()
        assertEquals(0, asks)
        compose.press(Key.DirectionLeft, times = 2)
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("v5").assertIsFocused()
        assertEquals(1, asks)
    }

    @Test
    fun loadingShowsPlaceholders() {
        show(More.Loading)
        compose.onAllNodesWithTag("more-placeholder").assertCountEquals(4)
        (0 until 4).forEach { compose.onAllNodesWithTag("more-placeholder")[it].assert(notFocusable) }
        compose.press(Key.DirectionDown, times = 2)
        compose.onNodeWithTag("v5").assertIsFocused()
    }

    @Test
    fun aFailureOffersTryAgain() {
        show(More.Failed)
        compose.onNodeWithText("Couldn't load more videos").assertExists()
        compose.assertFailedRowUnder("v5")
        compose.press(Key.DirectionDown, times = 2)
        compose.onNodeWithTag("more-retry").assertIsFocused()
        compose.press(Key.DirectionCenter)
        assertEquals(1, retries)
        assertEquals(0, asks)
    }

    @Test
    fun focusStartsOnTheKeyAsked() {
        show(More.End, focusKey = "v6")
        compose.onNodeWithTag("v6").assertIsFocused()
    }

    /** The channel's tab pressed again: the list takes the focus, on the card asked for, each time it is asked. */
    @Test
    fun takingFocusLaterMovesIntoTheGrid() {
        var take by mutableStateOf(false)
        compose.setContent {
            TvMode { XtraTvTheme { CardGrid(videos, key = { it }, focusKey = "v6", takeFocus = take, top = 0.px) { video, modifier -> Card(video, modifier) } } }
        }
        compose.waitForIdle()
        compose.onAllNodes(isFocused()).assertCountEquals(0)
        compose.runOnIdle { take = true }
        compose.waitForIdle()
        compose.onNodeWithTag("v6").assertIsFocused()

        compose.press(Key.DirectionLeft)
        compose.onNodeWithTag("v5").assertIsFocused()
        compose.runOnIdle { take = false }
        compose.waitForIdle()
        compose.onNodeWithTag("v5").assertIsFocused()
        compose.runOnIdle { take = true }
        compose.waitForIdle()
        compose.onNodeWithTag("v6").assertIsFocused()
    }

    @Test
    fun noFocusWhenNotTaking() {
        show(takeFocus = false)
        compose.onAllNodes(isFocused()).assertCountEquals(0)
    }

    /** Following's Videos: a list that comes while the focus is outside the grid shows from its first card, the focus left outside. */
    @Test
    fun aReloadWithNothingFocusedShowsTheFirstCard() {
        val many = (0 until 40).map { "v$it" }
        var cards by mutableStateOf(many)
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    Box(Modifier.fillMaxSize()) {
                        CardGrid(cards, key = { it }, focusKey = "v30", takeFocus = true, top = 120.px, resetKey = Unit) { video, modifier -> Card(video, modifier) }
                        PillButton("Outside", {}, Modifier.testTag("outside"))
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("v30").assertIsFocused()
        compose.onNodeWithTag("outside").requestFocus()
        assertFalse("the grid is down by v30", compose.shows("v0"))

        compose.runOnIdle { cards = listOf("new") + many }
        compose.waitForIdle()

        compose.onNodeWithTag("new").assertIsDisplayed()
        compose.onNodeWithTag("outside").assertIsFocused()
    }

    /** Following's Videos asked again while one of them has the focus: it stays in sight, wherever the new list puts it. */
    @Test
    fun aReloadKeepsTheFocusedCardInSight() {
        val many = (0 until 40).map { "v$it" }
        var cards by mutableStateOf(many)
        compose.setContent {
            TvMode { XtraTvTheme { CardGrid(cards, key = { it }, focusKey = "v30", takeFocus = true, top = 120.px, resetKey = Unit) { video, modifier -> Card(video, modifier) } } }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("v30").assertIsFocused()

        compose.runOnIdle { cards = listOf("v30") + (many - "v30") }
        compose.assertFocusedAndWhole("v30")
    }

    /** Before the first page: two rows of card placeholders where the cards go, from [top], that never take the focus. */
    @Test
    fun skeletonStandsWhereTheCardsGo() {
        compose.setContent { TvMode { XtraTvTheme { CardGridSkeleton(top = 40.px) } } }
        val placeholders = compose.onAllNodesWithTag("grid-placeholder")
        placeholders.assertCountEquals(8)
        (0 until 8).forEach { placeholders[it].assert(notFocusable) }
        val first = placeholders[0].getUnclippedBoundsInRoot()
        assertEquals("the page margin", 116.px.value, first.left.value, 0.5f)
        assertEquals("the first row at top", 40.px.value, first.top.value, 0.5f)
        assertEquals("a video card's height", 302.px.value, (first.bottom - first.top).value, 0.5f)
        assertEquals("four a row", first.top.value, placeholders[3].getUnclippedBoundsInRoot().top.value, 0.5f)
        assertEquals("the fifth starts the next row", first.left.value, placeholders[4].getUnclippedBoundsInRoot().left.value, 0.5f)
    }
}
