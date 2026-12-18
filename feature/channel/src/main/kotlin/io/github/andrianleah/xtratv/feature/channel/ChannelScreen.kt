package io.github.andrianleah.xtratv.feature.channel

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.CardGrid
import io.github.andrianleah.xtratv.core.designsystem.ChoicePanel
import io.github.andrianleah.xtratv.core.designsystem.FollowButton
import io.github.andrianleah.xtratv.core.designsystem.LiveBadge
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScheduleRow
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.TabsWithPill
import io.github.andrianleah.xtratv.core.designsystem.UnfollowDialog
import io.github.andrianleah.xtratv.core.designsystem.VideoCard
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.choiceText
import io.github.andrianleah.xtratv.core.designsystem.clipKey
import io.github.andrianleah.xtratv.core.designsystem.enumChoiceGroup
import io.github.andrianleah.xtratv.core.designsystem.label
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.videoKey
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.twitch.FollowPress
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.twitch.pressed
import java.time.Instant
import java.time.ZoneId
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

@Composable
fun ChannelScreen(
    onWatchLive: (login: String) -> Unit,
    onVideo: (Video) -> Unit,
    onClip: (Clip) -> Unit,
    viewModel: ChannelViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val follow by viewModel.follow.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.refreshWatched()
        viewModel.refreshFollow()
        onStopOrDispose { }
    }
    ChannelContent(
        state = state,
        lastOpened = viewModel.lastOpened,
        onTab = viewModel::select,
        onVideoType = viewModel::chooseVideoType,
        onVideoOrder = viewModel::chooseVideoOrder,
        onPeriod = viewModel::choosePeriod,
        onWatchLive = { onWatchLive(state.login) },
        onVideo = { viewModel.opened(it.id); onVideo(it) },
        onClip = { viewModel.opened(it.slug); onClip(it) },
        onRetry = viewModel::retry,
        onMore = viewModel::more,
        onRetryMore = viewModel::retryMore,
        follow = follow,
        onFollow = viewModel::follow,
        onUnfollow = viewModel::unfollow,
        onRetryFollow = viewModel::retryFollow,
    )
}

/**
 * Mockups "Channel — live, videos", "Channel — offline, video focused", "Channel — clips", "Channel — Schedule, the next
 * streams, the first focused" and "Channel — Schedule, no schedule".
 */
@Composable
internal fun ChannelContent(
    state: ChannelState,
    lastOpened: String?,
    onTab: (ChannelTab) -> Unit,
    onPeriod: (ClipPeriod) -> Unit,
    onWatchLive: () -> Unit,
    onVideo: (Video) -> Unit,
    onClip: (Clip) -> Unit,
    onRetry: () -> Unit,
    onVideoType: (VideoType) -> Unit = {},
    onVideoOrder: (VideoOrder) -> Unit = {},
    follow: FollowState = FollowState.Hidden,
    onFollow: () -> Unit = {},
    onUnfollow: () -> Unit = {},
    onRetryFollow: () -> Unit = {},
    onMore: () -> Unit = {},
    onRetryMore: () -> Unit = {},
) {
    val space = XtraTheme.space
    when (val header = state.header) {
        HeaderState.Loading -> Bare { StreamGridSkeleton(top = listTop()) }
        HeaderState.Unknown -> Bare {
            StateMessage(
                title = stringResource(R.string.channel_unknown, state.login), body = "",
                modifier = Modifier.padding(top = space.stateTop), content = { StateIcon(DesignR.drawable.ic_search) },
            )
        }
        HeaderState.Unreachable -> Bare { Unreachable(onRetry, space.stateTop) }
        is HeaderState.Ready -> Page(header.page, state, lastOpened, onTab, onVideoType, onVideoOrder, onPeriod, onWatchLive, onVideo, onClip, onRetry, follow, onFollow, onUnfollow, onRetryFollow, onMore, onRetryMore)
    }
}

/** A page with no header yet or none to show (the channel is loading, unknown or did not load): no title, no navigation. */
@Composable
private fun Bare(content: @Composable BoxScope.() -> Unit) = ScreenScaffold(title = {}, navigation = {}, content = content)

/** Where the list's viewport starts under content-top: where the tabs and their pill end (the pill is taller than the tabs, centred on them), so the cards scroll under both. */
@Composable
private fun listTop(): Dp {
    val size = XtraTheme.size
    return XtraTheme.space.tabsTop + (size.tab + maxOf(size.tab, size.controlRegular)) / 2 + XtraTheme.space.gridTop
}

