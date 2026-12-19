package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.ButtonGroup
import io.github.andrianleah.xtratv.core.designsystem.GroupButton
import io.github.andrianleah.xtratv.core.designsystem.PlayerInfo
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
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
import io.github.andrianleah.xtratv.feature.player.BesideInfoAndButtons
import io.github.andrianleah.xtratv.feature.player.ControlsToolbar
import io.github.andrianleah.xtratv.feature.player.speedLabel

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
        stringResource(R.string.vod_badge), style = MaterialTheme.typography.labelMedium, color = XtraTheme.colors.onVideo,
        modifier = modifier.height(XtraTheme.size.liveBadge).background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.small)
            .padding(horizontal = XtraTheme.space.chipX).wrapContentHeight(Alignment.CenterVertically),
    )
}

/**
 * The VOD's controls (mockups "VOD — chat replay beside, controls shown" and "VOD — chat hidden: …"): the channel
 * and the video, the seek row, and the group ⏯ · Chat · quality · Speed · Chapters · Info (Chapters, icon and name, only when there are two or more). [beside] lays them in the black bars around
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
    speed: Float,
    panel: Panel,
    onOpen: (Panel) -> Unit,
    hasChapters: Boolean = false,
) {
    val now = remember { Instant.now() }
    val video = details?.video
    val name = video?.channelName ?: login
    val brand = brandColor(details?.colorHex)
    val meta = vodMeta(details, now)
    val left = if (beside) frame.x else if (chatShown && chatSide == ChatSide.Left) chatWidth else 0
    val right = if (beside) frame.x + frame.width else 1920 - if (chatShown && chatSide == ChatSide.Right) chatWidth else 0
    val barFocus = remember { FocusRequester() }

    val space = XtraTheme.space
    val videoWidth = right - left
    Box(Modifier.fillMaxSize()) {
        if (beside) {
            // The title follows the badge, which is longer in Italian ("TRASMISSIONE PASSATA").
            Row(
                Modifier.absoluteOffset(left.px + space.playerMargin, space.playerTitleTop).width(videoWidth.px - space.page),
                horizontalArrangement = Arrangement.spacedBy(space.playerTitleGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PastBroadcastBadge(Modifier)
                if (video != null) {
                    Text(video.title, style = MaterialTheme.typography.bodyMedium, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            BottomScrim()
            PastBroadcastBadge(Modifier.absoluteOffset(left.px + space.page, space.playerBadgeTop))
            OverInfo(left, right, name, details?.avatarUrl, brand, video?.title, meta, key = video?.channelLogin ?: login)
        }
        SeekRow(left, right, beside, positionMs, durationMs, target, onTarget, onSeek, onPlayPause, storyboard, barFocus, playing = !paused)

        val qualityLabel = selected?.let { qualityLabels(qualities)[qualities.indexOf(it).coerceAtLeast(0)] } ?: stringResource(R.string.player_quality_auto)
        val chat = stringResource(R.string.player_chat)
        val buttons = listOfNotNull(
            playPause(paused, onPlayPause),
            GroupButton(DesignR.drawable.ic_chat, chat, chat) { onOpen(Panel.Chat) },
            GroupButton(DesignR.drawable.ic_quality, qualityLabel, stringResource(R.string.player_quality)) { onOpen(Panel.Quality) },
            GroupButton(DesignR.drawable.ic_speed, speedLabel(speed, LocalConfiguration.current.locales[0]), stringResource(R.string.player_speed)) { onOpen(Panel.Speed) },
            if (hasChapters) stringResource(R.string.player_chapters).let { chapters -> GroupButton(DesignR.drawable.ic_chapters, chapters, chapters) { onOpen(Panel.Chapters) } } else null,
            GroupButton(DesignR.drawable.ic_info, null, stringResource(R.string.player_info)) { onOpen(Panel.Info) },
        )
        if (beside) {
            // The picture and the name, then the group: both centred in the band the large Pause fills.
            BesideInfoAndButtons(
                left, right, Modifier,
                info = { modifier ->
                    PlayerInfo(name, meta, null, picture = { size -> Avatar(name, details?.avatarUrl, size, brand, key = video?.channelLogin ?: login) }, modifier = modifier)
                },
                buttons = { ButtonGroup(buttons) },
            )
        } else {
            Box(Modifier.absoluteOffset(left.px, space.playerToolbarOver).width(videoWidth.px), contentAlignment = Alignment.TopCenter) { ControlsToolbar(buttons) }
        }
        LaunchedEffect(panel) { if (panel == Panel.None) barFocus.requestFocus() }
    }
}

/** ⏯: Play while paused, Pause while playing: the group's large, icon-only button. */
@Composable
internal fun playPause(paused: Boolean, onPlayPause: () -> Unit) = GroupButton(
    if (paused) DesignR.drawable.ic_play else DesignR.drawable.ic_pause, null,
    stringResource(if (paused) R.string.player_play else R.string.player_pause), large = true, onClick = onPlayPause,
)
