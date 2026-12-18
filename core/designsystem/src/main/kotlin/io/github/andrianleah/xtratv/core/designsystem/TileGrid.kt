package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.xtratv.core.model.More

/**
 * Channels as the 7-column grid of the mockup "Search — Show all channels": [ChannelTile]s across the page,
 * `grid-column` apart across and `grid-row` down, from [top] (a tile's focus container lies inside it, so the grid needs
 * no room above; [topRoom] keeps `grid-top` of it all the same, as Following's Channels tab does). Two looks across:
 * by default the seven cells share the row, the tiles a little more than `grid-column` apart (Show all); [packed], each
 * cell is a tile's own `result` width, `grid-column` apart from the left (Following's Channels tab). Each [tile] is told
 * apart by its [key], which is also its test tag; it gets the modifier to put on its root. Focus goes to [focusKey]'s tile
 * (else the first) when the grid appears and each time [takeFocus] turns true, never while it is false; with a
 * [resetKey] (Following's order), a new one or a later list while no tile has the focus shows the first tile
 * ([rememberGridFocus]). The list keeps loading as [CardGrid]'s does, with tile skeletons for placeholders: [onMore],
 * [more], [moreFailed], [onRetryMore].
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
    resetKey: Any? = null,
    topRoom: Boolean = false,
    packed: Boolean = false,
    tile: @Composable (T, Modifier) -> Unit,
) {
    FocusGrid(
        items, key, focusKey, takeFocus, top, tileLayout(topRoom, packed), "tile-grid",
        more, onMore, moreFailed, onRetryMore, resetKey,
        placeholder = { ChannelTileSkeleton(it) },
    ) { item, modifier -> tile(item, Modifier.testTag(key(item)).then(modifier)) }
}

/**
 * [TileGrid] before its first page: its tile skeletons where its first rows go, from [top] ([topRoom] and [packed] as its);
 * still, never focused.
 */
@Composable
fun TileGridSkeleton(top: Dp, topRoom: Boolean = false, packed: Boolean = false) =
    GridSkeleton(top, tileLayout(topRoom, packed)) { ChannelTileSkeleton(it) }
