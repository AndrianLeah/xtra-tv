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
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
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

/**
 * Search's Show all channels: channel tiles seven a row that keep loading, as the other grids do; also Following's packed
 * tiles, their `grid-top` room and their reset key.
 */
@RunWith(RobolectricTestRunner::class)
class TileGridTest {
    @get:Rule val compose = createComposeRule()
    private var asks = 0
    private var retries = 0

    /** c1 … c14: two rows of seven; c8 starts the last row. */
    private val channels = (1..14).map { "c$it" }

    private fun show(more: More = More.Idle) = compose.setContent {
        TvMode {
            XtraTvTheme {
                TileGrid(
                    channels, key = { it }, focusKey = null, takeFocus = true, top = 0.px,
                    more = more, onMore = { asks++ }, moreFailed = "Couldn't load more channels", onRetryMore = { retries++ },
                ) { channel, modifier -> Tile(channel, modifier) }
            }
        }
    }

    @Composable
    private fun Tile(channel: String, modifier: Modifier) = ChannelTile(channel, null, null, channel, "Offline", live = false, onClick = {}, modifier = modifier)

    /** c0 … c39: six rows of seven, c30 in the fifth, well under the screen's first rows. */
    private val many = (0 until 40).map { "c$it" }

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
        compose.setContent { TvMode { XtraTvTheme { TileGridSkeleton(top = 40.px) } } }
        val placeholders = compose.onAllNodesWithTag("grid-placeholder")
        placeholders.assertCountEquals(14)
        (0 until 14).forEach { placeholders[it].assert(notFocusable) }
        val first = placeholders[0].getUnclippedBoundsInRoot()
        assertEquals("the page margin", 116.px.value, first.left.value, 0.5f)
        assertEquals("the first row at top", 40.px.value, first.top.value, 0.5f)
        assertEquals("seven a row", first.top.value, placeholders[6].getUnclippedBoundsInRoot().top.value, 0.5f)
        assertEquals("the eighth starts the next row", first.left.value, placeholders[7].getUnclippedBoundsInRoot().left.value, 0.5f)
    }

    /** Following's Channels: packed, each cell a tile's own `result` width, `grid-column` apart from the left (Show all spreads seven across the row). */
    @Test
    fun packedTilesStandGridColumnApart() {
        compose.setContent {
            TvMode { XtraTvTheme { TileGrid(channels, key = { it }, focusKey = null, takeFocus = true, top = 0.px, packed = true) { channel, modifier -> Tile(channel, modifier) } } }
        }
        compose.waitForIdle()
        val first = compose.onNodeWithTag("c1").getUnclippedBoundsInRoot()
        assertEquals("the page margin", 116.px.value, first.left.value, 0.5f)
        assertEquals("`result` and `grid-column` apart", (210.px + 32.px).value, (compose.onNodeWithTag("c2").getUnclippedBoundsInRoot().left - first.left).value, 0.5f)
        assertEquals("still seven a row", first.top.value, compose.onNodeWithTag("c7").getUnclippedBoundsInRoot().top.value, 0.5f)
        assertEquals("the eighth starts the next row", first.left.value, compose.onNodeWithTag("c8").getUnclippedBoundsInRoot().left.value, 0.5f)
    }

    /** Its skeleton draws the same packed cells. */
    @Test
    fun aPackedSkeletonStandsWhereThePackedTilesGo() {
        compose.setContent { TvMode { XtraTvTheme { TileGridSkeleton(top = 0.px, packed = true) } } }
        val placeholders = compose.onAllNodesWithTag("grid-placeholder")
        placeholders.assertCountEquals(14)
        val first = placeholders[0].getUnclippedBoundsInRoot()
        assertEquals("`result` and `grid-column` apart", (210.px + 32.px).value, (placeholders[1].getUnclippedBoundsInRoot().left - first.left).value, 0.5f)
        assertEquals("the eighth starts the next row", first.left.value, placeholders[7].getUnclippedBoundsInRoot().left.value, 0.5f)
    }

    /** Following's Channels keep `grid-top` of room above their first row, as the stream grids do: the grid starts that much higher. */
    @Test
    fun withRoomTheGridStartsGridTopAboveItsFirstRow() {
        compose.setContent {
            TvMode { XtraTvTheme { TileGrid(channels, key = { it }, focusKey = null, takeFocus = true, top = 100.px, topRoom = true) { channel, modifier -> Tile(channel, modifier) } } }
        }
        compose.waitForIdle()
        assertEquals("the first row at top", 100.px.value, compose.onNodeWithTag("c1").getUnclippedBoundsInRoot().top.value, 0.5f)
        assertEquals("the grid `grid-top` above it", 60.px.value, compose.onNodeWithTag("tile-grid").getUnclippedBoundsInRoot().top.value, 0.5f)
    }

    /** Following's Channels in a new order: the grid shows its first tile again, and leaves the focus where it is. */
    @Test
    fun aNewResetKeyShowsTheFirstTile() {
        var order by mutableStateOf("last live")
        compose.setContent {
            TvMode { XtraTvTheme { TileGrid(many, key = { it }, focusKey = null, takeFocus = true, top = 0.px, resetKey = order) { channel, modifier -> Tile(channel, modifier) } } }
        }
        compose.press(Key.DirectionDown, times = 4)
        compose.press(Key.DirectionRight, times = 2)
        compose.onNodeWithTag("c30").assertIsFocused()
        assertFalse("the grid has moved down to c30", compose.shows("c0"))

        compose.runOnIdle { order = "name" }
        compose.waitForIdle()

        compose.onNodeWithTag("c0").assertIsDisplayed().assertIsNotFocused()
    }

    /** The new order brings its list with it: the grid shows its first tile all the same, not the one with the focus. */
    @Test
    fun aNewResetKeyWithItsListShowsTheFirstTile() {
        var shown by mutableStateOf("last live" to many)
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    TileGrid(shown.second, key = { it }, focusKey = "c30", takeFocus = true, top = 0.px, resetKey = shown.first) { channel, modifier -> Tile(channel, modifier) }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("c30").assertIsFocused()

        compose.runOnIdle { shown = "name" to listOf("c39") + (many - "c39") }
        compose.waitForIdle()

        compose.onNodeWithTag("c39").assertIsDisplayed().assertIsNotFocused()
    }

    /** A list that comes while the focus is outside the grid shows from its first tile, and the focus stays outside. */
    @Test
    fun aReloadWithNothingFocusedShowsTheFirstTile() {
        reloadWithTheFocusOutside(resetKey = Unit)
        compose.onNodeWithTag("new").assertIsDisplayed()
        compose.onNodeWithTag("outside").assertIsFocused()
    }

    /** Without a reset key (every grid but Following's) a later list leaves the grid where it was, as it always has. */
    @Test
    fun aReloadWithoutAResetKeyLeavesTheGridWhereItWas() {
        reloadWithTheFocusOutside(resetKey = null)
        assertFalse("the grid stays down by c30", compose.shows("new"))
        compose.onNodeWithTag("c30").assertIsDisplayed()
    }

    /** The grid down to c30, the focus then on a button outside it, and the list replaced by one with a new first tile. */
    private fun reloadWithTheFocusOutside(resetKey: Any?) {
        var tiles by mutableStateOf(many)
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    Box(Modifier.fillMaxSize()) {
                        TileGrid(tiles, key = { it }, focusKey = "c30", takeFocus = true, top = 120.px, resetKey = resetKey) { channel, modifier -> Tile(channel, modifier) }
                        PillButton("Outside", {}, Modifier.testTag("outside"))
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("c30").assertIsFocused()
        compose.onNodeWithTag("outside").requestFocus()
        compose.onNodeWithTag("outside").assertIsFocused()
        assertFalse("the grid is down by c30", compose.shows("c0"))

        compose.runOnIdle { tiles = listOf("new") + many }
        compose.waitForIdle()
    }
}
