package io.github.andrianleah.xtratv.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp

/** One row of a [ChoicePanel]: [key], unique in the panel, is what its group's `onPick` gets, and the row's tag, `choice-<key>`. */
data class ChoiceRow(val key: String, val label: String, val chosen: Boolean)

/**
 * Rows that go together under their [label] (none for a panel of one group): one chosen (an order) or several (languages),
 * as the caller says by [ChoiceRow.chosen]. [onPick] gets the key of the row pressed.
 */
data class ChoiceGroup(val label: String?, val rows: List<ChoiceRow>, val onPick: (key: String) -> Unit)

/**
 * Mockup "Following — Order panel, Last live chosen", with groups for Browse and a category: a [SidePanel] of groups of
 * rows, the chosen ones with the check. A pick does not close it; Back (and Escape) does. Focus starts on the first
 * group's first chosen row. The groups are one list that scrolls to the row with the focus (the Language group has 36
 * rows); the arrows stay in it.
 */
@Composable
fun ChoicePanel(title: String, groups: List<ChoiceGroup>, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val items = panelItems(groups)
    // The first chosen row is the first group's whenever that group has one; with nothing chosen, the first row.
    val start = items.indexOfFirst { it is PanelItem.Choice && it.row.chosen }.takeIf { it >= 0 } ?: items.indexOfFirst { it is PanelItem.Choice }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    SidePanel(
        title,
        modifier.onPreviewKeyEvent {
            if (it.key == Key.Back || it.key == Key.Escape) {
                if (it.type == KeyEventType.KeyUp) onClose()
                true
            } else {
                false
            }
        },
    ) {
        LazyColumn(Modifier.weight(1f), state = list) {
            itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                when (item) {
                    // The group's label as RowGroup draws it; its rows follow as items of their own, each told its place in the group.
                    is PanelItem.Label -> RowGroup(item.text, Modifier.above(item.top)) {}
                    is PanelItem.Choice -> GroupRow(
                        item.row.label, { item.group.onPick(item.row.key) },
                        Modifier.above(item.top).testTag("choice-${item.row.key}").then(if (index == start) Modifier.focusRequester(focus) else Modifier),
                        trailing = if (item.row.chosen) RowTrailing.Chosen else RowTrailing.None,
                        panel = true, first = item.first, last = item.last, selected = item.row.chosen,
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        if (start < 0) return@LaunchedEffect
        // Once the list has laid out its first rows: a row it has not composed yet has no focus to take, so it comes into view first.
        withFrameNanos { }
        if (list.layoutInfo.visibleItemsInfo.none { it.index == start }) {
            list.scrollToItem(start)
            withFrameNanos { }
        }
        focus.requestFocus()
    }
}

/**
 * A panel's group of one choice among [values] (an order, a type, a period) under [title] (none for a panel of one
 * group): each row reads [label] of its value, the [chosen] one has the check, and its key is [prefix] and the value's
 * name, so the keys of a panel's groups stay apart; a pick calls [onPick] with the value.
 */
@Composable
fun <E : Enum<E>> enumChoiceGroup(@StringRes title: Int?, prefix: String, values: List<E>, chosen: E, label: (E) -> Int, onPick: (E) -> Unit): ChoiceGroup =
    ChoiceGroup(title?.let { stringResource(it) }, values.map { ChoiceRow(prefix + it.name, stringResource(label(it)), it == chosen) }) { key ->
        values.firstOrNull { prefix + it.name == key }?.let(onPick)
    }

/** What the panel's list shows: a group's label, or one of its rows; [top] is the room above it, if any. */
private sealed interface PanelItem {
    val key: String
    val top: Dp?

    data class Label(val text: String, override val top: Dp?, override val key: String) : PanelItem

    data class Choice(val row: ChoiceRow, val group: ChoiceGroup, val first: Boolean, val last: Boolean, override val top: Dp?, override val key: String) : PanelItem
}

/** The room above an item of the list. */
private fun Modifier.above(top: Dp?): Modifier = if (top == null) this else padding(top = top)

/**
 * The groups as one list: `group-top` above every group but the first (on its label, or on its first row without one),
 * the label's own `group-label` under it, and the rows `group` apart.
 */
private fun panelItems(groups: List<ChoiceGroup>): List<PanelItem> {
    val space = XtraTheme.space
    return groups.flatMapIndexed { g, group ->
        val groupTop = if (g == 0) null else space.groupTop
        val label = group.label?.let { listOf(PanelItem.Label(it, groupTop, "label-$g")) }.orEmpty()
        label + group.rows.mapIndexed { index, row ->
            val top = when {
                index > 0 -> space.group
                group.label == null -> groupTop
                else -> null
            }
            PanelItem.Choice(row, group, first = index == 0, last = index == group.rows.lastIndex, top = top, key = "row-$g-${row.key}")
        }
    }
}
