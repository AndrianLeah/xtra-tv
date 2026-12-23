package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import io.github.andrianleah.xtratv.core.model.More

/**
 * Where the focus goes in [StreamGrid], [CategoryGrid], [CardGrid] and [TileGrid], whose cards are [items] told apart by [key] in
 * [columns] columns:
 * - to [focusKey]'s card (else the first) when the grid appears with [takeFocus], and again each time [takeFocus] turns
 *   true (a tab pressed again); never while it is false (a panel is open over the grid and keeps the focus); a later list
 *   moves it only when the focused card leaves the list (see below);
 * - [onMore] when a card of the last row takes the focus while [more] is [More.Idle], when [more] turns Idle with a card of
 *   the last row still focused (a next page made only of cards already there), and when a later list puts the focused card
 *   in its last row;
 * - Try again ([moreRow]) gives the focus back to the card it was reached from, as the placeholders take the button away;
 * - when the card with the focus leaves [items] (a category unfollowed on its page, a list that shrinks), the focus goes to
 *   the card now in its place, or to the last card when the list got shorter than that; an empty list leaves it to the
 *   screen's message;
 * - when a later list leaves the focused card out of sight, the grid scrolls to it: by itself the grid follows the first
 *   card it showed, wherever that one went. A list that only got longer (a next page) moves nothing;
 * - with a [resetKey] (Following's tabs, whose lists reload under them): a new [resetKey] (an order), or a later list that
 *   comes while no card has the focus, shows the grid from its first card, which it would otherwise keep where the old
 *   first card went; the focus never moves for it, and a card that leaves hands the focus on as above. Without one, a later
 *   list that comes while no card has the focus leaves the grid where it is.
 * Put [GridFocus.state] on the grid and [GridFocus.card] on each card.
 */
@Composable
internal fun <T> rememberGridFocus(
    items: List<T>,
    key: (T) -> String,
    focusKey: String?,
    takeFocus: Boolean,
    columns: Int,
    more: More,
    onMore: () -> Unit,
    resetKey: Any? = null,
): GridFocus {
    val grid = rememberLazyGridState()
    val requester = remember { FocusRequester() }
    val focus = remember { GridFocus(grid, requester, focusKey?.takeIf { wanted -> items.any { key(it) == wanted } } ?: key(items.first())) }
    val lastRow = remember(items, columns) { items.drop((items.size - 1) / columns * columns).mapTo(HashSet(), key) }
    val keys = remember(items) { items.map(key) }
    // Read while composing, before the card that leaves gives up the focus: where it stood in the list shown until now.
    val left = remember(items) { focus.focused?.takeIf { it !in keys }?.let { focus.keys.indexOf(it) } ?: -1 }
    SideEffect {
        focus.keys = keys
        focus.lastRow = lastRow
        focus.ask = onMore.takeIf { more == More.Idle }
    }
    val shown by rememberUpdatedState(items)
    val asked by rememberUpdatedState(focusKey)
    LaunchedEffect(takeFocus) {
        if (!takeFocus) return@LaunchedEffect
        val list = shown
        val wanted = asked?.takeIf { k -> list.any { key(it) == k } } ?: key(list.first())
        focus.aim(wanted)
        grid.scrollToItem(list.indexOfFirst { key(it) == wanted }.coerceAtLeast(0))
        withFrameNanos { }
        requester.requestFocus()
    }
    LaunchedEffect(more, lastRow) { if (more == More.Idle && focus.focused in lastRow) onMore() }
    LaunchedEffect(keys) {
        if (left < 0 || keys.isEmpty()) return@LaunchedEffect
        val index = left.coerceAtMost(keys.lastIndex)
        focus.aim(keys[index])
        withFrameNanos { }
        if (grid.layoutInfo.visibleItemsInfo.none { it.key == keys[index] }) {
            grid.scrollToItem(index)
            withFrameNanos { }
        }
        requester.requestFocus()
    }
    val before = remember { ShownList(items, resetKey) }
    LaunchedEffect(items, resetKey) {
        val reordered = resetKey != before.resetKey
        val reloaded = items != before.items
        val longer = keys.take(before.items.size) == before.items.map(key)
        before.items = items
        before.resetKey = resetKey
        // A card that left hands the focus on in its place (above): the grid follows the focus there, not to the top.
        if (reloaded && left >= 0) return@LaunchedEffect
        if (resetKey != null && (reordered || (reloaded && focus.focused == null))) {
            grid.scrollToItem(0)
        } else if (!longer) {
            withFrameNanos { }
            // The cards come first in the grid: a card's place in the list is its place there.
            val index = keys.indexOf(focus.focused)
            if (index >= 0 && !grid.showsWhole(index)) grid.scrollToItem(index)
        }
    }
    return focus
}

/** The grid's [state], and which card has the focus: kept out of the composition, it only decides where the focus goes next. */
internal class GridFocus(val state: LazyGridState, private val requester: FocusRequester, first: String) {
    /** The card that holds the requester: the one focused first, then the one Try again was reached from. */
    var target by mutableStateOf(first)
        private set

    /** The card that has the focus now, if one has. */
    var focused: String? = null
        private set

    /** The card that had the focus last. */
    private var last: String? = null

    /** Every card's key, in the order shown. */
    internal var keys: List<String> = emptyList()

    /** The keys of the last row's cards, and what to call when one of them takes the focus (null: nothing to ask). */
    internal var lastRow: Set<String> = emptySet()
    internal var ask: (() -> Unit)? = null

    fun card(key: String): Modifier =
        (if (key == target) Modifier.focusRequester(requester) else Modifier).onFocusChanged {
            if (it.isFocused) {
                focused = key
                last = key
                if (key in lastRow) ask?.invoke()
            } else if (focused == key) {
                focused = null
            }
        }

    /** The requester goes to [key]'s card, to focus it. */
    fun aim(key: String) {
        target = key
    }

    /** Try again has taken the focus: the requester goes to the card it came from. */
    fun leftCards() {
        last?.let { target = it }
    }

    /** The focus goes back to that card, if it is on screen. */
    fun back() {
        if (state.layoutInfo.visibleItemsInfo.any { it.key == target }) requester.requestFocus()
    }
}

/** Whether the item at [index] is on screen from top to bottom; one kept only for its focus, scrolled away, is not. */
private fun LazyGridState.showsWhole(index: Int): Boolean = with(layoutInfo) {
    visibleItemsInfo.any { it.index == index && it.offset.y >= viewportStartOffset && it.offset.y + it.size.height <= viewportEndOffset }
}

/** The list and the reset key the grid showed last, to tell what changed from the first time. */
private class ShownList<T>(var items: List<T>, var resetKey: Any?)
