package io.github.andrianleah.xtratv.feature.channel

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.CardGrid
import io.github.andrianleah.xtratv.core.designsystem.ChoicePanel
import io.github.andrianleah.xtratv.core.designsystem.ChoicesFocus
import io.github.andrianleah.xtratv.core.designsystem.FocusedMessage
import io.github.andrianleah.xtratv.core.designsystem.FollowButton
import io.github.andrianleah.xtratv.core.designsystem.LiveBadge
import io.github.andrianleah.xtratv.core.designsystem.PageHeader
import io.github.andrianleah.xtratv.core.designsystem.PagedContent
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.RowGroupList
import io.github.andrianleah.xtratv.core.designsystem.ScheduleRow
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.TabsWithPill
import io.github.andrianleah.xtratv.core.designsystem.UnfollowDialog
import io.github.andrianleah.xtratv.core.designsystem.VideoCard
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.choiceText
import io.github.andrianleah.xtratv.core.designsystem.clipKey
import io.github.andrianleah.xtratv.core.designsystem.clipPeriodChoiceGroup
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.label
import io.github.andrianleah.xtratv.core.designsystem.listTopUnderTabs
import io.github.andrianleah.xtratv.core.designsystem.rememberChoicesFocus
import io.github.andrianleah.xtratv.core.designsystem.rememberFollowQuestion
import io.github.andrianleah.xtratv.core.designsystem.videoKey
import io.github.andrianleah.xtratv.core.designsystem.videoOrderChoiceGroup
import io.github.andrianleah.xtratv.core.designsystem.videoTypeChoiceGroup
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.press
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@Composable
fun ChannelScreen(
    onWatchLive: (login: String) -> Unit,
    onVideo: (Video) -> Unit,
    onClip: (Clip) -> Unit,
    viewModel: ChannelViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val follow by viewModel.follow.collectAsStateWithLifecycle()
    // Each time the page shows again: the stream may have ended, the videos were watched further, the follow changed.
    LifecycleStartEffect(viewModel) {
        viewModel.refreshHeader()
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
        HeaderState.Loading -> Bare { StreamGridSkeleton(top = listTopUnderTabs()) }
        HeaderState.Unknown -> Bare { FocusedMessage(stringResource(R.string.channel_unknown, state.login), DesignR.drawable.ic_search, top = space.stateTop) }
        HeaderState.Unreachable -> Bare { Unreachable(onRetry, space.stateTop) }
        is HeaderState.Ready -> Page(
            page = header.page,
            state = state,
            lastOpened = lastOpened,
            onTab = onTab,
            onVideoType = onVideoType,
            onVideoOrder = onVideoOrder,
            onPeriod = onPeriod,
            onWatchLive = onWatchLive,
            onVideo = onVideo,
            onClip = onClip,
            onRetry = onRetry,
            follow = follow,
            onFollow = onFollow,
            onUnfollow = onUnfollow,
            onRetryFollow = onRetryFollow,
            onMore = onMore,
            onRetryMore = onRetryMore,
        )
    }
}

