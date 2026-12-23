package io.github.andrianleah.xtratv.feature.player.shared

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.FocusedMessage
import io.github.andrianleah.xtratv.core.designsystem.GroupButton
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.PlayerInfo
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.SidePanel
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.mockupPx
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.Storyboard
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.feature.player.chat.VideoFrame

// What past broadcasts and clips share on screen: the seek row, the channel and video over the video, the Info panel.

/** The dark gradient under the controls over the video: the one scrim, `md.sys.color.scrim`. */
@Composable
internal fun BoxScope.BottomScrim() {
    ScrimGradient(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(XtraTheme.size.scrim))
}

/**
 * Beside the chat, where the bar lies on the video's last rows (the video's bottom is past the bar's top), the same
 * gradient, `scrim-beside` high, ending at the [video]'s bottom and as wide as it, so the bar reads on the video.
 */
@Composable
internal fun BoxScope.ScrimUnderTheBar(video: VideoFrame) {
    val bottom = video.y + video.height
    if (bottom <= XtraTheme.space.playerBarBeside.mockupPx) return
    ScrimGradient(
        Modifier.absoluteOffset(video.x.px, bottom.px - XtraTheme.size.scrimBeside).size(video.width.px, XtraTheme.size.scrimBeside).testTag("scrim-beside"),
    )
}

/**
 * The one gradient, transparent to `md.sys.color.scrim`: darkest at the bottom, or at the top when [darkAtTop] (the
 * scrim under a title row on the video's top, the one under the bar mirrored).
 */
@Composable
internal fun ScrimGradient(modifier: Modifier, darkAtTop: Boolean = false) {
    val colors = listOf(Color.Transparent, MaterialTheme.colorScheme.scrim)
    Box(modifier.background(Brush.verticalGradient(if (darkAtTop) colors.reversed() else colors)))
}

/** The channel's picture, name, [title] and [meta] over the video between [left] and [right] (mockup px): `PlayerInfo`, large; the picture is [pictureSize] (112 for a past broadcast or a clip, 88 for the live player). */
@Composable
internal fun OverInfo(left: Int, right: Int, name: String, avatarUrl: String?, brand: Color, title: String?, meta: String, key: String, pictureSize: Dp = XtraTheme.size.pictureLarge) {
    val space = XtraTheme.space
    val width = right - left
    PlayerInfo(
        name, meta, title, picture = { size -> Avatar(name, avatarUrl, size, brand, key = key) },
        modifier = Modifier.absoluteOffset(left.px + space.playerInfoOverX, space.playerInfoOverTop).width(width.px - space.playerInfoOverX - space.page),
        large = true, pictureSize = pictureSize,
    )
}

/**
 * Elapsed time, the seek bar and the total between [left] and [right] (mockup px); while seeking, the target time over
 * the thumb and the [storyboard] frame above it. [beside] uses the beside-the-chat margins and times, else the ones
 * over the video.
 */
