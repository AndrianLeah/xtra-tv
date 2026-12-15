package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.ButtonGroup
import io.github.andrianleah.xtratv.core.designsystem.GroupButton
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.Storyboard
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.qualityLabels
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.Panel
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.VideoFrame
import java.time.Instant
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.feature.player.ControlsToolbar

/** "Past broadcast · 2 days ago · 18K views". */
@Composable
internal fun vodMeta(details: VideoDetails?, now: Instant): String {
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
 * and the video, the seek row, and the group ⏯ · Chat · quality · Info. [beside] lays them in the black bars around
 * the video, as live streams do.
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
    val barFocus = remember { FocusRequester() }

    Box(Modifier.fillMaxSize()) {
        if (beside) {
            // The title follows the badge, which is longer in Italian ("TRASMISSIONE PASSATA").
            Row(
                Modifier.absoluteOffset((left + 56).px, 44.px).width((right - left - 116).px),
                horizontalArrangement = Arrangement.spacedBy(24.px),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PastBroadcastBadge(Modifier)
                if (video != null) {
                    Text(video.title, style = XtraType.body(24), color = XtraColors.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Avatar(name, details?.avatarUrl, size = 84, brand = brand, key = video?.channelLogin ?: login, modifier = Modifier.absoluteOffset((left + 48).px, 988.px))
            Column(Modifier.absoluteOffset((left + 152).px, 986.px).width(700.px)) {
                Text(name, style = XtraType.display(34), color = XtraColors.Text, maxLines = 1)
                Text(meta, style = XtraType.body(20), color = XtraColors.Meta, maxLines = 1)
            }
        } else {
            BottomScrim()
            PastBroadcastBadge(Modifier.absoluteOffset((left + 116).px, 72.px))
            OverInfo(left, right, name, details?.avatarUrl, brand, video?.title, meta, key = video?.channelLogin ?: login)
        }
        SeekRow(left, right, beside, positionMs, durationMs, target, onTarget, onSeek, onPlayPause, storyboard, barFocus, playing = !paused)

        val qualityLabel = selected?.let { qualityLabels(qualities)[qualities.indexOf(it).coerceAtLeast(0)] } ?: stringResource(R.string.player_quality_auto)
        val chat = stringResource(R.string.player_chat)
        val buttons = listOf(
            playPause(paused, large = !beside, onPlayPause),
            GroupButton(DesignR.drawable.ic_chat, chat, chat) { onOpen(Panel.Chat) },
            GroupButton(DesignR.drawable.ic_quality, qualityLabel, stringResource(R.string.player_quality)) { onOpen(Panel.Quality) },
            GroupButton(DesignR.drawable.ic_info, null, stringResource(R.string.player_info)) { onOpen(Panel.Info) },
        )
        if (beside) {
            val end = (if (chatSide == ChatSide.Right) chatWidth else 0) + 56
            ButtonGroup(buttons, Modifier.align(Alignment.TopEnd).padding(top = 988.px, end = end.px))
        } else {
            Box(Modifier.absoluteOffset(left.px, 938.px).width((right - left).px), contentAlignment = Alignment.TopCenter) { ControlsToolbar(buttons) }
        }
        LaunchedEffect(panel) { if (panel == Panel.None) runCatching { barFocus.requestFocus() } }
    }
}

/** ⏯: Play while paused, Pause while playing; [large] over the video, where there is room. */
@Composable
internal fun playPause(paused: Boolean, large: Boolean, onPlayPause: () -> Unit) = GroupButton(
    if (paused) DesignR.drawable.ic_play else DesignR.drawable.ic_pause, null,
    stringResource(if (paused) R.string.player_play else R.string.player_pause), large = large, onClick = onPlayPause,
)