/** A page with no header yet or none to show (the channel is loading, unknown or did not load): no title, no navigation. */
@Composable
private fun Bare(content: @Composable BoxScope.() -> Unit) = ScreenScaffold(title = {}, navigation = {}, content = content)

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
    val space = XtraTheme.space
    // The list takes the focus at once on an offline channel or back from a video; a live channel starts on Watch live.
    // Not saved with the page: back from a video, the page is composed again and [lastOpened] decides.
    val choices = rememberChoicesFocus(listTakesFocus = page.live == null || lastOpened != null, key = lastOpened)
    val watchFocus = remember { FocusRequester() }
    // Asked here, before the list composes, so that a list that failed gives the focus to its Try again after it.
    LaunchedEffect(Unit) { if (!choices.listTakesFocus) watchFocus.requestFocus() }
    val question = rememberFollowQuestion()
    // Try again, as Browse's and a category's, starts the list over: its first item takes the focus once it shows.
    val retry = { choices.startOver(onRetry) }
    // Up from a grid's first row lands on the pill, not on a button of the header above it. Schedule keeps its own way up.
    var gridHasFocus by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        ScreenScaffold(
            title = {
                Header(page, now, locale) {
                    HeaderButtons(
                        live = page.live != null,
                        follow = follow,
                        choices = choices,
                        watchFocus = watchFocus,
                        followFocus = question.followFocus,
                        fromTheGrid = { gridHasFocus },
                        onWatchLive = onWatchLive,
                        onFollowPress = { shown -> shown.press(onFollow, onAsk = { question.asking = true }, onRetry = onRetryFollow) },
                    )
                }
            },
            navigation = {},
        ) {
            TabsWithPill(
                tabs = ChannelTab.entries,
                label = { stringResource(it.label) },
                selected = state.tab,
                onSelect = { choices.startOver { onTab(it) } },
                pill = when (state.tab) {
                    ChannelTab.Videos -> choiceText(stringResource(state.videoType.label), stringResource(state.videoOrder.label), languages = emptySet())
                    ChannelTab.Clips -> choiceText(stringResource(state.period.label), languages = emptySet())
                    ChannelTab.Schedule -> null
                },
                onPill = choices::openPanel,
                pillFocus = choices.pillFocus,
                selectedFocus = choices.selectedTab,
                modifier = Modifier.padding(start = space.page, top = space.tabsTop),
            )

            // No highlights or no uploads says so, as a category's page does: only past broadcasts have a word of their own.
            val noVideos = stringResource(if (state.videoType == VideoType.Archive) R.string.channel_no_videos else R.string.channel_no_videos_of_kind)
            Box(if (state.tab == ChannelTab.Schedule) Modifier.fillMaxSize() else Modifier.fillMaxSize().onFocusChanged { gridHasFocus = it.hasFocus }) {
                when (state.tab) {
                    ChannelTab.Videos -> TabList(state.videos, DesignR.drawable.ic_video, noVideos, "", choices, retry) { videos, more ->
                        CardGrid(videos, key = { videoKey(it.id) }, focusKey = lastOpened?.let(::videoKey), takeFocus = choices.listTakesFocus, top = listTopUnderTabs(),
                            more = more, onMore = onMore, moreFailed = stringResource(R.string.channel_more_failed_videos), onRetryMore = onRetryMore,
                        ) { video, modifier ->
                            VideoCard(
                                video = video,
                                meta = stringResource(R.string.channel_views, formatViewers(video.views, locale)),
                                now = now,
                                onClick = { onVideo(video) },
                                modifier = modifier,
                                watched = state.watched[video.id],
                                brandHex = page.colorHex,
                            )
                        }
                    }
                    ChannelTab.Clips -> TabList(state.clips, DesignR.drawable.ic_clip, stringResource(R.string.channel_no_clips), "", choices, retry) { clips, more ->
                        CardGrid(clips, key = { clipKey(it.slug) }, focusKey = lastOpened?.let(::clipKey), takeFocus = choices.listTakesFocus, top = listTopUnderTabs(),
                            more = more, onMore = onMore, moreFailed = stringResource(R.string.channel_more_failed_clips), onRetryMore = onRetryMore,
                        ) { clip, modifier ->
                            val views = formatViewers(clip.views, locale)
                            // A channel's clips carry no age, as before.
                            VideoCard(
                                clip = clip,
                                meta = clip.clipper?.let { stringResource(R.string.channel_clipped_by, it, views) } ?: stringResource(R.string.channel_views, views),
                                now = null,
                                onClick = { onClip(clip) },
                                modifier = modifier,
                                brandHex = page.colorHex,
                            )
                        }
                    }
                    ChannelTab.Schedule -> TabList(
                        state.schedule, DesignR.drawable.ic_video,
                        stringResource(R.string.channel_schedule_none, page.displayName), stringResource(R.string.channel_schedule_none_body),
                        choices, retry,
                        // One short question, and no cards to stand for while it is asked: nothing shows until Twitch answers.
                        loading = {},
                    ) { segments, _ -> ScheduleList(segments, page.colorHex, choices.listTakesFocus, onWatchLive.takeIf { page.live != null }) }
                }
            }
        }
        if (choices.choosing) Panel(state, onVideoType, onVideoOrder, onPeriod, choices::closePanel, Modifier.align(Alignment.TopEnd))
        // Over the whole page, the header too, as the mockup draws it.
        if (question.asking && follow is FollowState.Shown) {
            UnfollowDialog(page.displayName, onConfirm = { question.asking = false; onUnfollow() }, onCancel = { question.asking = false })
        }
    }
}

@get:StringRes
private val ChannelTab.label: Int
    get() = when (this) {
        ChannelTab.Videos -> R.string.channel_videos
        ChannelTab.Clips -> R.string.channel_clips
        ChannelTab.Schedule -> R.string.channel_schedule
    }

/** The page's title: the picture, then the name with what is live, the followers ([now] dates the last stream) and the description, and the [buttons]. */
@Composable
private fun Header(page: ChannelPage, now: Instant, locale: Locale, buttons: @Composable () -> Unit) {
    val space = XtraTheme.space
    val colors = MaterialTheme.colorScheme
    PageHeader(
        picture = { modifier ->
            Avatar(page.displayName, page.avatarUrl, size = XtraTheme.size.pictureXLarge, brand = brandColor(page.colorHex), modifier = modifier, key = page.login)
        },
        lines = {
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
        },
        actions = { buttons() },
    )
}

/**
 * Watch live, while the channel is [live], and Follow, once Twitch says whether this person follows it. When the stream
 * ends under Watch live's focus, the selected tab takes it ([choices]). [fromTheGrid]: whether the focus comes from a grid below, whose way up is the pill.
 */
