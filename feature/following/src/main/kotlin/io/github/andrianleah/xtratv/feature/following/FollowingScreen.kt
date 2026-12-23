@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.feature.following

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.FocusedMessage
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.TabsWithPill
import io.github.andrianleah.xtratv.core.designsystem.TopNavigationBar
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.rememberChoicesFocus
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.navigation.focusedLogin
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * [onOpen]: a stream and the list it was opened from. [lastWatched]: the stream the player showed last (it may have
 * zapped away from the one opened); its card has the focus on return. [onChannel]: a channel's page, by login.
 * [onVideo]: a past video of the Videos tab.
 */
@Composable
fun FollowingScreen(
    onOpen: (LiveStream, List<LiveStream>) -> Unit,
    onSignedOut: () -> Unit,
    onChannel: (String) -> Unit,
    onVideo: (Video) -> Unit = {},
    lastWatched: String? = null,
    viewModel: FollowingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    // Refresh only while the screen is visible; coming back from a stream reloads at once.
    LifecycleStartEffect(viewModel) {
        viewModel.start()
        onStopOrDispose { viewModel.stop() }
    }
    // Only the screen on top opens another: a sign-in refused under the update dialog leads to Sign in once that has closed.
    LifecycleResumeEffect(state) {
        if (state == FollowingState.SignedOut) onSignedOut()
        onPauseOrDispose { }
    }
    FollowingContent(
        state = state,
        lastOpened = viewModel.lastOpened,
        onOpen = { stream, list ->
            viewModel.opened(stream.login)
            onOpen(stream, list)
        },
        onRetry = viewModel::retry,
        tabs = tabs,
        lastChannel = viewModel.lastChannel,
        onTab = viewModel::select,
        onOrder = viewModel::choose,
        onChannel = { login ->
            viewModel.openedChannel(login)
            onChannel(login)
        },
        onRetryTab = viewModel::retryTab,
        lastVideo = viewModel.lastVideo,
        onVideo = { video ->
            viewModel.openedVideo(video.id)
            onVideo(video)
        },
        lastWatched = lastWatched,
    )
}

/**
 * Mockups "Following — nine live", "Following · loading", "Following — nobody live", "Following — can't reach Twitch",
 * "Following — Videos tab", "Following — Channels tab" and "Following — Order panel": [state] is the Live tab's, [tabs] the
 * others'. On return the focus goes to the card of the stream watched last or opened last ([focusedLogin]), of the channel
 * opened last from the Channels tab ([lastChannel]) or of the video opened last from the Videos tab ([lastVideo]).
 */
@Composable
internal fun FollowingContent(
    state: FollowingState,
    lastOpened: String?,
    onOpen: (LiveStream, List<LiveStream>) -> Unit,
    onRetry: () -> Unit,
    tabs: FollowingTabs = FollowingTabs(),
    lastChannel: String? = null,
    onTab: (FollowingTab) -> Unit = {},
    onOrder: (FollowedOrder) -> Unit = {},
    onChannel: (String) -> Unit = {},
    onRetryTab: () -> Unit = {},
    lastVideo: String? = null,
    onVideo: (Video) -> Unit = {},
    lastWatched: String? = null,
) {
    val space = XtraTheme.space
    // The Order panel's focus. Following's lists go by whether the panel is open (`choosing`), not by `listTakesFocus`.
    val choices = rememberChoicesFocus()
    Box(Modifier.fillMaxSize()) {
        ScreenScaffold(
            // The tabs sit above content-top, under the title: they are part of the title's block, as on Browse.
            title = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(space.titleCount), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.following_title), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                        if (state is FollowingState.Live) LiveCount(state.streams.size)
                    }
                    Spacer(Modifier.height(space.titleTabs))
                    TabsWithPill(
                        tabs = FollowingTab.entries,
                        label = { stringResource(it.label) },
                        selected = tabs.tab,
                        onSelect = onTab,
                        // The Order pill on Channels only, and not when nobody is followed (mockup "Following — follows nobody"),
                        // but it stays while its panel is open: the focus goes back to it.
                        pill = if (tabs.tab == FollowingTab.Channels && (tabs.channels != Paged.Empty || choices.choosing)) stringResource(tabs.order.label) else null,
                        // Only opens the panel, as it always has: openPanel()'s listTakesFocus has no reader here.
                        onPill = { choices.choosing = true },
                        pillFocus = choices.pillFocus,
                        selectedFocus = choices.selectedTab,
                    )
                }
            },
            navigation = { TopNavigationBar(FollowingRoute) },
        ) {
            when (tabs.tab) {
                FollowingTab.Live -> LiveTab(state, lastOpened, lastWatched, onOpen, onRetry)
                FollowingTab.Videos -> VideosTab(tabs.videos, tabs.colors, tabs.watched, lastVideo, onVideo, onRetryTab, choices.selectedTab)
                FollowingTab.Channels -> ChannelsTab(tabs.channels, tabs.order, lastChannel, choices.choosing, onChannel, onRetryTab)
            }
        }
        // A pick closes the panel, after the order is chosen.
        if (choices.choosing) OrderPanel(tabs.order, onPick = { onOrder(it); choices.closePanel() }, onClose = choices::closePanel, Modifier.align(Alignment.TopEnd))
    }
}

