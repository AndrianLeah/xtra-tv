package io.github.andrianleah.xtratv.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.ButtonGroup
import io.github.andrianleah.xtratv.core.designsystem.FollowButton
import io.github.andrianleah.xtratv.core.designsystem.FollowButtonSize
import io.github.andrianleah.xtratv.core.designsystem.GroupButton
import io.github.andrianleah.xtratv.core.designsystem.LiveBadge
import io.github.andrianleah.xtratv.core.designsystem.PlayerInfo
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatUptime
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.qualityLabels
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.ChatWidth
import io.github.andrianleah.xtratv.feature.player.chat.VideoFrame
import io.github.andrianleah.xtratv.feature.player.chat.clearOfChat
import io.github.andrianleah.xtratv.feature.player.chat.videoTop
import io.github.andrianleah.xtratv.feature.player.vod.BottomScrim
import io.github.andrianleah.xtratv.feature.player.vod.ScrimUnderTheBar
import io.github.andrianleah.xtratv.feature.player.vod.OverInfo
import io.github.andrianleah.xtratv.core.designsystem.rememberTickingNow
import io.github.andrianleah.xtratv.core.model.toInstantOrNull

// The stream info and the controls pill, laid out for each chat position.
/** Stream info and the controls pill, over a bottom scrim (mockup "Player · chat over video, solid"). */
/** Where the stream info and the pill go: in the black bars beside the chat, or over the video. */
internal enum class ControlsLayout { Beside, OverWithChat, Full }