@Composable
private fun HeaderButtons(
    live: Boolean,
    follow: FollowState,
    choices: ChoicesFocus,
    watchFocus: FocusRequester,
    followFocus: FocusRequester,
    fromTheGrid: () -> Boolean,
    onWatchLive: () -> Unit,
    onFollowPress: (FollowState.Shown) -> Unit,
) {
    var watchHasFocus by remember { mutableStateOf(false) }
    // Read as the stream's end is composed, when the button is still there: once it goes, so does its focus.
    val ended = remember(live) { !live && Snapshot.withoutReadObservation { watchHasFocus } }
    LaunchedEffect(ended) { if (ended) choices.selectedTab.requestFocus() }
    Row(
        Modifier
            .focusProperties { onEnter = { if (requestedFocusDirection == FocusDirection.Up && fromTheGrid()) choices.pillFocus.requestFocus() } }
            // Down is one row: the selected tab, never the card nearest below the buttons (they sit at the right, over the last column).
            .onPreviewKeyEvent {
                val down = it.key == Key.DirectionDown
                if (down && it.type == KeyEventType.KeyDown) choices.selectedTab.requestFocus()
                down
            }
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.pills),
    ) {
        if (live) {
            PillButton(
                stringResource(R.string.channel_watch_live), onWatchLive,
                Modifier.focusRequester(watchFocus).onFocusChanged { watchHasFocus = it.isFocused },
                size = PillButtonSize.Large, icon = DesignR.drawable.ic_play,
            )
        }
        if (follow is FollowState.Shown) {
            // Keyed by the channel: another channel's state never plays the press burst.
            key(follow.channelId) {
                FollowButton(
                    followed = follow.followed, working = follow.working, failed = follow.failed,
                    onClick = { onFollowPress(follow) },
                    modifier = Modifier.focusRequester(followFocus),
                )
            }
        }
    }
}

/** The pill's panel: the choices of the tab shown. */
@Composable
private fun Panel(
    state: ChannelState,
    onVideoType: (VideoType) -> Unit,
    onVideoOrder: (VideoOrder) -> Unit,
    onPeriod: (ClipPeriod) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    when (state.tab) {
        ChannelTab.Videos -> ChoicePanel(
            stringResource(R.string.channel_videos),
            listOf(videoTypeChoiceGroup(state.videoType, onVideoType), videoOrderChoiceGroup(state.videoOrder, onVideoOrder)),
            onClose, modifier,
        )
        ChannelTab.Clips -> ChoicePanel(stringResource(R.string.channel_clips), listOf(clipPeriodChoiceGroup(state.period, onPeriod)), onClose, modifier)
        // Schedule has no pill, so no panel.
        ChannelTab.Schedule -> Unit
    }
}

/** A tab's list: [loading] while it loads, [ready] with its items, the message [emptyTitle] and [emptyBody] when it has none, the page's failure when it failed. */
@Composable
private fun <T> TabList(
    state: Paged<T>,
    emptyIcon: Int,
    emptyTitle: String,
    emptyBody: String,
    choices: ChoicesFocus,
    onRetry: () -> Unit,
    loading: @Composable () -> Unit = { StreamGridSkeleton(top = listTopUnderTabs()) },
    ready: @Composable (List<T>, More) -> Unit,
) {
    PagedContent(
        state,
        loading = loading,
        // Nothing to focus below: focus stays on the tabs, so Right still reaches the other one. Frozen at first show, as the focus is taken once.
        empty = { FocusedMessage(emptyTitle, emptyIcon, XtraTheme.space.stateList, emptyBody, takeFocus = remember { choices.listTakesFocus }, fallbackFocus = choices.selectedTab) },
        // Try again has the focus, even on a live channel, but never takes it from the panel over it; frozen too, so closing the panel leaves it on the pill.
        unreachable = { Unreachable(onRetry, XtraTheme.space.stateList, takeFocus = remember { !choices.choosing }) },
        ready = ready,
    )
}

/**
 * Mockup "Channel — Schedule, the next streams, the first focused": the next streams, one row each in one group, in a
 * list that starts where the grids do and scrolls under the tabs. The first row takes the focus as a grid's first card
 * does, when the list shows and [takeFocus] is true; Up from it goes back to the tabs. OK on the stream under way opens
 * it, as Watch live does, when the channel is live ([onWatchLive] is not null); any other row does nothing when pressed.
 */
@Composable
private fun ScheduleList(segments: List<ScheduleSegment>, colorHex: String?, takeFocus: Boolean, onWatchLive: (() -> Unit)?) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember(segments) { Instant.now() }
    val today = stringResource(R.string.channel_schedule_today)
    // The TV's own clock setting, not only its language's habit: an American TV set to 24 hours shows 21:00.
    val use24Hour = DateFormat.is24HourFormat(LocalContext.current)
    RowGroupList(segments, key = { "schedule-${it.id}" }, takeFocus = takeFocus, top = listTopUnderTabs(), tag = "schedule-list") { segment, first, last, modifier ->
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
            modifier = modifier,
            first = first,
            last = last,
        )
    }
}

@Composable
private fun Unreachable(onRetry: () -> Unit, top: Dp, takeFocus: Boolean = true) {
    FocusedMessage(
        title = stringResource(R.string.channel_unreachable_title), icon = DesignR.drawable.ic_info, top = top,
        body = stringResource(R.string.channel_unreachable_body), action = stringResource(R.string.channel_retry), onAction = onRetry, takeFocus = takeFocus,
    )
}