@Composable
internal fun SeekRow(
    left: Int,
    right: Int,
    beside: Boolean,
    time: PlaybackTime,
    target: Long?,
    onTarget: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    storyboard: Storyboard?,
    barFocus: FocusRequester,
    playing: Boolean,
) {
    val space = XtraTheme.space
    val size = XtraTheme.size
    val typography = MaterialTheme.typography
    val positionMs = time.positionMs
    val durationMs = time.durationMs
    val width = right - left
    val margin = if (beside) space.playerMargin else space.page
    val slot = if (beside) size.barTimeBeside else size.barTimeOver
    val end = if (beside) size.barTimeBeside else size.barEndOver
    val gap = if (beside) space.barGapTight else space.barGap
    val top = if (beside) space.playerBarBeside else space.playerBarOver
    val style = if (beside) typography.bodySmall else typography.bodyMedium
    val barX = left.px + margin + slot
    val barWidth = width.px - margin * 2 - slot - gap - end
    Box(Modifier.absoluteOffset(left.px + margin, top).width(slot).height(size.barHeight), contentAlignment = Alignment.CenterStart) {
        Text(formatDuration((target ?: positionMs) / 1_000), style = style, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
    SeekBar(
        positionMs = positionMs, durationMs = durationMs, target = target, width = barWidth,
        onTarget = onTarget, onSeek = onSeek, onPlayPause = onPlayPause,
        modifier = Modifier.absoluteOffset(barX, top).focusRequester(barFocus), moving = playing,
    )
    if (durationMs > 0) {
        Box(Modifier.absoluteOffset(barX + barWidth + gap, top).width(end).height(size.barHeight), contentAlignment = Alignment.CenterStart) {
            Text(formatDuration(durationMs / 1_000), style = style, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1)
        }
    }
    if (target != null && durationMs > 0) {
        val thumbX = barX + barWidth * (target.toFloat() / durationMs).coerceIn(0f, 1f)
        // The time over the thumb (a chip: its line and the chip's padding), then the preview over it, each a gap apart.
        val bubble = with(LocalDensity.current) { typography.labelMedium.lineHeight.toDp() } + space.chipY * 2
        val bubbleTop = top - space.seekGap - bubble
        if (storyboard != null) {
            val previewLeft = (thumbX - size.previewWidth / 2).coerceIn(left.px + space.seekGap, right.px - space.seekGap - size.previewWidth)
            SeekPreview(storyboard, target, Modifier.absoluteOffset(previewLeft, bubbleTop - space.seekGap - size.previewHeight))
        }
        Text(
            formatDuration(target / 1_000), style = typography.labelMedium, color = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier.centredOn(thumbX, bubbleTop)
                .background(MaterialTheme.colorScheme.inverseSurface, MaterialTheme.shapes.small).padding(horizontal = space.chipX, vertical = space.chipY),
        )
    }
}

/** Centred on [x] whatever its own width, with its top at [y]. */
private fun Modifier.centredOn(x: Dp, y: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints(maxHeight = constraints.maxHeight))
    layout(0, 0) { placeable.place(x.roundToPx() - placeable.width / 2, y.roundToPx()) }
}

/** The Info panel of a past broadcast or a clip: its title, [meta], and the way to its channel. */
@Composable
internal fun OnDemandInfoPanel(title: String?, meta: String, login: String, onChannel: (login: String) -> Unit, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    SidePanel(stringResource(R.string.player_info), modifier, text = true) {
        // The same lines as the live Info panel: 12 between them, 8 to the button.
        Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.infoLines)) {
            if (!title.isNullOrEmpty()) Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PillButton(stringResource(R.string.player_channel), { onChannel(login) }, Modifier.focusRequester(focus))
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/**
 * The end screen of a past broadcast and of a clip (mockups "Past broadcast — ended" and "Clip — ended"): the message
 * block from `ended-top`, the two buttons `ended-actions-gap` under its last line, [first] focused.
 */
@Composable
internal fun OnDemandEnded(@DrawableRes icon: Int, title: String, body: String, first: Pair<String, () -> Unit>, second: Pair<String, () -> Unit>) {
    val focus = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).absoluteOffset(y = XtraTheme.space.endedTop)) {
        StateMessage(title, body, content = { StateIcon(icon) })
        Row(
            Modifier.fillMaxWidth().padding(top = XtraTheme.space.endedActionsGap),
            horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel, Alignment.CenterHorizontally),
        ) {
            PillButton(first.first, first.second, Modifier.focusRequester(focus))
            PillButton(second.first, second.second)
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/**
 * A video that cannot play: subscribers only, or it failed. Back is the way on, except when [onRetry] is given: then Try
 * again, the design system's, takes the focus (Back still leaves).
 */
@Composable
internal fun VodMessage(icon: Int, title: String, body: String, onLeave: () -> Unit, onRetry: (() -> Unit)? = null) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        FocusedMessage(
            title, icon, body = body,
            action = stringResource(if (onRetry != null) DesignR.string.designsystem_more_retry else R.string.vod_back),
            onAction = onRetry ?: onLeave, actionSize = PillButtonSize.Regular,
        )
    }
}

/** ⏯: Play while paused, Pause while playing: the group's first, icon-only button. */
@Composable
internal fun playPause(paused: Boolean, onPlayPause: () -> Unit) = GroupButton(
    if (paused) DesignR.drawable.ic_play else DesignR.drawable.ic_pause, null,
    stringResource(if (paused) R.string.player_play else R.string.player_pause), id = "play", onClick = onPlayPause,
)
