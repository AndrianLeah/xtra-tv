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
import io.github.andrianleah.xtratv.core.model.More

/**
 * Channels as the 7-column grid of the mockup "Search — Show all channels": [ChannelTile]s across the page,
 * `grid-column` apart across and `grid-row` down, from [top] (a tile's focus container lies inside it, so the grid needs
 * no room above). Each [tile] is told apart by its [key], which is also its test tag; it gets the modifier to put on its
 * root. Focus goes to [focusKey]'s tile (else the first) when the grid appears and each time [takeFocus] turns true, never
 * while it is false. The list keeps loading as [CardGrid]'s does, with tile skeletons for placeholders: [onMore], [more],
 * [moreFailed], [onRetryMore].
 */
@Composable
fun <T> TileGrid(
    items: List<T>,
    key: (T) -> String,
    focusKey: String?,
    takeFocus: Boolean,
    top: Dp,
    more: More = More.End,
    onMore: () -> Unit = {},
    moreFailed: String = "",
    onRetryMore: () -> Unit = {},
    tile: @Composable (T, Modifier) -> Unit,
) {
    val space = XtraTheme.space
    val focus = rememberGridFocus(items, key, focusKey, takeFocus, COLUMNS, more, onMore)
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        state = focus.state,
        contentPadding = PaddingValues(start = space.page, end = space.page, bottom = space.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(space.gridColumn),
        verticalArrangement = Arrangement.spacedBy(space.gridRow),
        modifier = Modifier.fillMaxSize().padding(top = top).testTag("tile-grid"),
    ) {
        items(items, key = key) { item ->
            val tag = key(item)
            tile(item, Modifier.testTag(tag).then(focus.card(tag)))
        }
        moreRow(more, COLUMNS, space.gridRow, moreFailed, onRetryMore, focus) { ChannelTileSkeleton(it) }
    }
}

/** [TileGrid] before its first page: its tile skeletons where its first rows go, from [top]; still, never focused. */
@Composable
fun TileGridSkeleton(top: Dp) {
    val space = XtraTheme.space
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        contentPadding = PaddingValues(start = space.page, end = space.page),
        horizontalArrangement = Arrangement.spacedBy(space.gridColumn),
        verticalArrangement = Arrangement.spacedBy(space.gridRow),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize().padding(top = top),
    ) {
        items(COLUMNS * SKELETON_ROWS) { ChannelTileSkeleton(Modifier.testTag(GRID_PLACEHOLDER)) }
    }
}

/** Seven channel tiles across: the page holds seven `result`-wide tiles `grid-column` apart. */
private const val COLUMNS = 7
