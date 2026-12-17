package io.github.andrianleah.xtratv.feature.channel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.FollowButton
import io.github.andrianleah.xtratv.core.designsystem.LiveBadge
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.Tabs
import io.github.andrianleah.xtratv.core.designsystem.UnfollowDialog
import io.github.andrianleah.xtratv.core.designsystem.VideoCard
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.twitch.FollowPress
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.pressed
import java.time.Instant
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
        onPeriod = viewModel::selectPeriod,
        onWatchLive = { onWatchLive(state.login) },
        onVideo = { viewModel.opened(it.id); onVideo(it) },
        onClip = { viewModel.opened(it.slug); onClip(it) },
        onRetry = viewModel::retry,
        follow = follow,
        onFollow = viewModel::follow,
        onUnfollow = viewModel::unfollow,
        onRetryFollow = viewModel::retryFollow,
    )
}

/** Mockups "Channel — live, videos", "Channel — offline, video focused" and "Channel — clips". */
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
    follow: FollowState = FollowState.Hidden,
    onFollow: () -> Unit = {},
    onUnfollow: () -> Unit = {},
    onRetryFollow: () -> Unit = {},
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
        is HeaderState.Ready -> Page(header.page, state, lastOpened, onTab, onPeriod, onWatchLive, onVideo, onClip, onRetry, follow, onFollow, onUnfollow, onRetryFollow)
    }
}

/** A page with no header yet or none to show (the channel is loading, unknown or did not load): no title, no navigation. */
@Composable
private fun Bare(content: @Composable BoxScope.() -> Unit) = ScreenScaffold(title = {}, navigation = {}, content = content)

/** Where the first row of cards starts under content-top: under the tabs, a column's gap below them. */
@Composable
private fun listTop(): Dp = XtraTheme.space.tabsTop + XtraTheme.size.tab + XtraTheme.space.gridColumn

