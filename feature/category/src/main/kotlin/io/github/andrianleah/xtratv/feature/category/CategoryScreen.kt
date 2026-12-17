package io.github.andrianleah.xtratv.feature.category

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.andrianleah.xtratv.core.designsystem.CardGrid
import io.github.andrianleah.xtratv.core.designsystem.ChoiceGroup
import io.github.andrianleah.xtratv.core.designsystem.ChoicePanel
import io.github.andrianleah.xtratv.core.designsystem.ChoiceRow
import io.github.andrianleah.xtratv.core.designsystem.FollowButton
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.TabsWithPill
import io.github.andrianleah.xtratv.core.designsystem.UnfollowDialog
import io.github.andrianleah.xtratv.core.designsystem.VideoCard
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.choiceText
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.label
import io.github.andrianleah.xtratv.core.designsystem.panelLanguages
import io.github.andrianleah.xtratv.core.model.CategoryInfo
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.twitch.FollowPress
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.Paged
import io.github.andrianleah.xtratv.core.twitch.pressed
import java.text.Collator
import java.time.Instant
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * [onStream]: a live stream and what is loaded of Live, the list the player's arrows go through. [lastWatched]: as in
 * Following, the stream the player showed last.
 */
@Composable
fun CategoryScreen(
    onStream: (LiveStream, List<LiveStream>) -> Unit,
    onVideo: (Video) -> Unit,
    onClip: (Clip) -> Unit,
    lastWatched: String? = null,
    viewModel: CategoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val follow by viewModel.follow.collectAsStateWithLifecycle()
    // Each time the page shows again: the bars show where each video was left, and Twitch is asked again whether this
    // person follows the category (it may have changed elsewhere meanwhile); a header that failed alone loads again.
    LifecycleStartEffect(viewModel) {
        viewModel.start()
        viewModel.refreshWatched()
        viewModel.refreshFollow()
        onStopOrDispose { }
    }
    CategoryContent(
        title = viewModel.title,
        state = state,
        // The player's last stream is a Live card's: the other tabs' cards are videos and clips.
        lastOpened = if (state.tab == CategoryTab.Live) lastWatched ?: viewModel.lastOpened else viewModel.lastOpened,
        onTab = viewModel::select,
        onStream = { stream, list -> viewModel.opened(stream.login); onStream(stream, list) },
        onVideo = { viewModel.opened(videoKey(it)); onVideo(it) },
        onClip = { viewModel.opened(clipKey(it)); onClip(it) },
        onRetry = viewModel::retry,
        onRetryMore = viewModel::retryMore,
        follow = follow,
        onFollow = viewModel::follow,
        onUnfollow = viewModel::unfollow,
        onRetryFollow = viewModel::retryFollow,
        onOrder = viewModel::chooseOrder,
        onVideoType = viewModel::chooseVideoType,
        onVideoOrder = viewModel::chooseVideoOrder,
        onPeriod = viewModel::choosePeriod,
        onLanguage = viewModel::pickLanguage,
        onMore = viewModel::more,
    )
}

/**
 * Mockups "Category — Live", "— Following", "— Videos", "— Videos panel", "— Clips panel", "— unfollow" and "— nobody in
 * Italiano": the channel page's header with the box art, the name, the viewers and the channels live and Follow; then
 * Live · Videos · Clips, each with the pill that opens its choices. [lastOpened] is the card to focus: a stream's login,
 * `video-<id>` or `clip-<slug>`. [onRetry] is the page's own Try again, for the tab shown; [onRetryMore] is Try again under a list, for its next page; [onMore]
 * asks the tab shown for its next page.
 */
