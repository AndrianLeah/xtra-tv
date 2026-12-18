package io.github.andrianleah.xtratv.core.designsystem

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
 * [takeFocus] turns true (a tab pressed again), never while it is false; with a [resetKey] (Following's Videos tab), a later
 * list while no card has the focus shows the first card ([rememberGridFocus]). The list keeps loading as [StreamGrid]'s
 * does: [onMore], [more], [moreFailed], [onRetryMore].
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
    resetKey: Any? = null,
    card: @Composable (T, Modifier) -> Unit,
) {
    FocusGrid(
        items, key, focusKey, takeFocus, top, cardLayout(), "card-grid",
        more, onMore, moreFailed, onRetryMore, resetKey,
        placeholder = { CardPlaceholder(XtraTheme.size.cardVideo, it) },
    ) { item, modifier -> card(item, Modifier.testTag(key(item)).then(modifier)) }
}

/** [CardGrid] before its first page: its card placeholders where its first rows go, from [top]; still, never focused. */
@Composable
fun CardGridSkeleton(top: Dp) = GridSkeleton(top, cardLayout()) { CardPlaceholder(XtraTheme.size.cardVideo, it) }