/** Today's Following, one `grid-tabs` lower, under the tabs; its messages at `state-tabs`, as Browse's. */
@Composable
private fun LiveTab(state: FollowingState, lastOpened: String?, lastWatched: String?, onOpen: (LiveStream, List<LiveStream>) -> Unit, onRetry: () -> Unit) {
    val topNav = LocalTopNav.current
    val space = XtraTheme.space
    when (state) {
        FollowingState.Loading -> StreamGridSkeleton(top = space.gridTabs)
        is FollowingState.Live -> StreamGrid(state.streams, focusedLogin(state.streams, lastWatched, lastOpened), top = space.gridTabs) { onOpen(it, state.streams) }
        is FollowingState.NobodyLive -> if (state.popular.isEmpty()) {
            FocusedMessage(
                title = stringResource(R.string.following_none_title), icon = DesignR.drawable.ic_following, top = space.stateTabs,
                body = stringResource(R.string.following_none_body), action = stringResource(R.string.following_search), onAction = { topNav.navigate(SearchRoute) },
            )
        } else {
            PopularInstead(state.popular, focusedLogin(state.popular, lastWatched, lastOpened)) { onOpen(it, state.popular) }
        }
        FollowingState.Unreachable -> Unreachable(onRetry)
        FollowingState.SignedOut -> Unit
    }
}

/** "Can't reach Twitch" under the tabs, with Try again, which takes the focus when it appears if [takeFocus] (Live and Channels). */
@Composable
internal fun Unreachable(onRetry: () -> Unit, takeFocus: Boolean = true) {
    FocusedMessage(
        title = stringResource(R.string.following_unreachable_title), icon = DesignR.drawable.ic_info, top = XtraTheme.space.stateTabs,
        body = stringResource(R.string.following_unreachable_body, RefreshingList.RETRY_SEC), action = stringResource(R.string.following_retry), onAction = onRetry,
        // Frozen at first show: Channels passes !ordering, and closing the Order panel must not move the focus.
        takeFocus = remember { takeFocus },
    )
}

/**
 * How many are live, in a shape, and "channels live" beside it. It is as high as the title beside it and takes no height
 * of its own, so the title stays where the other pages' titles are whether the count shows or not.
 */
@Composable
private fun LiveCount(count: Int) {
    val all = pluralStringResource(R.plurals.following_live_count, count, count)
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, 0) { placeable.place(0, -placeable.height / 2) }
            }
            .clearAndSetSemantics { contentDescription = all },
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(XtraTheme.size.shapeCount).clip(MaterialShapes.Sunny.toShape()).background(colors.primary), contentAlignment = Alignment.Center) {
            // Three digits do not fit the numeral's 44 px in the shape: they take the next role down.
            Text(count.toString(), style = if (count < 100) XtraTheme.type.numeral else MaterialTheme.typography.headlineSmall, color = colors.onPrimary, maxLines = 1)
        }
        Text(pluralStringResource(R.plurals.following_live_label, count), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
    }
}

/** Mockup "Following — nobody live, who is popular instead": the page always has something to watch. */
@Composable
private fun PopularInstead(popular: List<LiveStream>, focusLogin: String?, onOpen: (LiveStream) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val space = XtraTheme.space
    Column(Modifier.fillMaxSize().padding(top = space.gridTabs)) {
        Column(Modifier.padding(horizontal = space.page)) {
            // The shape stands above content-top and the text block above the shape's centre, as the file draws them.
            Row(
                Modifier.offset(y = -space.popularShapeLift),
                horizontalArrangement = Arrangement.spacedBy(space.stateActions), verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.testTag("popular-shape").size(XtraTheme.size.shapeState).clip(MaterialShapes.Cookie12Sided.toShape()).background(colors.primary), contentAlignment = Alignment.Center) {
                    Icon(painterResource(DesignR.drawable.ic_following), contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(XtraTheme.size.iconState))
                }
                Column(Modifier.offset(y = -space.popularTextLift), verticalArrangement = Arrangement.spacedBy(space.stateBody)) {
                    Text(stringResource(R.string.following_none_title), style = MaterialTheme.typography.displaySmall, color = colors.onSurface, maxLines = 2)
                    Text(stringResource(R.string.following_none_popular), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                }
            }
            Text(
                stringResource(R.string.following_popular), style = MaterialTheme.typography.headlineSmall, color = colors.onSurface,
                modifier = Modifier.padding(top = space.stateActions),
            )
        }
        Box(Modifier.weight(1f)) { StreamGrid(popular, focusLogin, top = space.stateActions, onOpen = onOpen) }
    }
}

@get:StringRes
private val FollowingTab.label: Int
    get() = when (this) {
        FollowingTab.Live -> R.string.following_tab_live
        FollowingTab.Videos -> R.string.following_tab_videos
        FollowingTab.Channels -> R.string.following_tab_channels
    }
