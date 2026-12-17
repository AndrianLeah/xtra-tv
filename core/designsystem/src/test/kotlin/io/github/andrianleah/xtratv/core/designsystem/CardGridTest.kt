package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.model.More
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A channel's or a category's videos and clips: video cards in four columns that keep loading. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class CardGridTest {
    @get:Rule val compose = createComposeRule()
    private var asks = 0
    private var retries = 0

    /** v1 … v8: two rows of four; v5 starts the last row. */
    private val videos = (1..8).map { "v$it" }

    private fun show(more: More = More.Idle, takeFocus: Boolean = true, focusKey: String? = null) = compose.setContent {
        TvKeys {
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
            TvKeys { XtraTvTheme { CardGrid(videos, key = { it }, focusKey = "v6", takeFocus = take, top = 0.px) { video, modifier -> Card(video, modifier) } } }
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
}
