package io.github.andrianleah.xtratv.core.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.ChosenMark
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
import kotlinx.coroutines.launch
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.groupRowShape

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
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(6.px), contentPadding = contentPadding) {
        val firstRow = items.indexOfFirst { it !is SettingItem.Heading }
        items.forEachIndexed { index, item ->
            val focus = if (index == firstRow && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier
            val ends = Ends(first = index == 0 || items[index - 1] is SettingItem.Heading, last = index == items.lastIndex || items[index + 1] is SettingItem.Heading)
            when (item) {
                is SettingItem.Heading -> item { Heading(stringResource(item.title), compact, above = index > 0) }
                is SettingItem.Switch -> item { SwitchRow(item.setting, store, compact, ends, focus) }
                is SettingItem.Choice -> item {
                    @Suppress("UNCHECKED_CAST")
                    ChoiceRow(item.setting as ChoiceSetting<Any?>, store, compact, ends, focus)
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

@Composable
private fun Heading(text: String, compact: Boolean, above: Boolean) {
    Text(
        text, style = XtraType.label(if (compact) 22 else 24), color = AccentTones.shape, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 16.px, top = if (above) 24.px else 0.px, bottom = 6.px),
    )
}

@Composable
private fun SwitchRow(setting: SwitchSetting, store: SettingsStore, compact: Boolean, ends: Ends, modifier: Modifier) {
    val on by store.flow(setting).collectAsState(setting.default)
    val scope = rememberCoroutineScope()
    val state = stringResource(if (on) R.string.settings_on else R.string.settings_off)
    SettingRow(stringResource(setting.title), value = null, compact, ends, modifier.testTag("setting-${setting.key}").semantics { stateDescription = state }, onClick = {
        scope.launch { store.set(setting, !on) }
    }) { Switch(on) }
}

/**
 * A press moves on from the value the row shows, which may be ahead of the store while saves are still running:
 * pressed five times fast, it lands where five presses should, and the last value is saved.
 */
@Composable
private fun <T> ChoiceRow(setting: ChoiceSetting<T>, store: SettingsStore, compact: Boolean, ends: Ends, modifier: Modifier) {
    val stored by store.flow(setting).collectAsState(setting.default)
    var pending by remember { mutableIntStateOf(0) }
    var ahead by remember { mutableStateOf(setting.default) }
    val shown = if (pending > 0) ahead else stored
    val scope = rememberCoroutineScope()
    SettingRow(stringResource(setting.title), stringResource(setting.label(shown)), compact, ends, modifier.testTag("setting-${setting.key}"), onClick = {
        val next = setting.next(shown)
        ahead = next
        pending++
        scope.launch {
            try {
                store.set(setting, next)
            } finally {
                pending--
            }
        }
    })
}

/** A row for each option (mockup "Settings — Language"); OK chooses it. [first]: the first one's place for the focus. */
private fun <T> LazyListScope.options(item: SettingItem.Options<T>, store: SettingsStore, compact: Boolean, ends: Ends, first: Modifier) {
    val setting = item.setting
    itemsIndexed(setting.options) { index, option ->
        val stored by store.flow(setting).collectAsState(setting.default)
        val scope = rememberCoroutineScope()
        val chosen = stored == option
        SettingRow(
            stringResource(setting.label(option)), value = null, compact,
            Ends(ends.first && index == 0, ends.last && index == setting.options.lastIndex),
            (if (index == 0) first else Modifier).testTag("option-${setting.key}-${setting.encode(option)}").semantics { selected = chosen },
            onClick = { scope.launch { store.set(setting, option) } },
        ) {
            item.detail(option)?.let { Text(stringResource(it), style = XtraType.body(26), color = XtraColors.Secondary, maxLines = 1) }
            if (chosen) ChosenMark()
        }
    }
}

@Composable
private fun ActionRow(item: SettingItem.Action, index: Int, actions: ActionScope, compact: Boolean, ends: Ends, modifier: Modifier) {
    val detail by item.detail.collectAsState(null)
    val scope = rememberCoroutineScope()
    SettingRow(stringResource(item.title), detail, compact, ends, modifier.testTag("action-$index"), onClick = { scope.launch { item.run(actions) } })
}

/** One row of a group: 88 px tall at full width, round where the group ends, a pill in the accent with focus; title 28, value 26. */
@Composable
private fun SettingRow(
    title: String,
    value: String?,
    compact: Boolean,
    ends: Ends,
    modifier: Modifier,
    onClick: () -> Unit,
    end: @Composable () -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val round by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "shape")
    Row(
        modifier
            .fillMaxWidth()
            .then(if (compact) Modifier else Modifier.height(88.px))
            .background(if (focused) AccentTones.container else XtraColors.GroupRow, groupRowShape(ends.first, ends.last, outside = 44f, round))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = if (compact) 28.px else 36.px, vertical = if (compact) 14.px else 0.px),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.px),
    ) {
        if (compact) {
            Column(Modifier.weight(1f)) {
                Text(title, style = XtraType.label(26), color = if (focused) AccentTones.text else XtraColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (value != null) Text(value, style = XtraType.body(22), color = XtraColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Text(title, style = XtraType.label(28), color = if (focused) AccentTones.text else XtraColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (value != null) {
                Text(value, style = XtraType.body(26), color = XtraColors.Secondary, maxLines = 1)
                Icon(painterResource(DesignR.drawable.ic_chevron), contentDescription = null, tint = XtraColors.Secondary, modifier = Modifier.size(28.px))
            }
        }
        end()
    }
}

/** Mockup "Switch": 84×48; on in the accent with a check in its 36 px thumb at the end, off grey with a 28 px thumb at the start. */
@Composable
private fun Switch(on: Boolean) {
    val moved by animateFloatAsState(if (on) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "thumb")
    Box(Modifier.size(84.px, 48.px).background(if (on) AccentTones.shape else SwitchOff, CircleShape), contentAlignment = Alignment.CenterStart) {
        val size = 28f + 8f * moved.coerceIn(0f, 1f)
        Box(
            Modifier.padding(start = (10f + 32f * moved).coerceIn(4f, 46f).px).size(size.px).background(if (on) AccentTones.onShape else XtraColors.Secondary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (on) Icon(painterResource(DesignR.drawable.ic_check), contentDescription = null, tint = AccentTones.shape, modifier = Modifier.size(22.px))
        }
    }
}

private val SwitchOff = Color(0xFF34343A)
