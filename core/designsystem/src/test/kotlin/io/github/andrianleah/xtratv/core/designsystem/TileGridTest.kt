package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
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

/** Search's Show all channels: channel tiles seven a row that keep loading, as the other grids do. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TileGridTest {
    @get:Rule val compose = createComposeRule()
    private var asks = 0
    private var retries = 0

    /** c1 … c14: two rows of seven; c8 starts the last row. */
    private val channels = (1..14).map { "c$it" }

    private fun show(more: More = More.Idle) = compose.setContent {
        TvKeys {
            XtraTvTheme {
                TileGrid(
                    channels, key = { it }, focusKey = null, takeFocus = true, top = 0.px,
                    more = more, onMore = { asks++ }, moreFailed = "Couldn't load more channels", onRetryMore = { retries++ },
                ) { channel, modifier ->
                    ChannelTile(channel, null, null, channel, "Offline", live = false, onClick = {}, modifier = modifier)
                }
            }
        }
    }

    /** Seven a row, `grid-column` apart: Down from the first reaches the eighth, the last row, which asks for more. */
    @Test
    fun tileGridAsksForMoreAtItsLastRow() {
        show()
        compose.onNodeWithTag("c1").assertIsFocused()
        compose.press(Key.DirectionRight, times = 6)
        compose.onNodeWithTag("c7").assertIsFocused()
        assertEquals("the first row asks for nothing", 0, asks)
        val first = compose.onNodeWithTag("c1").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithTag("c2").getUnclippedBoundsInRoot()
        assertEquals("the page margin", 116.px.value, first.left.value, 0.5f)
        assertEquals("seven share the page, `grid-column` apart", ((1920.px - 116.px * 2 + 32.px) / 7).value, (second.left - first.left).value, 0.5f)
        compose.press(Key.DirectionLeft, times = 6)
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("c8").assertIsFocused()
        assertEquals(1, asks)
        val below = compose.onNodeWithTag("c8").getUnclippedBoundsInRoot()
        assertEquals("rows `grid-row` apart", 28.px.value, (below.top - first.bottom).value, 0.5f)
    }

    @Test
    fun tileGridShowsTheFailedRow() {
        show(More.Failed)
        compose.onNodeWithText("Couldn't load more channels").assertExists()
        compose.assertFailedRowUnder("c8")
        compose.press(Key.DirectionDown, times = 2)
        compose.onNodeWithTag("more-retry").assertIsFocused()
        compose.press(Key.DirectionCenter)
        assertEquals(1, retries)
        assertEquals(0, asks)
    }

    /** The next page loading: a row of tile skeletons that never take the focus. */
    @Test
    fun tileGridShowsPlaceholdersWhileLoading() {
        show(More.Loading)
        compose.onAllNodesWithTag("more-placeholder").assertCountEquals(7)
        (0 until 7).forEach { compose.onAllNodesWithTag("more-placeholder")[it].assert(notFocusable) }
        compose.press(Key.DirectionDown, times = 2)
        compose.onNodeWithTag("c8").assertIsFocused()
    }

    /** Before the first page: two rows of tile skeletons where the tiles go, from [top], that never take the focus. */
    @Test
    fun tileGridSkeletonStandsWhereTheTilesGo() {
        compose.setContent { TvKeys { XtraTvTheme { TileGridSkeleton(top = 40.px) } } }
        val placeholders = compose.onAllNodesWithTag("grid-placeholder")
        placeholders.assertCountEquals(14)
        (0 until 14).forEach { placeholders[it].assert(notFocusable) }
        val first = placeholders[0].getUnclippedBoundsInRoot()
        assertEquals("the page margin", 116.px.value, first.left.value, 0.5f)
        assertEquals("the first row at top", 40.px.value, first.top.value, 0.5f)
        assertEquals("seven a row", first.top.value, placeholders[6].getUnclippedBoundsInRoot().top.value, 0.5f)
        assertEquals("the eighth starts the next row", first.left.value, placeholders[7].getUnclippedBoundsInRoot().left.value, 0.5f)
    }
}