@Composable
internal fun CategoryContent(
    title: String,
    state: CategoryState,
    lastOpened: String?,
    onTab: (CategoryTab) -> Unit,
    onStream: (LiveStream, List<LiveStream>) -> Unit,
    onVideo: (Video) -> Unit,
    onClip: (Clip) -> Unit,
    onRetry: () -> Unit,
    onRetryMore: () -> Unit = onRetry,
    follow: FollowState = FollowState.Hidden,
    onFollow: () -> Unit = {},
    onUnfollow: () -> Unit = {},
    onRetryFollow: () -> Unit = {},
    onOrder: (StreamOrder) -> Unit = {},
    onVideoType: (VideoType) -> Unit = {},
    onVideoOrder: (VideoOrder) -> Unit = {},
    onPeriod: (ClipPeriod) -> Unit = {},
    onLanguage: (StreamLanguage?) -> Unit = {},
    onMore: () -> Unit = {},
) {
    val space = XtraTheme.space
    val name = state.info?.displayName ?: title
    var choosing by remember { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }
    // As on Browse: the list takes the focus when it shows (on arrival, after a tab is pressed, after a button in its
    // place that starts it over), but not once the panel has opened: closing it puts the focus on the pill.
    var listTakesFocus by remember { mutableStateOf(true) }
    val pillFocus = remember { FocusRequester() }
    val selectedTab = remember { FocusRequester() }
    val followFocus = remember { FocusRequester() }
    val closePanel = {
        pillFocus.requestFocus()
        choosing = false
    }
    val startOver = { action: () -> Unit ->
        listTakesFocus = true
        action()
    }
    // After the question, Follow has the focus again, whatever the answer.
    var wasAsking by remember { mutableStateOf(false) }
    LaunchedEffect(asking) {
        if (!asking && wasAsking) followFocus.requestFocus()
        wasAsking = asking
    }
    Box(Modifier.fillMaxSize()) {
        ScreenScaffold(
            title = {
                Header(name, state.info, follow, Modifier.focusRequester(followFocus)) { shown ->
                    when (shown.pressed()) {
                        FollowPress.Follow -> onFollow()
                        FollowPress.Ask -> asking = true
                        FollowPress.Retry -> onRetryFollow()
                        FollowPress.Ignore -> Unit
                    }
                }
            },
            navigation = {},
        ) {
            TabsWithPill(
                labels = listOf(stringResource(R.string.category_live), stringResource(R.string.category_videos), stringResource(R.string.category_clips)),
                selected = state.tab.ordinal,
                onSelect = { index -> startOver { onTab(CategoryTab.entries[index]) } },
                pill = pillText(state),
                onPill = {
                    listTakesFocus = false
                    choosing = true
                },
                pillFocus = pillFocus,
                selectedFocus = selectedTab,
                modifier = Modifier.padding(start = space.page, top = space.tabsTop),
            )
            val retry = { startOver(onRetry) }
            when (state.tab) {
                CategoryTab.Live -> TabList(
                    state.live, listTakesFocus, selectedTab, retry,
                    empty = {
                        if (state.languages.isEmpty()) {
                            Message(stringResource(R.string.category_none_title, name), DesignR.drawable.ic_search, listTakesFocus, selectedTab)
                        } else {
                            Message(
                                stringResource(R.string.category_none_in_languages, name, choiceText(languages = state.languages)),
                                DesignR.drawable.ic_search, listTakesFocus, selectedTab,
                                body = stringResource(R.string.category_none_in_languages_body),
                                action = stringResource(DesignR.string.designsystem_all_languages),
                                onAction = { startOver { onLanguage(null) } },
                            )
                        }
                    },
                ) { streams, more ->
                    StreamGrid(
                        streams, lastOpened, top = listTop(), takeFocus = listTakesFocus,
                        more = more, onMore = onMore, moreFailed = stringResource(R.string.category_more_failed_live), onRetryMore = onRetryMore,
                        onOpen = { onStream(it, streams) },
                    )
                }
                CategoryTab.Videos -> TabList(
                    state.videos, listTakesFocus, selectedTab, retry,
                    empty = {
                        if (state.languages.isEmpty()) {
                            Message(stringResource(R.string.category_no_videos), DesignR.drawable.ic_video, listTakesFocus, selectedTab)
                        } else {
                            Message(
                                stringResource(R.string.category_no_videos_in, choiceText(languages = state.languages)),
                                DesignR.drawable.ic_video, listTakesFocus, selectedTab,
                                action = stringResource(DesignR.string.designsystem_all_languages),
                                onAction = { startOver { onLanguage(null) } },
                            )
                        }
                    },
                ) { videos, more ->
                    CardGrid(
                        videos, key = ::videoKey, focusKey = lastOpened, takeFocus = listTakesFocus, top = listTop(),
                        more = more, onMore = onMore, moreFailed = stringResource(R.string.category_more_failed_videos), onRetryMore = onRetryMore,
                    ) { video, modifier ->
                        ListCard(video.title, video.channelName, video.views, video.previewUrl, video.lengthSeconds, video.createdAt, state.watched[video.id], { onVideo(video) }, modifier)
                    }
                }
                CategoryTab.Clips -> TabList(
                    state.clips, listTakesFocus, selectedTab, retry,
                    empty = {
                        if (state.languages.isEmpty()) {
                            Message(stringResource(R.string.category_no_clips), DesignR.drawable.ic_clip, listTakesFocus, selectedTab)
                        } else {
                            Message(
                                stringResource(R.string.category_no_clips_in, choiceText(languages = state.languages)),
                                DesignR.drawable.ic_clip, listTakesFocus, selectedTab,
                                action = stringResource(DesignR.string.designsystem_all_languages),
                                onAction = { startOver { onLanguage(null) } },
                            )
                        }
                    },
                ) { clips, more ->
                    CardGrid(
                        clips, key = ::clipKey, focusKey = lastOpened, takeFocus = listTakesFocus, top = listTop(),
                        more = more, onMore = onMore, moreFailed = stringResource(R.string.category_more_failed_clips), onRetryMore = onRetryMore,
                    ) { clip, modifier ->
                        ListCard(clip.title, clip.channelName, clip.views, clip.thumbnailUrl, clip.durationSeconds, clip.createdAt, watched = null, { onClip(clip) }, modifier)
                    }
                }
            }
        }
        if (choosing) {
            val panel = Modifier.align(Alignment.TopEnd)
            val languages = languageGroup(state.languages, onLanguage)
            when (state.tab) {
                CategoryTab.Live -> ChoicePanel(
                    stringResource(DesignR.string.designsystem_order_and_language),
                    listOf(enumGroup(DesignR.string.designsystem_order, ORDER, StreamOrder.entries, state.order, { it.label }, onOrder), languages),
                    closePanel, panel,
                )
                CategoryTab.Videos -> ChoicePanel(
                    stringResource(R.string.category_videos),
                    listOf(
                        enumGroup(DesignR.string.designsystem_type, TYPE, VideoType.entries, state.videoType, { it.label }, onVideoType),
                        enumGroup(DesignR.string.designsystem_order, VIDEO_ORDER, VideoOrder.entries, state.videoOrder, { it.label }, onVideoOrder),
                        languages,
                    ),
                    closePanel, panel,
                )
                CategoryTab.Clips -> ChoicePanel(
                    stringResource(R.string.category_clips),
                    listOf(enumGroup(DesignR.string.designsystem_period, PERIOD, ClipPeriod.entries, state.period, { it.label }, onPeriod), languages),
                    closePanel, panel,
                )
            }
        }
        // Over the whole page, the header too, as the mockup draws it.
        if (asking && follow is FollowState.Shown) {
            UnfollowDialog(name, onConfirm = { asking = false; onUnfollow() }, onCancel = { asking = false }, body = stringResource(R.string.category_unfollow_body))
        }
    }
}

