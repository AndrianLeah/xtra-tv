package io.github.andrianleah.xtratv.feature.channel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.LiveBadge
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.Tabs
import io.github.andrianleah.xtratv.core.designsystem.VideoCard
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.Video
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
    LifecycleStartEffect(viewModel) {
        viewModel.refreshWatched()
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
) {
    Box(Modifier.fillMaxSize().background(XtraColors.Background)) {
        when (val header = state.header) {
            HeaderState.Loading -> StreamGridSkeleton(top = GRID_TOP - 40.px)
            HeaderState.Unknown -> StateMessage(DesignR.drawable.ic_search, stringResource(R.string.channel_unknown, state.login), "", top = 250)
            HeaderState.Unreachable -> Unreachable(onRetry)
            is HeaderState.Ready -> Page(header.page, state, lastOpened, onTab, onPeriod, onWatchLive, onVideo, onClip, onRetry)
        }
    }
}

/** The first row of cards starts at y 372 (the grid adds 40 px above it for the focused card's container). */
private val GRID_TOP = 372.px

@Composable
private fun BoxScope.Page(
    page: ChannelPage,
    state: ChannelState,
    lastOpened: String?,
    onTab: (ChannelTab) -> Unit,
    onPeriod: (ClipPeriod) -> Unit,
    onWatchLive: () -> Unit,
    onVideo: (Video) -> Unit,
    onClip: (Clip) -> Unit,
    onRetry: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { Instant.now() }
    val watchFocus = remember { FocusRequester() }
    val tabsFocus = remember { FocusRequester() }
    // The list takes focus when it shows: at once on an offline channel or back from a video, and after picking a
    // tab; picking a period keeps focus on the period chips. A live channel starts on Watch live. Not saved with the
    // page: back from a video, the page is composed again and [lastOpened] decides.
    var listTakesFocus by remember(lastOpened) { mutableStateOf(page.live == null || lastOpened != null) }
    LaunchedEffect(Unit) { if (!listTakesFocus) runCatching { watchFocus.requestFocus() } }

    Avatar(page.displayName, page.avatarUrl, size = 176, brand = brandColor(page.colorHex), modifier = Modifier.absoluteOffset(114.px, 62.px), key = state.login)
    // One row with the button, which takes its width first: a long name or category is cut instead of going under it.
    Row(Modifier.fillMaxWidth().padding(start = 324.px, end = 116.px), horizontalArrangement = Arrangement.spacedBy(40.px)) {
        Row(Modifier.weight(1f).padding(top = 78.px), horizontalArrangement = Arrangement.spacedBy(24.px), verticalAlignment = Alignment.CenterVertically) {
            Text(page.displayName, style = XtraType.display(64), color = XtraColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            page.live?.let { live ->
                Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(16.px), verticalAlignment = Alignment.CenterVertically) {
                    LiveBadge()
                    val viewers = formatViewers(live.viewers, locale)
                    Text(
                        live.category?.let { stringResource(R.string.channel_live_details, it, viewers) } ?: stringResource(R.string.channel_viewers, viewers),
                        style = XtraType.body(24), color = XtraColors.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (page.live != null) {
            PillButton(stringResource(R.string.channel_watch_live), onWatchLive, Modifier.padding(top = 88.px).focusRequester(watchFocus), size = PillButtonSize.Large, icon = DesignR.drawable.ic_play)
        }
    }
    val followers = stringResource(R.string.channel_followers, formatViewers(page.followers, locale))
    val lastLive = if (page.live == null) (state.videos as? ListState.Ready)?.items?.firstOrNull()?.let { ageText(it.createdAt, now) } else null
    Text(
        if (lastLive != null) stringResource(R.string.channel_last_live, followers, lastLive) else followers,
        style = XtraType.body(26), color = XtraColors.Meta, modifier = Modifier.absoluteOffset(324.px, 164.px),
    )
    page.description?.let {
        Text(it, style = XtraType.body(24), color = XtraColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.absoluteOffset(324.px, 202.px).width(1120.px))
    }
    Tabs(
        labels = listOf(stringResource(R.string.channel_videos), stringResource(R.string.channel_clips)),
        selected = state.tab.ordinal,
        onSelect = { listTakesFocus = true; onTab(ChannelTab.entries[it]) },
        modifier = Modifier.absoluteOffset(116.px, 262.px),
        selectedFocus = tabsFocus,
    )
    if (state.tab == ChannelTab.Clips) {
        Tabs(
            labels = listOf(stringResource(R.string.channel_last_week), stringResource(R.string.channel_last_month), stringResource(R.string.channel_all_time)),
            selected = state.period.ordinal,
            onSelect = { listTakesFocus = false; onPeriod(ClipPeriod.entries[it]) },
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 262.px, end = 116.px),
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
        ListState.Loading -> StreamGridSkeleton(top = GRID_TOP - 40.px)
        is ListState.Ready -> ready(state.items)
        ListState.Empty -> {
            StateMessage(emptyIcon, stringResource(emptyText), "", top = 390)
            // Nothing to focus below: focus stays on the tabs, so Right still reaches the other one.
            LaunchedEffect(Unit) { if (takeFocus) runCatching { tabsFocus.requestFocus() } }
        }
        ListState.Unreachable -> Unreachable(onRetry, y = 470)
    }
}

@Composable
private fun Unreachable(onRetry: () -> Unit, y: Int = 330) {
    val focus = remember { FocusRequester() }
    StateMessage(
        DesignR.drawable.ic_info,
        stringResource(R.string.channel_unreachable_title),
        stringResource(R.string.channel_unreachable_body),
        top = y - 80,
    ) {
        PillButton(stringResource(R.string.channel_retry), onRetry, Modifier.focusRequester(focus), size = PillButtonSize.Large)
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** 4 columns of 398 px cards, 32 px apart across and 40 down (mockup: 430 and 339 apart). */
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
    val target = focusKey?.takeIf { wanted -> items.any { key(it) == wanted } } ?: key(items.first())
    LaunchedEffect(takeFocus) {
        if (!takeFocus) return@LaunchedEffect
        grid.scrollToItem(items.indexOfFirst { key(it) == target }.coerceAtLeast(0))
        withFrameNanos { }
        runCatching { focus.requestFocus() }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        state = grid,
        contentPadding = PaddingValues(start = 116.px, end = 116.px, top = 40.px, bottom = 80.px),
        horizontalArrangement = Arrangement.spacedBy(32.px),
        verticalArrangement = Arrangement.spacedBy(40.px),
        modifier = Modifier.fillMaxSize().padding(top = GRID_TOP - 40.px),
    ) {
        items(items, key = key) { item ->
            val tag = key(item)
            card(item, Modifier.testTag(tag).then(if (tag == target) Modifier.focusRequester(focus) else Modifier))
        }
    }
}
