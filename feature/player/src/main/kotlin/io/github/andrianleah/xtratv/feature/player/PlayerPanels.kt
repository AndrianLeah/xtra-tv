package io.github.andrianleah.xtratv.feature.player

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
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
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
internal fun InfoPanel(info: LiveStream?, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val started = info?.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = System.currentTimeMillis() } }
    val focus = remember { FocusRequester() }
    SidePanel(stringResource(R.string.player_info), modifier.focusRequester(focus).focusable()) {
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
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/**
 * The Chat panel: the three positions and "Hide chat" ([current] null means hidden), then the animated-emotes switch,
 * which stays in the panel so its new state shows.
 */
@Composable
internal fun ChatOptionsPanel(
    current: ChatPosition?,
    animatedEmotes: Boolean,
    modifier: Modifier,
    onPick: (ChatPosition?) -> Unit,
    onAnimatedEmotes: (Boolean) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val rows = listOf(
        ChatPosition.Beside to R.string.player_chat_beside,
        ChatPosition.OverSeeThrough to R.string.player_chat_over_see_through,
        ChatPosition.OverSolid to R.string.player_chat_over_solid,
        null to R.string.player_chat_hide,
    )
    SidePanel(stringResource(R.string.player_chat), modifier) {
        rows.forEach { (position, label) ->
            QualityRow(stringResource(label), null, position == current, Modifier.then(if (position == current) Modifier.focusRequester(focus) else Modifier)) {
                onPick(position)
            }
        }
        Spacer(Modifier.height(16.px))
        QualityRow(
            stringResource(R.string.player_chat_animated_emotes),
            stringResource(if (animatedEmotes) R.string.player_on else R.string.player_off),
            checked = false,
            Modifier,
        ) { onAnimatedEmotes(!animatedEmotes) }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
