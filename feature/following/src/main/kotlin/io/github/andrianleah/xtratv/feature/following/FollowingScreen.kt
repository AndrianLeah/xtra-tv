@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.feature.following

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.Tabs
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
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
    LaunchedEffect(state) { if (state == FollowingState.SignedOut) onSignedOut() }
    FollowingContent(
        state = state,
        lastOpened = lastWatched ?: viewModel.lastOpened,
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
    )
}

/**
 * Mockups "Following — nine live", "Following · loading", "Following — nobody live", "Following — can't reach Twitch",
 * "Following — Videos tab", "Following — Channels tab" and "Following — Order panel": [state] is the Live tab's, [tabs] the
 * others'. [lastChannel]: the channel opened last from the Channels tab, [lastVideo]: the video opened last from the Videos
 * tab; their cards are focused on return.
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
) {
    val topNav = LocalTopNav.current
    val space = XtraTheme.space
    var ordering by remember { mutableStateOf(false) }
    val orderPill = remember { FocusRequester() }
    val selectedTab = remember { FocusRequester() }
    val closeOrder = {
        orderPill.requestFocus()
        ordering = false
    }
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
                    TabsAndOrder(tabs, ordering, onTab, onOrder = { ordering = true }, orderPill, selectedTab)
                }
            },
            navigation = {
                if (topNav.items.isNotEmpty()) {
                    TopNavigation(topNav.items, FollowingRoute, { topNav.navigate(it.route) }, person = topNav.person, onPerson = topNav.onPerson)
                }
            },
        ) {
            when (tabs.tab) {
                FollowingTab.Live -> LiveTab(state, lastOpened, onOpen, onRetry)
                FollowingTab.Videos -> VideosTab(tabs.videos, tabs.colors, tabs.watched, lastVideo, onVideo, onRetryTab, selectedTab)
                FollowingTab.Channels -> ChannelsTab(tabs.channels, tabs.order, lastChannel, ordering, onChannel, onRetryTab)
            }
        }
        if (ordering) OrderPanel(tabs.order, onPick = { onOrder(it); closeOrder() }, onClose = closeOrder, Modifier.align(Alignment.TopEnd))
    }
}

/**
 * Live · Videos · Channels and, on Channels, the Order pill `pills` after them, centred on the tabs. Up from the list
 * lands on the tab in use, not on whichever is nearest, even under the pill. The pill stays while its panel is [ordering]:
 * the focus goes back to it.
 */
@Composable
private fun TabsAndOrder(tabs: FollowingTabs, ordering: Boolean, onTab: (FollowingTab) -> Unit, onOrder: () -> Unit, orderPill: FocusRequester, selected: FocusRequester) {
    Row(
        Modifier
            .height(XtraTheme.size.tab)
            .focusProperties { onEnter = { if (requestedFocusDirection != FocusDirection.Enter) selected.requestFocus() } }
            .focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tabs(
            labels = listOf(stringResource(R.string.following_tab_live), stringResource(R.string.following_tab_videos), stringResource(R.string.following_tab_channels)),
            selected = tabs.tab.ordinal,
            onSelect = { onTab(FollowingTab.entries[it]) },
            selectedFocus = selected,
        )
        // Nothing to order when nobody is followed (mockup "Following — follows nobody").
        if (tabs.tab == FollowingTab.Channels && (tabs.channels != TabState.Empty || ordering)) {
            Spacer(Modifier.width(XtraTheme.space.pills))
            PillButton(
                stringResource(tabs.order.label), onOrder,
                Modifier.wrapContentHeight(unbounded = true).testTag("order").focusRequester(orderPill),
                icon = DesignR.drawable.ic_quality,
            )
        }
    }
}

/** Today's Following, one `grid-tabs` lower, under the tabs; its messages at `state-tabs`, as Browse's. */
@Composable
private fun LiveTab(state: FollowingState, lastOpened: String?, onOpen: (LiveStream, List<LiveStream>) -> Unit, onRetry: () -> Unit) {
    val topNav = LocalTopNav.current
    val space = XtraTheme.space
    when (state) {
        FollowingState.Loading -> StreamGridSkeleton(top = space.gridTabs)
        is FollowingState.Live -> StreamGrid(state.streams, lastOpened, top = space.gridTabs) { onOpen(it, state.streams) }
        is FollowingState.NobodyLive -> if (state.popular.isEmpty()) {
            val focus = remember { FocusRequester() }
            StateMessage(
                title = stringResource(R.string.following_none_title),
                body = stringResource(R.string.following_none_body),
                modifier = Modifier.padding(top = space.stateTabs),
                content = { StateIcon(DesignR.drawable.ic_following) },
                action = { PillButton(stringResource(R.string.following_search), { topNav.navigate(SearchRoute) }, Modifier.focusRequester(focus), size = PillButtonSize.Large) },
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        } else {
            PopularInstead(state.popular, lastOpened) { onOpen(it, state.popular) }
        }
        is FollowingState.Unreachable -> Unreachable(state.retryInSec, onRetry)
        FollowingState.SignedOut -> Unit
    }
}

/** "Can't reach Twitch" under the tabs, with Try again, which takes the focus when it appears if [takeFocus] (Live and Channels). */
@Composable
internal fun Unreachable(retryInSec: Int, onRetry: () -> Unit, takeFocus: Boolean = true) {
    val focus = remember { FocusRequester() }
    StateMessage(
        title = stringResource(R.string.following_unreachable_title),
        body = stringResource(R.string.following_unreachable_body, retryInSec),
        modifier = Modifier.padding(top = XtraTheme.space.stateTabs),
        content = { StateIcon(DesignR.drawable.ic_info) },
        action = { PillButton(stringResource(R.string.following_retry), onRetry, Modifier.focusRequester(focus), size = PillButtonSize.Large) },
    )
    LaunchedEffect(Unit) { if (takeFocus) focus.requestFocus() }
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
private fun PopularInstead(popular: List<LiveStream>, lastOpened: String?, onOpen: (LiveStream) -> Unit) {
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
        Box(Modifier.weight(1f)) { StreamGrid(popular, lastOpened, top = space.stateActions, onOpen = onOpen) }
    }
}
