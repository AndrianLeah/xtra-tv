package io.github.andrianleah.xtratv.core.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
import kotlinx.coroutines.launch
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * Draws a section's rows (mockup "Settings — Chat"): a switch flips on OK, a choice moves to its next value, an
 * action runs, and options are a row each. [compact] is for the player's 479 px panel, where the value goes under the title.
 */
@Composable
fun SettingsList(
    items: List<SettingItem>,
    store: SettingsStore,
    actions: ActionScope,
    compact: Boolean,
    modifier: Modifier = Modifier,
    firstFocus: FocusRequester? = null,
) {
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(4.px)) {
        items.forEachIndexed { index, item ->
            val focus = if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier
            when (item) {
                is SettingItem.Switch -> item { SwitchRow(item.setting, store, compact, focus) }
                is SettingItem.Choice -> item {
                    @Suppress("UNCHECKED_CAST")
                    ChoiceRow(item.setting as ChoiceSetting<Any?>, store, compact, focus)
                }
                is SettingItem.Options<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    options(item as SettingItem.Options<Any?>, store, compact, focus)
                }
                is SettingItem.Action -> item { ActionRow(item, index, actions, compact, focus) }
            }
        }
    }
}

@Composable
private fun SwitchRow(setting: SwitchSetting, store: SettingsStore, compact: Boolean, modifier: Modifier) {
    val on by store.flow(setting).collectAsState(setting.default)
    val scope = rememberCoroutineScope()
    val state = stringResource(if (on) R.string.settings_on else R.string.settings_off)
    SettingRow(stringResource(setting.title), value = null, compact, modifier.testTag("setting-${setting.key}").semantics { stateDescription = state }, onClick = {
        scope.launch { store.set(setting, !on) }
    }) { focused -> Switch(on, focused) }
}

/**
 * A press moves on from the value the row shows, which may be ahead of the store while saves are still running:
 * pressed five times fast, it lands where five presses should, and the last value is saved.
 */
@Composable
private fun <T> ChoiceRow(setting: ChoiceSetting<T>, store: SettingsStore, compact: Boolean, modifier: Modifier) {
    val stored by store.flow(setting).collectAsState(setting.default)
    var pending by remember { mutableIntStateOf(0) }
    var ahead by remember { mutableStateOf(setting.default) }
    val shown = if (pending > 0) ahead else stored
    val scope = rememberCoroutineScope()
    SettingRow(stringResource(setting.title), stringResource(setting.label(shown)), compact, modifier.testTag("setting-${setting.key}"), onClick = {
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
private fun <T> LazyListScope.options(item: SettingItem.Options<T>, store: SettingsStore, compact: Boolean, first: Modifier) {
    val setting = item.setting
    itemsIndexed(setting.options) { index, option ->
        val stored by store.flow(setting).collectAsState(setting.default)
        val scope = rememberCoroutineScope()
        val chosen = stored == option
        SettingRow(
            stringResource(setting.label(option)), value = null, compact,
            (if (index == 0) first else Modifier).testTag("option-${setting.key}-${setting.encode(option)}").semantics { selected = chosen },
            onClick = { scope.launch { store.set(setting, option) } },
        ) {
            item.detail(option)?.let { Text(stringResource(it), style = XtraType.body(26), color = XtraColors.Secondary, maxLines = 1) }
            if (chosen) Icon(painterResource(DesignR.drawable.ic_check), contentDescription = null, tint = XtraColors.Text, modifier = Modifier.size(30.px))
        }
    }
}

@Composable
private fun ActionRow(item: SettingItem.Action, index: Int, actions: ActionScope, compact: Boolean, modifier: Modifier) {
    val detail by item.detail.collectAsState(null)
    val scope = rememberCoroutineScope()
    SettingRow(stringResource(item.title), detail, compact, modifier.testTag("action-$index"), onClick = { scope.launch { item.run(actions) } })
}

/** One row: 88 px tall at full width (radius 28, padding 0/32), `#261A3A` when focused; title 28, value 26. */
@Composable
private fun SettingRow(
    title: String,
    value: String?,
    compact: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    end: @Composable (focused: Boolean) -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier
            .fillMaxWidth()
            .then(if (compact) Modifier else Modifier.height(88.px))
            .background(if (focused) FocusedRow else Color.Transparent, RoundedCornerShape(28.px))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = if (compact) 24.px else 32.px, vertical = if (compact) 14.px else 0.px),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.px),
    ) {
        if (compact) {
            Column(Modifier.weight(1f)) {
                Text(title, style = XtraType.body(26), color = XtraColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (value != null) Text(value, style = XtraType.body(22), color = XtraColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Text(title, style = XtraType.body(28), color = XtraColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (value != null) {
                Text(value, style = XtraType.body(26), color = XtraColors.Secondary, maxLines = 1)
                Icon(painterResource(DesignR.drawable.ic_chevron), contentDescription = null, tint = XtraColors.Secondary, modifier = Modifier.size(28.px))
            }
        }
        end(focused)
    }
}

/** Mockup "Switch": 64×36, radius 18; on `#AD74FF` with a 28 px thumb at the end, off `#26262A` outlined, 20 px thumb at the start. */
@Composable
private fun Switch(on: Boolean, focused: Boolean) {
    Box(
        Modifier
            .size(64.px, 36.px)
            .background(if (on) SwitchOn else SwitchOff, RoundedCornerShape(18.px))
            .then(if (on) Modifier else Modifier.border(2.px, SwitchOutline, RoundedCornerShape(18.px)))
            .padding(horizontal = if (on) 4.px else 8.px),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(if (on) 28.px else 20.px).background(if (on) SwitchThumbOn else XtraColors.Secondary, CircleShape))
    }
}

private val FocusedRow = Color(0xFF261A3A)
private val SwitchOn = Color(0xFFAD74FF)
private val SwitchThumbOn = Color(0xFF1A0D2E)
private val SwitchOff = Color(0xFF26262A)
private val SwitchOutline = Color(0xFF5A5A62)
