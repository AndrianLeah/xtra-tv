package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.SidePanel
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.Storyboard
import io.github.andrianleah.xtratv.feature.player.R
import kotlin.math.roundToInt

// What past broadcasts and clips share on screen: the seek row, the channel and video over the video, the Info panel.

/** The dark gradient under the controls over the video (mockups: 640 px tall, to 90 % black). */
@Composable
internal fun BoxScope.BottomScrim() {
    Box(
        Modifier.align(Alignment.BottomStart).fillMaxWidth().height(640.px)
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f)))),
    )
}

/** Avatar, channel, title and [meta] over the video, between [left] and [right] (mockup: avatar 96 at x 116, y 690). */
@Composable
internal fun OverInfo(left: Int, right: Int, name: String, avatarUrl: String?, brand: Color, title: String?, meta: String, key: String) {
    Avatar(name, avatarUrl, size = 108, brand = brand, key = key, modifier = Modifier.absoluteOffset((left + 110).px, 684.px))
    Column(Modifier.absoluteOffset((left + 236).px, 680.px).width((right - left - 472).px)) {
        Text(name, style = XtraType.display(48), color = XtraColors.Text, maxLines = 1)
        if (!title.isNullOrEmpty()) {
            Text(title, style = XtraType.body(24), color = XtraColors.Text.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(meta, style = XtraType.body(22), color = XtraColors.Meta, maxLines = 1, modifier = Modifier.padding(top = 6.px))
    }
}

/**
 * Elapsed time, the seek bar and the total between [left] and [right]; while seeking, the target time over the thumb
 * and the [storyboard] frame above it. [beside] uses the beside-the-chat sizes (bar at y 940), else over the video
 * (y 873).
 */
@Composable
internal fun SeekRow(
    left: Int,
    right: Int,
    beside: Boolean,
    positionMs: Long,
    durationMs: Long,
    target: Long?,
    onTarget: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    storyboard: Storyboard?,
    barFocus: FocusRequester,
    playing: Boolean,
) {
    val barX = left + if (beside) 150 else 236
    val barY = if (beside) 940 else 873
    val barWidth = right - left - if (beside) 310 else 472
    val timeSize = if (beside) 22 else 24
    Text(
        formatDuration((target ?: positionMs) / 1_000), style = XtraType.body(timeSize), color = XtraColors.Text,
        modifier = Modifier.absoluteOffset((left + if (beside) 56 else 116).px, (barY + 4).px),
    )
    SeekBar(
        positionMs = positionMs, durationMs = durationMs, target = target, width = barWidth,
        onTarget = onTarget, onSeek = onSeek, onPlayPause = onPlayPause,
        modifier = Modifier.absoluteOffset(barX.px, barY.px).focusRequester(barFocus), moving = playing,
    )
    if (durationMs > 0) {
        Text(
            formatDuration(durationMs / 1_000), style = XtraType.body(timeSize), color = XtraColors.Meta,
            modifier = Modifier.absoluteOffset((right - if (beside) 150 else 216).px, (barY + 4).px),
        )
    }
    if (target != null && durationMs > 0) {
        val thumbX = barX + (barWidth * (target.toFloat() / durationMs).coerceIn(0f, 1f)).roundToInt()
        if (storyboard != null) {
            SeekPreview(storyboard, target, Modifier.absoluteOffset((thumbX - 160).coerceIn(left + 16, right - 336).px, (barY - 257).px))
        }
        Box(Modifier.absoluteOffset((thumbX - 100).px, (barY - 61).px).width(200.px), contentAlignment = Alignment.TopCenter) {
            Text(
                formatDuration(target / 1_000), style = XtraType.label(20), color = XtraColors.OnLight,
                modifier = Modifier.background(XtraColors.Text, RoundedCornerShape(10.px)).padding(horizontal = 12.px, vertical = 4.px),
            )
        }
    }
}

/** The Info panel of a past broadcast or a clip: its title, [meta], and the way to its channel. */
@Composable
internal fun OnDemandInfoPanel(title: String?, meta: String, login: String, onChannel: (login: String) -> Unit, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    SidePanel(stringResource(R.string.player_info), modifier) {
        if (!title.isNullOrEmpty()) Text(title, style = XtraType.body(26), color = XtraColors.Text)
        Text(meta, style = XtraType.body(24), color = XtraColors.Secondary)
        PillButton(stringResource(R.string.player_channel), { onChannel(login) }, Modifier.padding(top = 12.px).focusRequester(focus))
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
