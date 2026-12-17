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
 * Where the focus goes in [StreamGrid], [CategoryGrid] and [CardGrid], whose cards are [items] told apart by [key] in
 * [columns] columns:
 * - to [focusKey]'s card (else the first) when the grid appears with [takeFocus], and again each time [takeFocus] turns
 *   true (a tab pressed again); never while it is false (a panel is open over the grid and keeps the focus), and later
 *   lists never move it;
 * - [onMore] when a card of the last row takes the focus while [more] is [More.Idle], and again when [more] turns Idle with
 *   a card of the last row still focused (a next page made only of cards already there);
 * - Try again ([moreRow]) gives the focus back to the card it was reached from, as the placeholders take the button away.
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
): GridFocus {
    val grid = rememberLazyGridState()
    val requester = remember { FocusRequester() }
    val focus = remember { GridFocus(grid, requester, focusKey?.takeIf { wanted -> items.any { key(it) == wanted } } ?: key(items.first())) }
    val lastRow = remember(items, columns) { items.drop((items.size - 1) / columns * columns).mapTo(HashSet(), key) }
    SideEffect {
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
    LaunchedEffect(more) { if (more == More.Idle && focus.focused in lastRow) onMore() }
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