@Composable
private fun Page(
    page: ChannelPage,
    state: ChannelState,
    lastOpened: String?,
    onTab: (ChannelTab) -> Unit,
    onVideoType: (VideoType) -> Unit,
    onVideoOrder: (VideoOrder) -> Unit,
    onPeriod: (ClipPeriod) -> Unit,
    onWatchLive: () -> Unit,
    onVideo: (Video) -> Unit,
    onClip: (Clip) -> Unit,
    onRetry: () -> Unit,
    follow: FollowState,
    onFollow: () -> Unit,
    onUnfollow: () -> Unit,
    onRetryFollow: () -> Unit,
    onMore: () -> Unit,
    onRetryMore: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { Instant.now() }
    val watchFocus = remember { FocusRequester() }
    val tabsFocus = remember { FocusRequester() }
    val pillFocus = remember { FocusRequester() }
    var choosing by remember { mutableStateOf(false) }
    val followFocus = remember { FocusRequester() }
    var asking by rememberSaveable { mutableStateOf(false) }
    val space = XtraTheme.space
    // The list takes focus when it shows: at once on an offline channel or back from a video, and after picking a
    // tab, but not once the panel has opened: closing it puts the focus on the pill. A live channel starts on Watch live. Not saved with the
    // page: back from a video, the page is composed again and [lastOpened] decides.
    var listTakesFocus by remember(lastOpened) { mutableStateOf(page.live == null || lastOpened != null) }
    LaunchedEffect(Unit) { if (!listTakesFocus) watchFocus.requestFocus() }
    // After the question, Follow has the focus again, whatever the answer.
    var wasAsking by remember { mutableStateOf(false) }
    LaunchedEffect(asking) {
        if (!asking && wasAsking) followFocus.requestFocus()
        wasAsking = asking
    }

    Box(Modifier.fillMaxSize()) {
        ScreenScaffold(
            // The header is the page's title: the picture, then the name with what is live, the followers and the description.
            title = {
                val colors = MaterialTheme.colorScheme
                // One row with the button, which takes its width first: a long name or category is cut instead of going under it.
                Row(
                    Modifier.fillMaxWidth().padding(end = space.page).height(space.contentTop - space.titleTop),
                    horizontalArrangement = Arrangement.spacedBy(space.rowX),
                ) {
                    // The picture's bottom meets content-top; it rises above the title's row.
                    Avatar(
                        page.displayName, page.avatarUrl, size = XtraTheme.size.pictureXLarge, brand = brandColor(page.colorHex),
                        modifier = Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true), key = state.login,
                    )
                    // Taller than its slot, a line of a larger font is not cut: the room under it is the gap above the tabs.
                    Column(Modifier.weight(1f).wrapContentHeight(Alignment.Top, unbounded = true), verticalArrangement = Arrangement.spacedBy(space.group)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(space.titleBadge), verticalAlignment = Alignment.CenterVertically) {
                            Text(page.displayName, style = MaterialTheme.typography.displayMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            page.live?.let { live ->
                                Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(space.iconLabel), verticalAlignment = Alignment.CenterVertically) {
                                    LiveBadge()
                                    val viewers = formatViewers(live.viewers, locale)
                                    Text(
                                        live.category?.let { stringResource(R.string.channel_live_details, it, viewers) } ?: stringResource(R.string.channel_viewers, viewers),
                                        style = MaterialTheme.typography.bodyMedium, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        val followers = stringResource(R.string.channel_followers, formatViewers(page.followers, locale))
                        val lastLive = if (page.live == null) page.lastLiveAt?.let { ageText(it, now) } else null
                        Text(
                            if (lastLive != null) stringResource(R.string.channel_last_live, followers, lastLive) else followers,
                            style = MaterialTheme.typography.bodyMedium, color = XtraTheme.colors.onSurfaceMeta,
                        )
                        page.description?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(space.pills)) {
                        if (page.live != null) {
                            PillButton(stringResource(R.string.channel_watch_live), onWatchLive, Modifier.focusRequester(watchFocus), size = PillButtonSize.Large, icon = DesignR.drawable.ic_play)
                        }
                        if (follow is FollowState.Shown) {
                            // Keyed by the channel: another channel's state never plays the press burst.
                            key(follow.channelId) {
                                FollowButton(
                                    followed = follow.followed, working = follow.working, failed = follow.failed,
                                    onClick = {
                                        when (follow.pressed()) {
                                            FollowPress.Follow -> onFollow()
                                            FollowPress.Ask -> asking = true
                                            FollowPress.Retry -> onRetryFollow()
                                            FollowPress.Ignore -> Unit
                                        }
                                    },
                                    modifier = Modifier.focusRequester(followFocus),
                                )
                            }
                        }
                    }
                }
            },
            navigation = {},
        ) {
            TabsWithPill(
                labels = listOf(stringResource(R.string.channel_videos), stringResource(R.string.channel_clips), stringResource(R.string.channel_schedule)),
                selected = state.tab.ordinal,
                onSelect = { listTakesFocus = true; onTab(ChannelTab.entries[it]) },
                pill = when (state.tab) {
                    ChannelTab.Videos -> choiceText(stringResource(state.videoType.label), stringResource(state.videoOrder.label), languages = emptySet())
                    ChannelTab.Clips -> choiceText(stringResource(state.period.label), languages = emptySet())
                    ChannelTab.Schedule -> null
                },
                onPill = {
                    listTakesFocus = false
                    choosing = true
                },
                pillFocus = pillFocus,
                selectedFocus = tabsFocus,
                modifier = Modifier.padding(start = space.page, top = space.tabsTop),
            )

            // No highlights or no uploads says so, as a category's page does: only past broadcasts have a word of their own.
            val noVideos = stringResource(if (state.videoType == VideoType.Archive) R.string.channel_no_videos else R.string.channel_no_videos_of_kind)
            when (state.tab) {
                ChannelTab.Videos -> TabList(state.videos, DesignR.drawable.ic_video, noVideos, "", listTakesFocus, tabsFocus, onRetry) { videos, more ->
                    CardGrid(videos, key = { videoKey(it.id) }, focusKey = lastOpened?.let(::videoKey), takeFocus = listTakesFocus, top = listTop(),
                        more = more, onMore = onMore, moreFailed = stringResource(R.string.channel_more_failed_videos), onRetryMore = onRetryMore,
                    ) { video, modifier ->
                        VideoCard(
                            title = video.title,
                            meta = stringResource(R.string.channel_views, formatViewers(video.views, locale)),
                            previewUrl = video.previewUrl,
                            duration = formatDuration(video.lengthSeconds.toLong()),
                            age = ageText(video.createdAt, now),
                            watched = state.watched[video.id],
                            brandHex = page.colorHex,
                            onClick = { onVideo(video) },
                            modifier = modifier,
                        )
                    }
                }
                ChannelTab.Clips -> TabList(state.clips, DesignR.drawable.ic_clip, stringResource(R.string.channel_no_clips), "", listTakesFocus, tabsFocus, onRetry) { clips, more ->
                    CardGrid(clips, key = { clipKey(it.slug) }, focusKey = lastOpened?.let(::clipKey), takeFocus = listTakesFocus, top = listTop(),
                        more = more, onMore = onMore, moreFailed = stringResource(R.string.channel_more_failed_clips), onRetryMore = onRetryMore,
                    ) { clip, modifier ->
                        val views = formatViewers(clip.views, locale)
                        VideoCard(
                            title = clip.title,
                            meta = clip.clipper?.let { stringResource(R.string.channel_clipped_by, it, views) } ?: stringResource(R.string.channel_views, views),
                            previewUrl = clip.thumbnailUrl,
                            duration = formatDuration(clip.durationSeconds.toLong()),
                            age = null,
                            watched = null,
                            brandHex = page.colorHex,
                            onClick = { onClip(clip) },
                            modifier = modifier,
                        )
                    }
                }
                ChannelTab.Schedule -> TabList(
                    state.schedule, DesignR.drawable.ic_video,
                    stringResource(R.string.channel_schedule_none, page.displayName), stringResource(R.string.channel_schedule_none_body),
                    listTakesFocus, tabsFocus, onRetry,
                    // One short question, and no cards to stand for while it is asked: nothing shows until Twitch answers.
                    loading = {},
                ) { segments, _ -> ScheduleList(segments, page.colorHex, listTakesFocus, onWatchLive.takeIf { page.live != null }) }
            }
            if (asking && follow is FollowState.Shown) {
                UnfollowDialog(page.displayName, onConfirm = { asking = false; onUnfollow() }, onCancel = { asking = false })
            }
        }
        if (choosing) {
            val closePanel = {
                pillFocus.requestFocus()
                choosing = false
            }
            val panel = Modifier.align(Alignment.TopEnd)
            when (state.tab) {
                ChannelTab.Videos -> ChoicePanel(
                    stringResource(R.string.channel_videos),
                    listOf(
                        enumChoiceGroup(DesignR.string.designsystem_type, TYPE, VideoType.entries, state.videoType, { it.label }, onVideoType),
                        enumChoiceGroup(DesignR.string.designsystem_order, VIDEO_ORDER, VideoOrder.entries, state.videoOrder, { it.label }, onVideoOrder),
                    ),
                    closePanel, panel,
                )
                ChannelTab.Clips -> ChoicePanel(
                    stringResource(R.string.channel_clips),
                    listOf(enumChoiceGroup(DesignR.string.designsystem_period, PERIOD, ClipPeriod.entries, state.period, { it.label }, onPeriod)),
                    closePanel, panel,
                )
                // Schedule has no pill, so no panel.
                ChannelTab.Schedule -> Unit
            }
        }
    }
}

/** A tab's list: [loading] while it loads, [ready] with its items, the message [emptyTitle] and [emptyBody] when it has none, the page's failure when it failed. */
@Composable
private fun <T> TabList(
    state: Paged<T>,
    emptyIcon: Int,
    emptyTitle: String,
    emptyBody: String,
    takeFocus: Boolean,
    tabsFocus: FocusRequester,
    onRetry: () -> Unit,
    loading: @Composable () -> Unit = { StreamGridSkeleton(top = listTop()) },
    ready: @Composable (List<T>, More) -> Unit,
) {
    when (state) {
        Paged.Loading -> loading()
        is Paged.Ready -> ready(state.items, state.more)
        Paged.Empty -> {
            StateMessage(
                title = emptyTitle, body = emptyBody,
                modifier = Modifier.padding(top = XtraTheme.space.stateList), content = { StateIcon(emptyIcon) },
            )
            // Nothing to focus below: focus stays on the tabs, so Right still reaches the other one.
            LaunchedEffect(Unit) { if (takeFocus) tabsFocus.requestFocus() }
        }
        Paged.Unreachable -> Unreachable(onRetry, XtraTheme.space.stateList)
    }
}

/**
 * Mockup "Channel — Schedule, the next streams, the first focused": the next streams, one row each in one group, in a
 * list that starts where the grids do and scrolls under the tabs. The first row takes the focus as a grid's first card
 * does, when the list shows and [takeFocus] is true; Up from it goes back to the tabs. OK on the stream under way opens
 * it, as Watch live does, when the channel is live ([onWatchLive] is not null); any other row does nothing when pressed.
 */
@Composable
private fun ScheduleList(segments: List<ScheduleSegment>, colorHex: String?, takeFocus: Boolean, onWatchLive: (() -> Unit)?) {
    val space = XtraTheme.space
    val locale = LocalConfiguration.current.locales[0]
    val now = remember(segments) { Instant.now() }
    val today = stringResource(R.string.channel_schedule_today)
    // The TV's own clock setting, not only its language's habit: an American TV set to 24 hours shows 21:00.
    val use24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val list = rememberLazyListState()
    val first = remember { FocusRequester() }
    LazyColumn(
        state = list,
        contentPadding = PaddingValues(start = space.page, end = space.page, top = space.gridTop, bottom = space.gridBottom),
        verticalArrangement = Arrangement.spacedBy(space.group),
        modifier = Modifier.fillMaxSize().padding(top = listTop() - space.gridTop).testTag("schedule-list"),
    ) {
        itemsIndexed(segments, key = { _, segment -> segment.id }) { index, segment ->
            val onAir = underWay(segment, now)
            ScheduleRow(
                time = scheduleTime(segment, now, ZoneId.systemDefault(), locale, today, use24Hour),
                title = segment.title,
                category = segment.category,
                boxArtUrl = segment.boxArtUrl,
                nowLabel = if (onAir) stringResource(R.string.channel_schedule_now) else null,
                cancelled = if (segment.cancelled) stringResource(R.string.channel_schedule_cancelled) else null,
                colorHex = colorHex,
                onClick = { if (onAir) onWatchLive?.invoke() },
                modifier = Modifier.testTag("schedule-${segment.id}").then(if (index == 0) Modifier.focusRequester(first) else Modifier),
                first = index == 0,
                last = index == segments.lastIndex,
            )
        }
    }
    LaunchedEffect(takeFocus) {
        if (!takeFocus) return@LaunchedEffect
        list.scrollToItem(0)
        withFrameNanos { }
        first.requestFocus()
    }
}

@Composable
private fun Unreachable(onRetry: () -> Unit, top: Dp) {
    val focus = remember { FocusRequester() }
    StateMessage(
        title = stringResource(R.string.channel_unreachable_title),
        body = stringResource(R.string.channel_unreachable_body),
        modifier = Modifier.padding(top = top),
        content = { StateIcon(DesignR.drawable.ic_info) },
        action = { PillButton(stringResource(R.string.channel_retry), onRetry, Modifier.focusRequester(focus), size = PillButtonSize.Large) },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** The panels' row keys, unique across a panel's groups. */
private const val TYPE = "type-"
private const val VIDEO_ORDER = "video-order-"
private const val PERIOD = "period-"
