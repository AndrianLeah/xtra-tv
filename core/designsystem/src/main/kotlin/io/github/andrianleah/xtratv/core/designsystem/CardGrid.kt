package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.xtratv.core.model.More

/**
 * Past broadcasts and clips (a channel's, a category's): 4 columns of 398 px cards, `grid-column` apart across and
 * `video-row` down (mockup: 430 and 339 apart), the first row [top] under the box the grid is in, with `grid-top` above it
 * for the focused card's container. Each [card] is told apart by its [key], which is also its test tag; it gets the
 * modifier to put on its root. Focus goes to [focusKey]'s card (else the first) when the grid appears and each time
 * [takeFocus] turns true (a tab pressed again), never while it is false. The list keeps loading as [StreamGrid]'s does: [onMore], [more], [moreFailed], [onRetryMore].
 */
@Composable
fun <T> CardGrid(
    items: List<T>,
    key: (T) -> String,
    focusKey: String?,
    takeFocus: Boolean,
    top: Dp,
    more: More = More.End,
    onMore: () -> Unit = {},
    moreFailed: String = "",
    onRetryMore: () -> Unit = {},
    card: @Composable (T, Modifier) -> Unit,
) {
    val space = XtraTheme.space
    val focus = rememberGridFocus(items, key, focusKey, takeFocus, COLUMNS, more, onMore)
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        state = focus.state,
        contentPadding = PaddingValues(start = space.page, end = space.page, top = space.gridTop, bottom = space.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(space.gridColumn),
        verticalArrangement = Arrangement.spacedBy(space.videoRow),
        modifier = Modifier.fillMaxSize().viewportAt(top - space.gridTop).testTag("card-grid"),
    ) {
        items(items, key = key) { item ->
            val tag = key(item)
            card(item, Modifier.testTag(tag).then(focus.card(tag)))
        }
        moreRow(more, COLUMNS, space.videoRow, moreFailed, onRetryMore, focus) { CardPlaceholder(XtraTheme.size.cardVideo, it) }
    }
}

/** [CardGrid] before its first page: its card placeholders where its first rows go, from [top]; still, never focused. */
@Composable
fun CardGridSkeleton(top: Dp) {
    val space = XtraTheme.space
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        contentPadding = PaddingValues(start = space.page, end = space.page, top = space.gridTop),
        horizontalArrangement = Arrangement.spacedBy(space.gridColumn),
        verticalArrangement = Arrangement.spacedBy(space.videoRow),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize().viewportAt(top - space.gridTop),
    ) {
        items(COLUMNS * SKELETON_ROWS) { CardPlaceholder(XtraTheme.size.cardVideo, Modifier.testTag(GRID_PLACEHOLDER)) }
    }
}

/** Four cards across. */
private const val COLUMNS = 4
