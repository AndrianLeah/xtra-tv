package io.github.andrianleah.xtratv.core.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.andrianleah.xtratv.core.designsystem.FocusAfter
import io.github.andrianleah.xtratv.core.designsystem.GroupRow
import io.github.andrianleah.xtratv.core.designsystem.RowGroup
import io.github.andrianleah.xtratv.core.designsystem.RowTrailing
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import kotlinx.coroutines.launch

/**
 * Draws a section's rows (mockup "Settings — Chat, Emotes focused"), in the groups its headings make: a switch flips on
 * OK, a choice moves to its next value, an action runs, and options are a row each. [compact] is for the player's
 * 479 px panel, where the value goes under the title. [firstFocus]: the first row, headings are only read.
 */
@Composable
fun SettingsList(
    items: List<SettingItem>,
    store: SettingsStore,
    actions: ActionScope,
    compact: Boolean,
    modifier: Modifier = Modifier,
    firstFocus: FocusRequester? = null,
    contentPadding: PaddingValues = PaddingValues(),
) {
    LazyColumn(modifier, contentPadding = contentPadding) {
        val firstRow = items.indexOfFirst { it !is SettingItem.Heading }
        items.forEachIndexed { index, item ->
            val focus = if (index == firstRow && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier
            val ends = Ends(first = index == 0 || items[index - 1] is SettingItem.Heading, last = index == items.lastIndex || items[index + 1] is SettingItem.Heading)
            when (item) {
                // A heading is a group's label; the rows follow as items of their own, each told its place in the group.
                is SettingItem.Heading -> item { RowGroup(stringResource(item.title), if (index > 0) Modifier.padding(top = XtraTheme.space.groupTop) else Modifier) {} }
                is SettingItem.Switch -> item { SwitchRow(item.setting, store, compact, ends, focus) }
                is SettingItem.Choice -> item {
                    @Suppress("UNCHECKED_CAST")
                    ChoiceRow(item.setting as ChoiceSetting<Any>, store, compact, ends, focus)
                }
                is SettingItem.Options<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    options(item as SettingItem.Options<Any?>, store, compact, ends, focus)
                }
                is SettingItem.Action -> item { ActionRow(item, index, actions, compact, ends, focus) }
            }
        }
    }
}

/** Whether a row begins and ends its group. */
private data class Ends(val first: Boolean, val last: Boolean)

/** The gap between the rows of a group: every row but the first. */
@Composable
private fun Modifier.inGroup(ends: Ends): Modifier = if (ends.first) this else padding(top = XtraTheme.space.group)

/** A setting's value as its row shows it, and what changes it. */
private class Ahead<T : Any>(private val read: () -> T?, val put: (T) -> Unit) {
    /** Null until the store has answered; then it may be ahead of the store while saves are still running. */
    val shown: T? get() = read()
}

/**
 * [setting]'s value for a row. A press moves on from the value shown, not from the saved one: pressed five times fast,
 * it lands where five presses should, and the last value is saved. Nothing shows before the saved value is read, so a
 * row never starts at the default and moves to it.
 */
@Composable
private fun <T : Any> rememberAhead(setting: Setting<T>, store: SettingsStore): Ahead<T> {
    val stored by remember(setting, store) { store.flow(setting) }.collectAsState(null)
    var pending by remember { mutableIntStateOf(0) }
    var ahead by remember { mutableStateOf<T?>(null) }
    val scope = rememberCoroutineScope()
    return Ahead({ if (pending > 0) ahead else stored }) { value ->
        ahead = value
        pending++
        scope.launch {
            try {
                store.set(setting, value)
            } finally {
                pending--
            }
        }
    }
}

@Composable
private fun SwitchRow(setting: SwitchSetting, store: SettingsStore, compact: Boolean, ends: Ends, modifier: Modifier) {
    val value = rememberAhead(setting, store)
    val on = value.shown
    val state = on?.let { stringResource(if (it) R.string.settings_on else R.string.settings_off) }
    GroupRow(
        stringResource(setting.title), onClick = { value.shown?.let { value.put(!it) } },
        modifier.inGroup(ends).testTag("setting-${setting.key}").semantics { if (state != null) stateDescription = state },
        trailing = if (on == null) RowTrailing.None else RowTrailing.Switch(on), panel = compact, first = ends.first, last = ends.last,
    )
}

/** A press moves on to the next value. */
@Composable
private fun <T : Any> ChoiceRow(setting: ChoiceSetting<T>, store: SettingsStore, compact: Boolean, ends: Ends, modifier: Modifier) {
    val value = rememberAhead(setting, store)
    ValueRow(
        stringResource(setting.title), value.shown?.let { stringResource(setting.label(it)) }, compact, ends, modifier.testTag("setting-${setting.key}"),
        onClick = { value.shown?.let { value.put(setting.next(it)) } },
    )
}

/** A row for each option (mockup "Settings — Language"); OK chooses it. [first]: the first one's place for the focus. */
private fun <T> LazyListScope.options(item: SettingItem.Options<T>, store: SettingsStore, compact: Boolean, ends: Ends, first: Modifier) {
    val setting = item.setting
    itemsIndexed(setting.options) { index, option ->
        val stored by remember(store) { store.flow(setting) }.collectAsState(null)
        val scope = rememberCoroutineScope()
        val chosen = stored == option
        val place = Ends(ends.first && index == 0, ends.last && index == setting.options.lastIndex)
        GroupRow(
            stringResource(setting.label(option)), onClick = { scope.launch { store.set(setting, option) } },
            (if (index == 0) first else Modifier).inGroup(place).testTag("option-${setting.key}-${setting.encode(option)}"),
            value = item.detail(option)?.let { stringResource(it) },
            trailing = if (chosen) RowTrailing.Chosen else RowTrailing.None, panel = compact, first = place.first, last = place.last,
            selected = chosen,
        )
    }
}

@Composable
private fun ActionRow(item: SettingItem.Action, index: Int, actions: ActionScope, compact: Boolean, ends: Ends, modifier: Modifier) {
    val detail by item.detail.collectAsState(null)
    val shown by item.shown.collectAsState(true)
    val scope = rememberCoroutineScope()
    // A hidden row keeps its index and its slot for Ends, so a hideable action must not be the first or last of its group.
    if (!shown) return
    val row = remember { FocusRequester() }
    var asking by remember { mutableStateOf(false) }
    val asksFromHere = remember(actions) {
        object : ActionScope by actions {
            override suspend fun confirm(title: String, message: String, action: String): Boolean {
                asking = true
                return try {
                    actions.confirm(title, message, action)
                } finally {
                    asking = false
                }
            }
        }
    }
    FocusAfter(asking, row)
    ValueRow(
        stringResource(item.title), detail, compact, ends, modifier.focusRequester(row).testTag("action-$index"),
        onClick = { scope.launch { item.run(asksFromHere) } },
    )
}

/** A row with a value and the chevron after it; in the player's panel the value goes under the title, with no chevron. */
@Composable
private fun ValueRow(title: String, value: String?, compact: Boolean, ends: Ends, modifier: Modifier, onClick: () -> Unit) {
    GroupRow(
        title, onClick, modifier.inGroup(ends),
        detail = if (compact) value else null, value = if (compact) null else value,
        trailing = if (value != null && !compact) RowTrailing.Chevron else RowTrailing.None,
        panel = compact, first = ends.first, last = ends.last,
    )
}
