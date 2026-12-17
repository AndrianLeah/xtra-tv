package io.github.andrianleah.xtratv.feature.following

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/**
 * Where the focus is in a grid of [items] (each told apart by its key) and where it goes, for the Channels and Videos tabs:
 * focused once on [focusKey]'s item (else the first) when the grid appears, unless [takeFocus] is false (the Order panel
 * is open and keeps it). When the list changes:
 * - the item with the focus may have left (a channel unfollowed from its page): the focus goes to the item now in its place;
 * - a new [reset] (the order), or a reload while no item has the focus, shows the list from its start (the grid would
 *   otherwise keep the old first item in view, wherever it went); a reload never moves the grid under someone moving through it.
 * Put [container] on the grid and [item] on each of its items.
 */
@Composable
internal fun <T> rememberGridFocus(items: List<T>, key: (T) -> String, focusKey: String?, reset: Any?, takeFocus: Boolean): GridFocus {
    val grid = rememberLazyGridState()
    val requester = remember { FocusRequester() }
    val state = remember { GridFocus(grid, requester) }
    val shown = remember { Shown(items, reset) }
    if (state.target.isEmpty()) state.target = focusKey?.takeIf { wanted -> items.any { key(it) == wanted } } ?: key(items.first())
    // Read while composing, before the item that leaves gives up the focus.
    val lost = remember(items) { state.focusedKey?.takeIf { focused -> items.none { key(it) == focused } } != null }
    LaunchedEffect(Unit) {
        grid.scrollToItem(items.indexOfFirst { key(it) == state.target }.coerceAtLeast(0))
        if (!takeFocus) return@LaunchedEffect
        withFrameNanos { }
        requester.requestFocus()
    }
    LaunchedEffect(items, reset) {
        val reordered = reset != shown.reset
        if (items == shown.items && !reordered) return@LaunchedEffect
        shown.items = items
        shown.reset = reset
        when {
            lost && takeFocus -> {
                state.target = key(items[state.focusedIndex.coerceAtMost(items.lastIndex)])
                withFrameNanos { }
                requester.requestFocus()
            }
            reordered || state.focusedKey == null -> grid.scrollToItem(0)
        }
    }
    return state
}

/** The grid's [state], and which item has the focus, kept out of the composition's state: it only decides where the focus goes next. */
internal class GridFocus(val state: LazyGridState, private val requester: FocusRequester) {
    /** The item that holds the focus requester; state, as the items read it in their own composition. */
    var target by mutableStateOf("")
    var focusedKey: String? = null
    var focusedIndex = 0

    val container: Modifier = Modifier.onFocusChanged { if (!it.hasFocus) focusedKey = null }

    fun item(key: String, index: Int): Modifier =
        (if (key == target) Modifier.focusRequester(requester) else Modifier)
            .onFocusChanged {
                if (it.isFocused) {
                    focusedKey = key
                    focusedIndex = index
                }
            }
}

/** The list and reset the grid showed last, to tell a change from the first time. */
private class Shown<T>(var items: List<T>, var reset: Any?)