@Composable
internal fun Controls(
    info: LiveStream?,
    login: String,
    qualities: List<Quality>,
    selected: Quality?,
    panel: Panel,
    layout: ControlsLayout,
    chatSide: ChatSide,
    chatWidth: Int,
    onOpen: (Panel) -> Unit,
    live: LiveBarState = LiveBarState(),
    zap: ZapArrowsState = ZapArrowsState(),
    /** The heart after Info: shown only live, once Twitch has said whether this person follows the channel. */
    follow: FollowState = FollowState.Hidden,
    onFollow: () -> Unit = {},
    /** The pill's first action, where the focus starts. */
    first: FocusRequester = remember { FocusRequester() },
) {
    val locale = LocalConfiguration.current.locales[0]
    val now by rememberTickingNow()
    val startedAt = info?.startedAt.toInstantOrNull()
    val brand = brandColor(info?.colorHex)
    val shown = info ?: LiveStream(login, login, login, null, "", null, 0, null, null)
    val meta = listOfNotNull(
        shown.category,
        info?.let { stringResource(R.string.player_viewers, formatViewers(it.viewers, locale)) },
        formatUptime(startedAt, now).takeIf { it.isNotEmpty() },
    ).joinToString("  ·  ")
    val space = XtraTheme.space
    val beside = layout == ControlsLayout.Beside
    // The video's own edges (mockup px): beside, the black bars; over, the screen less the chat where it lies on it.
    val clear = clearOfChat(beside, chatShown = layout != ControlsLayout.Full, chatSide, chatWidth)
    val left = clear.x
    val videoRight = clear.x + clear.width
    val videoWidth = videoRight - left
    val chatEdge = clear.chatOnTheRight
    Box(Modifier.fillMaxSize()) {
        if (beside) {
            ScrimUnderTheBar(clear)
            BesideTitleRow(clear) {
                // The design's slot for "LIVE"; a longer mark ("В ЭФИРЕ") moves the title.
                Box(Modifier.widthIn(min = XtraTheme.size.barTimeBeside - space.playerTitleGap)) { LiveBadge() }
                if (shown.title.isNotEmpty()) {
                    Text(shown.title, style = MaterialTheme.typography.bodyMedium, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            BottomScrim()
            LiveBadge(Modifier.absoluteOffset(left.px + space.page, space.playerBadgeTop))
            OverInfo(left, videoRight, shown.displayName, shown.avatarUrl, brand, shown.title, meta, key = login, pictureSize = XtraTheme.size.pictureMedium)
        }
        // Mockups "Player — live bar: …": the bar row above the controls, as on past broadcasts.
        val barFocus = remember { FocusRequester() }
        val margin = if (beside) space.playerMargin else space.page
        val barLeft = left.px + margin
        val barRight = videoRight.px - margin
        // The arrows stand at the same margins as the bar; with the chat hidden, at the file's own.
        val full = layout == ControlsLayout.Full
        ZapArrows(zap, start = if (full) space.zapMarginStart else barLeft, end = if (full) space.zapMarginEnd else chatEdge.px + margin)
        LiveBar(
            position = live.position, behindMs = live.behindMs, positionMs = live.positionMs, durationMs = live.durationMs,
            uptimeMs = startedAt?.let { java.time.Duration.between(it, now).toMillis().coerceAtLeast(0) },
            canRewind = live.canRewind, onRewind = live.onRewind, onSeek = live.onSeek, onBackToLive = live.onBackToLive,
            barFocus = barFocus, beside = beside, playing = live.playing,
            modifier = Modifier.absoluteOffset(barLeft, if (beside) space.playerBarBeside else space.playerBarOver).size(barRight - barLeft, XtraTheme.size.barHeight),
        )
        val qualityLabel = selected?.let { qualityLabels(qualities)[qualities.indexOf(it).coerceAtLeast(0)] } ?: stringResource(R.string.player_quality_auto)
        val chat = stringResource(R.string.player_chat)
        val buttons = listOf(
            GroupButton(DesignR.drawable.ic_chat, chat, chat, Modifier.focusRequester(first)) { onOpen(Panel.Chat) },
            GroupButton(DesignR.drawable.ic_quality, qualityLabel, stringResource(R.string.player_quality)) { onOpen(Panel.Quality) },
            GroupButton(DesignR.drawable.ic_info, null, stringResource(R.string.player_info)) { onOpen(Panel.Info) },
        )
        val heartFocus = remember { FocusRequester() }
        val heart: @Composable () -> Unit = {
            if (follow is FollowState.Shown) {
                // Keyed by the channel: another channel's state never plays the press burst.
                key(follow.channelId) {
                    FollowButton(follow.followed, follow.working, follow.failed, onFollow, Modifier.focusRequester(heartFocus), size = FollowButtonSize.Icon)
                }
            }
        }
        when (layout) {
            // The picture and the name, then the buttons: both centred in the band under the video.
            ControlsLayout.Beside -> BesideInfoAndButtons(
                left, videoRight,
                info = { modifier -> PlayerInfo(shown.displayName, meta, null, picture = { size -> Avatar(shown.displayName, shown.avatarUrl, size, brand, key = login) }, modifier = modifier) },
                buttons = { Row(horizontalArrangement = Arrangement.spacedBy(space.group), verticalAlignment = Alignment.CenterVertically) { ButtonGroup(buttons); heart() } },
            )
            ControlsLayout.OverWithChat -> ControlsToolbar(buttons, Modifier.align(Alignment.TopEnd).absoluteOffset(y = space.playerControlsOver).padding(end = chatEdge.px + space.page - space.toolbar), trailing = heart)
            ControlsLayout.Full -> ControlsToolbar(buttons, Modifier.align(Alignment.TopCenter).absoluteOffset(y = space.playerControlsOver), trailing = heart)
        }
        // When a panel closes, or the bar changes: behind live the bar takes the focus, as on past broadcasts; live, the
        // pill's first action does. After the unfollow question, whatever the answer, the heart has it again.
        val behind = live.position is LivePosition.Behind
        var asked by remember { mutableStateOf(false) }
        LaunchedEffect(panel, behind) {
            if (panel == Panel.None) (if (asked && follow is FollowState.Shown) heartFocus else if (behind) barFocus else first).requestFocus()
            asked = panel == Panel.Unfollow
        }
    }
}

/**
 * Beside the chat, the badge and the title in the black band above the video (mockup "Player · chat beside video"), at
 * [titleRowTop], so the row never lies over the video. [video] is the video's frame beside the chat, in mockup px. Live
 * streams and past broadcasts place it the same way.
 */
@Composable
internal fun BesideTitleRow(video: VideoFrame, content: @Composable RowScope.() -> Unit) {
    val space = XtraTheme.space
    // Beside the chat, the column takes the width the video leaves. The badge is the row's tallest item: the title's
    // line is lower, and is centred on it.
    Row(
        Modifier.absoluteOffset(video.x.px + space.playerMargin, titleRowTop(chatWidth = 1920 - video.width))
            .width(video.width.px - space.page).heightIn(min = XtraTheme.size.liveBadge).testTag("title-row"),
        horizontalArrangement = Arrangement.spacedBy(space.playerTitleGap), verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

/**
 * The top of the [BesideTitleRow] and of its badge, beside a chat [chatWidth] mockup px wide: the file's 44 beside the
 * normal chat, the badge centred in the band above the video beside the narrow and the wide one (frames 73 and 74). The
 * ad chips follow it.
 */
@Composable
internal fun titleRowTop(chatWidth: Int): Dp {
    val band = videoTop(chatWidth)
    return if (chatWidth == ChatWidth.Normal.px) XtraTheme.space.playerTitleTop else (band.px - XtraTheme.size.liveBadge) / 2
}

/** What the live bar shows and does; the default is a stream that is live with no recording to rewind into. */
internal data class LiveBarState(
    val position: LivePosition = LivePosition.Live,
    val behindMs: Long = 0,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val canRewind: Boolean = false,
    val playing: Boolean = true,
    val onRewind: (Long) -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onBackToLive: () -> Unit = {},
)

/** The controls' group over a video: on a dark toolbar, so it reads on any picture. */
@Composable
internal fun ControlsToolbar(buttons: List<GroupButton>, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerLow, CircleShape).padding(XtraTheme.space.toolbar)) {
        Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.group), verticalAlignment = Alignment.CenterVertically) {
            ButtonGroup(buttons)
            trailing()
        }
    }
}

/**
 * Beside the chat, in the band under the video: the info (given the room the buttons leave) and the buttons, one centre
 * line. [left] and [right] are the video's edges (mockup px).
 */
@Composable
internal fun BesideInfoAndButtons(left: Int, right: Int, modifier: Modifier = Modifier, info: @Composable (Modifier) -> Unit, buttons: @Composable () -> Unit) {
    val space = XtraTheme.space
    val width = right - left
    Row(
        modifier.absoluteOffset(left.px + space.playerInfoBeside, space.playerBand)
            .width(width.px - space.playerInfoBeside - space.playerMargin).height(XtraTheme.size.controlLarge),
        horizontalArrangement = Arrangement.spacedBy(space.playerTitleGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        info(Modifier.weight(1f))
        buttons()
    }
}