@Composable
private fun Page(
    page: ChannelPage,
    state: ChannelState,
    lastOpened: String?,
    onTab: (ChannelTab) -> Unit,
    onPeriod: (ClipPeriod) -> Unit,
    onWatchLive: () -> Unit,
    onVideo: (Video) -> Unit,
    onClip: (Clip) -> Unit,
    onRetry: () -> Unit,
    follow: FollowState,
    onFollow: () -> Unit,
    onUnfollow: () -> Unit,
    onRetryFollow: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { Instant.now() }
    val watchFocus = remember { FocusRequester() }
    val tabsFocus = remember { FocusRequester() }
    val followFocus = remember { FocusRequester() }
    var asking by rememberSaveable { mutableStateOf(false) }
    val space = XtraTheme.space
    // The list takes focus when it shows: at once on an offline channel or back from a video, and after picking a
    // tab; picking a period keeps focus on the period chips. A live channel starts on Watch live. Not saved with the
    // page: back from a video, the page is composed again and [lastOpened] decides.
    var listTakesFocus by remember(lastOpened) { mutableStateOf(page.live == null || lastOpened != null) }
    LaunchedEffect(Unit) { if (!listTakesFocus) watchFocus.requestFocus() }
    // After the question, Follow has the focus again, whatever the answer.
    var wasAsking by remember { mutableStateOf(false) }
    LaunchedEffect(asking) {
        if (!asking && wasAsking) followFocus.requestFocus()
        wasAsking = asking
    }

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
                    val lastLive = if (page.live == null) (state.videos as? ListState.Ready)?.items?.firstOrNull()?.let { ageText(it.createdAt, now) } else null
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
        Tabs(
            labels = listOf(stringResource(R.string.channel_videos), stringResource(R.string.channel_clips)),
            selected = state.tab.ordinal,
            onSelect = { listTakesFocus = true; onTab(ChannelTab.entries[it]) },
            modifier = Modifier.padding(start = space.page, top = space.tabsTop),
            selectedFocus = tabsFocus,
        )
        if (state.tab == ChannelTab.Clips) {
            Tabs(
                labels = listOf(stringResource(R.string.channel_last_week), stringResource(R.string.channel_last_month), stringResource(R.string.channel_all_time)),
                selected = CHANNEL_PERIODS.indexOf(state.period),
                onSelect = { listTakesFocus = false; onPeriod(CHANNEL_PERIODS[it]) },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = space.tabsTop, end = space.page),
            )
        }

        when (state.tab) {
            ChannelTab.Videos -> TabList(state.videos, DesignR.drawable.ic_video, R.string.channel_no_videos, listTakesFocus, tabsFocus, onRetry) { videos ->
                CardGrid(videos, key = { "video-${it.id}" }, focusKey = lastOpened?.let { "video-$it" }, takeFocus = listTakesFocus) { video, modifier ->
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
            ChannelTab.Clips -> TabList(state.clips, DesignR.drawable.ic_clip, R.string.channel_no_clips, listTakesFocus, tabsFocus, onRetry) { clips ->
                CardGrid(clips, key = { "clip-${it.slug}" }, focusKey = lastOpened?.let { "clip-$it" }, takeFocus = listTakesFocus) { clip, modifier ->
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
        }
        if (asking && follow is FollowState.Shown) {
            UnfollowDialog(page.displayName, onConfirm = { asking = false; onUnfollow() }, onCancel = { asking = false })
        }
    }
}

@Composable
private fun <T> TabList(
    state: ListState<T>,
    emptyIcon: Int,
    emptyText: Int,
    takeFocus: Boolean,
    tabsFocus: FocusRequester,
    onRetry: () -> Unit,
    ready: @Composable (List<T>) -> Unit,
) {
    when (state) {
        ListState.Loading -> StreamGridSkeleton(top = listTop())
        is ListState.Ready -> ready(state.items)
        ListState.Empty -> {
            StateMessage(
                title = stringResource(emptyText), body = "",
                modifier = Modifier.padding(top = XtraTheme.space.stateList), content = { StateIcon(emptyIcon) },
            )
            // Nothing to focus below: focus stays on the tabs, so Right still reaches the other one.
            LaunchedEffect(Unit) { if (takeFocus) tabsFocus.requestFocus() }
        }
        ListState.Unreachable -> Unreachable(onRetry, XtraTheme.space.stateList)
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

/** 4 columns of 398 px cards, `grid-column` apart across and `video-row` down (mockup: 430 and 339 apart). */
@Composable
private fun <T> CardGrid(
    items: List<T>,
    key: (T) -> String,
    focusKey: String?,
    takeFocus: Boolean,
    card: @Composable (T, Modifier) -> Unit,
) {
    val grid = rememberLazyGridState()
    val focus = remember { FocusRequester() }
    val space = XtraTheme.space
    val target = focusKey?.takeIf { wanted -> items.any { key(it) == wanted } } ?: key(items.first())
    LaunchedEffect(takeFocus) {
        if (!takeFocus) return@LaunchedEffect
        grid.scrollToItem(items.indexOfFirst { key(it) == target }.coerceAtLeast(0))
        withFrameNanos { }
        focus.requestFocus()
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        state = grid,
        contentPadding = PaddingValues(start = space.page, end = space.page, top = space.gridTop, bottom = space.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(space.gridColumn),
        verticalArrangement = Arrangement.spacedBy(space.videoRow),
        modifier = Modifier.fillMaxSize().padding(top = listTop() - space.gridTop),
    ) {
        items(items, key = key) { item ->
            val tag = key(item)
            card(item, Modifier.testTag(tag).then(if (tag == target) Modifier.focusRequester(focus) else Modifier))
        }
    }
}

/** The clip periods a channel offers, in its tabs' order. */
private val CHANNEL_PERIODS = listOf(ClipPeriod.LastWeek, ClipPeriod.LastMonth, ClipPeriod.AllTime)
