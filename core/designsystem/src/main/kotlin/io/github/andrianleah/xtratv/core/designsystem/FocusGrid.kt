package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrianleah.xtratv.core.model.More

/**
 * How a grid lays out its cards: [columns] across, [columnGap] and [rowGap] apart, in [cells] (by default the [columns]
 * share the row; [cells] must give [columns] a row, as the focus logic counts them: Following's packed tiles draw with
 * `FixedSize(result)`, which fits seven in the 1920 frame). [topRoom]: the grid keeps `grid-top` above its first row
 * for the focused card's container (streams and videos, and Following's channel tiles), so it starts `grid-top` above
 * its box; without it (categories and Search's channel tiles, whose focus container lies inside the cell) it starts at
 * the box's top.
 */
internal class GridLayout(val columns: Int, val columnGap: Dp, val rowGap: Dp, val topRoom: Boolean, val cells: GridCells = GridCells.Fixed(columns))

/** Streams: four cards across, as videos and clips, `grid-column` apart across and `grid-row` down. */
@Composable
internal fun streamLayout(): GridLayout = XtraTheme.space.let { GridLayout(4, it.gridColumn, it.gridRow, topRoom = true) }

/** Past broadcasts and clips: four cards across, as streams, `grid-column` apart across and `video-row` down. */
@Composable
internal fun cardLayout(): GridLayout = XtraTheme.space.let { GridLayout(4, it.gridColumn, it.videoRow, topRoom = true) }

/**
 * Channel tiles: seven across, as the page holds seven `result`-wide tiles `grid-column` apart, and `grid-row` down.
 * [packed]: each cell is a tile's own `result` width, `grid-column` apart from the left, the rest of the row left empty at
 * the right (Following's Channels tab); otherwise the seven cells share the row, so the tiles stand a little more than
 * `grid-column` apart (Search's Show all). [topRoom] as [GridLayout]'s (Following's Channels tab keeps it, Show all does not).
 */
@Composable
internal fun tileLayout(topRoom: Boolean, packed: Boolean): GridLayout = XtraTheme.space.let {
    GridLayout(7, it.gridColumn, it.gridRow, topRoom, if (packed) GridCells.FixedSize(XtraTheme.size.result) else GridCells.Fixed(7))
}

/** Categories: eight box arts across, `category-column` apart across and `category-row` down. */
@Composable
internal fun categoryLayout(): GridLayout = XtraTheme.space.let { GridLayout(8, it.categoryColumn, it.categoryRow, topRoom = false) }

/**
 * The body every grid of cards shares: [layout]'s columns of [items], each told apart by its [key], with the focus
 * ([rememberGridFocus]: [focusKey], [takeFocus], [resetKey]) and the next page ([moreRow]: [more], [onMore], [moreFailed],
 * [onRetryMore], with [placeholder] for the cards loading). [item] gets the card's modifier, which carries its focus;
 * [top] is where the first row starts under the box the grid is in. [tag] is the grid's test tag, when it has one.
 */
@Composable
internal fun <T> FocusGrid(
    items: List<T>,
    key: (T) -> String,
    focusKey: String?,
    takeFocus: Boolean,
    top: Dp,
    layout: GridLayout,
    tag: String?,
    more: More,
    onMore: () -> Unit,
    moreFailed: String,
    onRetryMore: () -> Unit,
    resetKey: Any? = null,
    placeholder: @Composable (Modifier) -> Unit,
    item: @Composable (T, Modifier) -> Unit,
) {
    val space = XtraTheme.space
    val focus = rememberGridFocus(items, key, focusKey, takeFocus, layout.columns, more, onMore, resetKey)
    LazyVerticalGrid(
        columns = layout.cells,
        state = focus.state,
        contentPadding = PaddingValues(start = space.page, end = space.page, top = if (layout.topRoom) space.gridTop else 0.dp, bottom = space.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(layout.columnGap),
        verticalArrangement = Arrangement.spacedBy(layout.rowGap),
        modifier = Modifier.fillMaxSize().placedAt(top, layout).let { if (tag != null) it.testTag(tag) else it },
    ) {
        items(items, key = key) { item(it, focus.card(key(it))) }
        moreRow(more, layout.columns, layout.rowGap, moreFailed, onRetryMore, focus, placeholder)
    }
}

/**
 * [FocusGrid] before its first page: [layout]'s first [SKELETON_ROWS] rows of [placeholder]s, each tagged [GRID_PLACEHOLDER],
 * from [top]; still, never focused, with no room under them.
 */
@Composable
internal fun GridSkeleton(top: Dp, layout: GridLayout, placeholder: @Composable (Modifier) -> Unit) {
    val space = XtraTheme.space
    LazyVerticalGrid(
        columns = layout.cells,
        contentPadding = PaddingValues(start = space.page, end = space.page, top = if (layout.topRoom) space.gridTop else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(layout.columnGap),
        verticalArrangement = Arrangement.spacedBy(layout.rowGap),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize().placedAt(top, layout),
    ) {
        items(layout.columns * SKELETON_ROWS) { placeholder(Modifier.testTag(GRID_PLACEHOLDER)) }
    }
}

/** The grid starts [top] under its box: `grid-top` above that when it keeps room for its first row's container, else at [top]. */
@Composable
private fun Modifier.placedAt(top: Dp, layout: GridLayout): Modifier =
    if (layout.topRoom) viewportAt(top - XtraTheme.space.gridTop) else padding(top = top)