/**
 * The page's title, as the channel page's header: the box art, whose bottom meets content-top; the name with the viewers
 * and the channels live under it (once Twitch has said); Follow on the right ([followModifier] is its), keyed by the
 * game's id so another category's state never plays its burst.
 */
@Composable
private fun Header(name: String, info: CategoryInfo?, follow: FollowState, followModifier: Modifier, onFollowPress: (FollowState.Shown) -> Unit) {
    val space = XtraTheme.space
    val size = XtraTheme.size
    val colors = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    // One row with the button, which takes its width first: a long name is cut instead of going under it.
    Row(
        Modifier.fillMaxWidth().padding(end = space.page).height(space.contentTop - space.titleTop),
        horizontalArrangement = Arrangement.spacedBy(space.rowX),
    ) {
        Box(
            Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true).testTag("box-art")
                .size(size.headerBoxArtWidth, size.pictureXLarge).clip(MaterialTheme.shapes.large).background(colors.surfaceContainerLow),
        ) {
            info?.boxArtUrl?.let { AsyncImage(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
        // Taller than its slot, a line of a larger font is not cut: the room under it is the gap above the tabs.
        Column(Modifier.weight(1f).wrapContentHeight(Alignment.Top, unbounded = true), verticalArrangement = Arrangement.spacedBy(space.group)) {
            Text(name, style = MaterialTheme.typography.displayMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (info != null) {
                val viewers = formatViewers(info.viewers, locale)
                Text(
                    info.channels?.let { stringResource(R.string.category_viewers_channels, viewers, formatViewers(it, locale)) }
                        ?: stringResource(R.string.category_viewers, viewers),
                    style = MaterialTheme.typography.bodyMedium, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (follow is FollowState.Shown) {
            key(follow.channelId) {
                FollowButton(followed = follow.followed, working = follow.working, failed = follow.failed, onClick = { onFollowPress(follow) }, modifier = followModifier)
            }
        }
    }
}

/** What the pill beside the tabs says: the tab's choices, then the languages. */
@Composable
private fun pillText(state: CategoryState): String = when (state.tab) {
    CategoryTab.Live -> choiceText(stringResource(state.order.label), languages = state.languages)
    CategoryTab.Videos -> choiceText(stringResource(state.videoType.label), stringResource(state.videoOrder.label), languages = state.languages)
    CategoryTab.Clips -> choiceText(stringResource(state.period.label), languages = state.languages)
}

/** Where the list's viewport starts under content-top: where the tabs and their pill end (the pill is taller than the tabs, centred on them), so the cards scroll under both. */
@Composable
private fun listTop(): Dp {
    val size = XtraTheme.size
    return XtraTheme.space.tabsTop + (size.tab + maxOf(size.tab, size.controlRegular)) / 2 + XtraTheme.space.gridTop
}

/** A tab's list: placeholders while it loads, then its items and what follows them, or a message. */
@Composable
private fun <T> TabList(
    state: Paged<T>,
    takeFocus: Boolean,
    tabFocus: FocusRequester,
    onRetry: () -> Unit,
    empty: @Composable () -> Unit,
    ready: @Composable (List<T>, More) -> Unit,
) {
    when (state) {
        Paged.Loading -> StreamGridSkeleton(top = listTop())
        is Paged.Ready -> ready(state.items, state.more)
        Paged.Empty -> empty()
        Paged.Unreachable -> Message(
            stringResource(R.string.category_unreachable_title), DesignR.drawable.ic_info, takeFocus, tabFocus,
            body = stringResource(R.string.category_unreachable_body), action = stringResource(R.string.category_retry), onAction = onRetry,
        )
    }
}

/**
 * A message under the tabs. When it shows and [takeFocus], its [action] takes the focus, or, with none, the selected tab
 * ([tabFocus]): nothing below can, and Right still reaches the other tabs and the pill.
 */
@Composable
private fun Message(
    title: String,
    @DrawableRes icon: Int,
    takeFocus: Boolean,
    tabFocus: FocusRequester,
    body: String = "",
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val focus = remember { FocusRequester() }
    StateMessage(
        title = title,
        body = body,
        modifier = Modifier.padding(top = XtraTheme.space.stateList),
        content = { StateIcon(icon) },
        action = action?.let { text -> @Composable { PillButton(text, onAction, Modifier.focusRequester(focus), size = PillButtonSize.Large) } },
    )
    LaunchedEffect(takeFocus) { if (takeFocus) (if (action != null) focus else tabFocus).requestFocus() }
}

/**
 * Mockup "Category — Videos": a video or a clip, with whose it is and how often it was watched ("rookplays · 9.1K views");
 * a video's bar shows the share [watched] (a clip has none, as on the channel page).
 */
@Composable
private fun ListCard(
    title: String,
    channel: String,
    views: Int,
    previewUrl: String?,
    seconds: Int,
    createdAt: String?,
    watched: Float?,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { Instant.now() }
    VideoCard(
        title = title,
        meta = stringResource(R.string.category_card_meta, channel, formatViewers(views, locale)),
        previewUrl = previewUrl,
        duration = formatDuration(seconds.toLong()),
        age = ageText(createdAt, now),
        watched = watched,
        brandHex = null,
        onClick = onClick,
        modifier = modifier,
    )
}

/** A panel's group of one choice among [values], its rows keyed [prefix] and the value's name. */
@Composable
private fun <E : Enum<E>> enumGroup(@StringRes title: Int, prefix: String, values: List<E>, chosen: E, label: (E) -> Int, onPick: (E) -> Unit): ChoiceGroup =
    ChoiceGroup(stringResource(title), values.map { ChoiceRow(prefix + it.name, stringResource(label(it)), it == chosen) }) { key ->
        values.firstOrNull { prefix + it.name == key }?.let(onPick)
    }

/** Every panel's Language group, as Browse's: All languages, the app's language, the others by their own names, Other last. */
@Composable
private fun languageGroup(languages: Set<StreamLanguage>, onLanguage: (StreamLanguage?) -> Unit): ChoiceGroup {
    val locale = LocalConfiguration.current.locales[0]
    val names = StreamLanguage.entries.associateWith { stringResource(it.label) }
    val shown = panelLanguages(StreamLanguage.of(locale), Collator.getInstance(locale)) { names.getValue(it) }
    val all = ChoiceRow(ALL_LANGUAGES, stringResource(DesignR.string.designsystem_all_languages), languages.isEmpty())
    return ChoiceGroup(
        stringResource(DesignR.string.designsystem_language),
        listOf(all) + shown.map { ChoiceRow(LANGUAGE + it.name, names.getValue(it), it in languages) },
    ) { key -> onLanguage(if (key == ALL_LANGUAGES) null else StreamLanguage.valueOf(key.removePrefix(LANGUAGE))) }
}

/** The grids' keys of a video and a clip, and what [CategoryViewModel.opened] remembers. */
internal fun videoKey(video: Video): String = "video-${video.id}"

internal fun clipKey(clip: Clip): String = "clip-${clip.slug}"

/** The panels' row keys, unique across a panel's groups. */
private const val ORDER = "order-"
private const val TYPE = "type-"
private const val VIDEO_ORDER = "video-order-"
private const val PERIOD = "period-"
private const val LANGUAGE = "lang-"
private const val ALL_LANGUAGES = "lang-all"
