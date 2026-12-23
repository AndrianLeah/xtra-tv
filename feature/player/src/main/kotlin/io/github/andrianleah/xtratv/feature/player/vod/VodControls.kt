package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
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
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.Storyboard
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.qualityLabel
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.feature.player.chat.VideoFrame
import io.github.andrianleah.xtratv.feature.player.shared.BesideControls
import io.github.andrianleah.xtratv.feature.player.shared.BottomScrim
import io.github.andrianleah.xtratv.feature.player.shared.OverInfo
import io.github.andrianleah.xtratv.feature.player.shared.Panel
import io.github.andrianleah.xtratv.feature.player.shared.PlaybackTime
import io.github.andrianleah.xtratv.feature.player.shared.ScrimUnderTheBar
import io.github.andrianleah.xtratv.feature.player.shared.SeekRow
import io.github.andrianleah.xtratv.feature.player.shared.playPause
import io.github.andrianleah.xtratv.feature.player.shared.speedLabel
import java.time.Instant

/**
 * "2 days ago · 18K views"; [withKind], "Past broadcast · 2 days ago · 18K views": the Info panel says what the video
 * is, the controls leave it to their badge.
 */
@Composable
internal fun vodMeta(details: VideoDetails?, now: Instant, withKind: Boolean): String {
    val locale = LocalConfiguration.current.locales[0]
    val video = details?.video
    return listOfNotNull(
        if (withKind) stringResource(R.string.vod_past_broadcast) else null,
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
 * the video, as live streams do; they keep to [clear], what the chat leaves of the video. The bar is a wave while the
 * video is [moving].
 */
@Composable
internal fun VodControls(
    details: VideoDetails?,
    login: String,
    beside: Boolean,
    clear: VideoFrame,
    time: PlaybackTime,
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
    moving: Boolean,
    hasChapters: Boolean = false,
) {
    val now = remember { Instant.now() }
    val video = details?.video
    val name = video?.channelName ?: login
    val brand = brandColor(details?.colorHex)
    val meta = vodMeta(details, now, withKind = false)
    val left = clear.x
    val right = clear.x + clear.width
    val barFocus = remember { FocusRequester() }

    val space = XtraTheme.space
    val videoWidth = right - left
    Box(Modifier.fillMaxSize()) {
        if (beside) {
            ScrimUnderTheBar(clear)
        } else {
            BottomScrim()
            PastBroadcastBadge(Modifier.absoluteOffset(left.px + space.page, space.playerBadgeTop))
            OverInfo(left, right, name, details?.avatarUrl, brand, video?.title, meta, key = video?.channelLogin ?: login)
        }
        SeekRow(left, right, beside, time, target, onTarget, onSeek, onPlayPause, storyboard, barFocus, playing = moving)

        val qualityLabel = selected?.let { qualityLabel(it, qualities) } ?: stringResource(R.string.player_quality_auto)
        val chat = stringResource(R.string.player_chat)
        val buttons = listOfNotNull(
            playPause(paused, onPlayPause),
            GroupButton(DesignR.drawable.ic_chat, chat, chat, id = "chat") { onOpen(Panel.Chat) },
            GroupButton(DesignR.drawable.ic_quality, qualityLabel, stringResource(R.string.player_quality), id = "quality") { onOpen(Panel.Quality) },
            GroupButton(DesignR.drawable.ic_speed, speedLabel(speed, LocalConfiguration.current.locales[0]), stringResource(R.string.player_speed), id = "speed") { onOpen(Panel.Speed) },
            if (hasChapters) stringResource(R.string.player_chapters).let { chapters -> GroupButton(DesignR.drawable.ic_chapters, chapters, chapters, id = "chapters") { onOpen(Panel.Chapters) } } else null,
            GroupButton(DesignR.drawable.ic_info, null, stringResource(R.string.player_info), id = "info") { onOpen(Panel.Info) },
        )
        if (beside) {
            // The badge and the title above the video; the picture and the name, then the group, in the band under it.
            BesideControls(
                clear,
                title = {
                    // The title follows the badge, which is longer in Italian ("TRASMISSIONE PASSATA").
                    PastBroadcastBadge(Modifier)
                    if (video != null) {
                        Text(video.title, style = MaterialTheme.typography.bodyMedium, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                info = { modifier ->
                    PlayerInfo(name, meta, null, picture = { size -> Avatar(name, details?.avatarUrl, size, brand, key = video?.channelLogin ?: login) }, modifier = modifier, detailsCount = true)
                },
                buttons = { ButtonGroup(buttons) },
            )
        } else {
            Box(Modifier.absoluteOffset(left.px, space.playerButtonsOver).width(videoWidth.px), contentAlignment = Alignment.TopCenter) { ButtonGroup(buttons) }
        }
        LaunchedEffect(panel) { if (panel == Panel.None) barFocus.requestFocus() }
    }
}
