package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.designsystem.PillButton
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.SidePanel
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.formatUptime
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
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
            selected == null,
            Modifier.then(if (selected == null) Modifier.focusRequester(focus) else Modifier),
        ) { onPick(null) }
        qualities.forEachIndexed { index, quality ->
            val label = labels[index] + if (index == 0) " · " + stringResource(R.string.player_quality_source) else ""
            QualityRow(label, null, quality == selected, Modifier.then(if (quality == selected) Modifier.focusRequester(focus) else Modifier)) { onPick(quality) }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
internal fun QualityRow(label: String, detail: String?, checked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier
            .fillMaxWidth()
            .background(if (focused) XtraColors.Text else Color.Transparent, RoundedCornerShape(24.px))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 24.px, vertical = 14.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = XtraType.body(28), color = if (focused) XtraColors.OnLight else XtraColors.Text, maxLines = 1)
            if (detail != null) Text(detail, style = XtraType.body(22), color = if (focused) XtraColors.OnLight else XtraColors.Secondary, maxLines = 1)
        }
        if (checked) Icon(painterResource(DesignR.drawable.ic_check), contentDescription = null, tint = if (focused) XtraColors.OnLight else XtraColors.Text, modifier = Modifier.size(30.px))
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
