package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.designsystem.PillButton
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.ChosenMark
import io.github.andrianleah.xtratv.core.designsystem.SidePanel
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.formatUptime
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.groupRowShape
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.qualityLabels
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.SettingsList
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

// The side panels opened from the controls pill: quality, stream info, chat position.
@OptIn(UnstableApi::class)
@Composable
internal fun QualityPanel(qualities: List<Quality>, selected: Quality?, mediaPlayer: Any?, modifier: Modifier, onPick: (Quality?) -> Unit) {
    val labels = qualityLabels(qualities)
    val playing = (mediaPlayer as? ExoPlayer)?.videoFormat?.let { format ->
        qualities.indexOfFirst { it.height == format.height }.takeIf { it >= 0 }?.let { labels[it] }
    }
    val focus = remember { FocusRequester() }
    SidePanel(stringResource(R.string.player_quality), modifier) {
        QualityRow(
            stringResource(R.string.player_quality_auto),
            playing?.let { stringResource(R.string.player_quality_now, it) },
            selected == null, first = true, last = qualities.isEmpty(),
            Modifier.then(if (selected == null) Modifier.focusRequester(focus) else Modifier),
        ) { onPick(null) }
        qualities.forEachIndexed { index, quality ->
            val label = labels[index] + if (index == 0) " · " + stringResource(R.string.player_quality_source) else ""
            QualityRow(label, null, quality == selected, first = false, last = index == qualities.lastIndex, Modifier.then(if (quality == selected) Modifier.focusRequester(focus) else Modifier)) { onPick(quality) }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** One of a group's rows: round at its ends, a pill in the accent with focus, a check in a shape when chosen. */
@Composable
internal fun QualityRow(label: String, detail: String?, checked: Boolean, first: Boolean, last: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val round by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "shape")
    Row(
        modifier
            .fillMaxWidth()
            .height(80.px)
            .background(if (focused) AccentTones.container else XtraColors.GroupRow, groupRowShape(first, last, outside = 40f, round))
            .semantics { selected = checked }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 30.px),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.px),
    ) {
        Text(label, style = XtraType.label(26), color = if (focused) AccentTones.text else XtraColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (detail != null) Text(detail, style = XtraType.body(22), color = XtraColors.Secondary, maxLines = 1)
        if (checked) ChosenMark()
    }
}

@Composable
internal fun InfoPanel(info: LiveStream?, onChannel: (login: String) -> Unit, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val started = info?.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = System.currentTimeMillis() } }
    val focus = remember { FocusRequester() }
    // With the stream known, focus sits on the Channel button; without it, on the panel itself.
    SidePanel(stringResource(R.string.player_info), if (info == null) modifier.focusRequester(focus).focusable() else modifier) {
        if (info == null) return@SidePanel
        Text(info.title, style = XtraType.body(26), color = XtraColors.Text)
        info.category?.let { Text(it, style = XtraType.body(24), color = XtraColors.Secondary) }
        Text(stringResource(R.string.player_viewers, formatViewers(info.viewers, locale)), style = XtraType.body(24), color = XtraColors.Secondary)
        if (started != null) {
            Text(
                stringResource(R.string.player_live_for, formatUptime(started, Instant.ofEpochMilli(now)), DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(started)),
                style = XtraType.body(24),
                color = XtraColors.Secondary,
            )
        }
        PillButton(stringResource(R.string.player_channel), { onChannel(info.login) }, Modifier.padding(top = 12.px).focusRequester(focus))
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** The Chat panel: every chat option, as in Settings, changed in place while the chat shows what it does. */
@Composable
internal fun ChatOptionsPanel(store: SettingsStore, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    val noActions = remember { object : ActionScope { override fun navigate(route: Any, clearBackStack: Boolean) = Unit } }
    SidePanel(stringResource(R.string.player_chat), modifier) {
        SettingsList(ChatSettings.section.items, store, noActions, compact = true, Modifier.weight(1f), firstFocus = focus)
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
