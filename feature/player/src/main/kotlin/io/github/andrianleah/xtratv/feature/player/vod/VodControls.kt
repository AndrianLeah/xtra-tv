package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.SidePanel
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.Storyboard
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.qualityLabels
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.Panel
import io.github.andrianleah.xtratv.feature.player.PillAction
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.VideoFrame
import java.time.Instant
import kotlin.math.roundToInt
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** "Past broadcast · 2 days ago · 18K views". */
@Composable
private fun vodMeta(details: VideoDetails?, now: Instant): String {
    val locale = LocalConfiguration.current.locales[0]
    val video = details?.video
    return listOfNotNull(
        stringResource(R.string.vod_past_broadcast),
        ageText(video?.createdAt, now),
        video?.let { stringResource(R.string.vod_views, formatViewers(it.views, locale)) },
    ).joinToString(" · ")
}

@Composable
private fun PastBroadcastBadge(modifier: Modifier) {
    Text(
        stringResource(R.string.vod_badge), style = XtraType.bold(20), color = Color.White,
        modifier = modifier.background(XtraColors.PastBadge, RoundedCornerShape(10.px)).padding(horizontal = 14.px, vertical = 6.px),
    )
}

/**
 * The VOD's controls (mockups "VOD — chat replay beside, controls shown" and "VOD — chat hidden: …"): the channel
 * and the video, the seek bar with elapsed and total time, the storyboard frame and target time while seeking, and
 * the pill ⏯ · Chat · quality · Info. [beside] lays them in the black bars around the video, as live streams do.
 */
@Composable
internal fun VodControls(
    details: VideoDetails?,
    login: String,
    beside: Boolean,
    frame: VideoFrame,
    chatShown: Boolean,
    chatSide: ChatSide,
    chatWidth: Int,
    positionMs: Long,
    durationMs: Long,
    target: Long?,
    onTarget: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
    paused: Boolean,
    onPlayPause: () -> Unit,
    storyboard: Storyboard?,
    qualities: List<Quality>,
    selected: Quality?,
    panel: Panel,
    onOpen: (Panel) -> Unit,
) {
    val now = remember { Instant.now() }
    val video = details?.video
    val name = video?.channelName ?: login
    val brand = brandColor(details?.colorHex)
    val meta = vodMeta(details, now)
    val left = if (beside) frame.x else if (chatShown && chatSide == ChatSide.Left) chatWidth else 0
    val right = if (beside) frame.x + frame.width else 1920 - if (chatShown && chatSide == ChatSide.Right) chatWidth else 0
    // Mockups: beside, the bar is 1130 wide at y 940 in a 1440 video; over the video, 1448 wide at y 873.
    val barX = left + if (beside) 150 else 236
    val barY = if (beside) 940 else 873
    val barWidth = right - left - if (beside) 310 else 472
    val timeSize = if (beside) 22 else 24
    val barFocus = remember { FocusRequester() }

    Box(Modifier.fillMaxSize()) {
        if (!beside) {
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().height(640.px)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f)))),
            )
        }
        if (beside) {
            PastBroadcastBadge(Modifier.absoluteOffset((left + 56).px, 44.px))
            if (video != null) {
                Text(
                    video.title, style = XtraType.body(24), color = XtraColors.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.absoluteOffset((left + 279).px, 46.px).width((right - left - 339).px),
                )
            }
            Avatar(name, details?.avatarUrl, size = 68, corner = 24f, brand = brand, modifier = Modifier.absoluteOffset((left + 56).px, 994.px))
            Column(Modifier.absoluteOffset((left + 144).px, 986.px).width(700.px)) {
                Text(name, style = XtraType.display(34), color = XtraColors.Text, maxLines = 1)
                Text(meta, style = XtraType.body(20), color = XtraColors.Meta, maxLines = 1)
            }
        } else {
            PastBroadcastBadge(Modifier.absoluteOffset((left + 116).px, 72.px))
            Avatar(name, details?.avatarUrl, size = 96, corner = 32f, brand = brand, modifier = Modifier.absoluteOffset((left + 116).px, 690.px))
            Column(Modifier.absoluteOffset((left + 236).px, 680.px).width((right - left - 472).px)) {
                Text(name, style = XtraType.display(48), color = XtraColors.Text, maxLines = 1)
                if (video != null) {
                    Text(video.title, style = XtraType.body(24), color = XtraColors.Text.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(meta, style = XtraType.body(22), color = XtraColors.Meta, maxLines = 1, modifier = Modifier.padding(top = 6.px))
            }
        }

        Text(
            formatDuration((target ?: positionMs) / 1_000), style = XtraType.body(timeSize), color = XtraColors.Text,
            modifier = Modifier.absoluteOffset((left + if (beside) 56 else 116).px, (barY + 4).px),
        )
        SeekBar(
            positionMs = positionMs, durationMs = durationMs, target = target, width = barWidth,
            onTarget = onTarget, onSeek = onSeek, onPlayPause = onPlayPause,
            modifier = Modifier.absoluteOffset(barX.px, barY.px).focusRequester(barFocus),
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

        val qualityLabel = selected?.let { qualityLabels(qualities)[qualities.indexOf(it).coerceAtLeast(0)] } ?: stringResource(R.string.player_quality_auto)
        val pill: @Composable (Modifier) -> Unit = { modifier ->
            Row(modifier.background(XtraColors.Toolbar, CircleShape).padding(8.px), horizontalArrangement = Arrangement.spacedBy(6.px)) {
                PillAction(
                    if (paused) DesignR.drawable.ic_play else DesignR.drawable.ic_pause, null,
                    stringResource(if (paused) R.string.player_play else R.string.player_pause), onClick = onPlayPause,
                )
                PillAction(DesignR.drawable.ic_chat, stringResource(R.string.player_chat), stringResource(R.string.player_chat)) { onOpen(Panel.Chat) }
                PillAction(DesignR.drawable.ic_quality, qualityLabel, stringResource(R.string.player_quality)) { onOpen(Panel.Quality) }
                PillAction(DesignR.drawable.ic_info, null, stringResource(R.string.player_info)) { onOpen(Panel.Info) }
            }
        }
        if (beside) {
            val pillEnd = (if (chatSide == ChatSide.Right) chatWidth else 0) + 51
            pill(Modifier.align(Alignment.TopEnd).padding(top = 984.px, end = pillEnd.px))
        } else {
            Box(Modifier.absoluteOffset(left.px, 968.px).width((right - left).px), contentAlignment = Alignment.TopCenter) { pill(Modifier) }
        }
        LaunchedEffect(panel) { if (panel == Panel.None) runCatching { barFocus.requestFocus() } }
    }
}

/** The Info panel of a past broadcast: its title, when and how watched, and the way to its channel. */
@Composable
internal fun VodInfoPanel(details: VideoDetails?, login: String, onChannel: (login: String) -> Unit, modifier: Modifier) {
    val now = remember { Instant.now() }
    val focus = remember { FocusRequester() }
    val meta = vodMeta(details, now)
    SidePanel(stringResource(R.string.player_info), modifier) {
        details?.video?.let { Text(it.title, style = XtraType.body(26), color = XtraColors.Text) }
        Text(meta, style = XtraType.body(24), color = XtraColors.Secondary)
        PillButton(stringResource(R.string.player_channel), { onChannel(login) }, Modifier.padding(top = 12.px).focusRequester(focus))
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
