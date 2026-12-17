package io.github.andrianleah.xtratv.feature.following

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.ChannelTile
import io.github.andrianleah.xtratv.core.designsystem.ChannelTileSkeleton
import io.github.andrianleah.xtratv.core.designsystem.GroupRow
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.RowTrailing
import io.github.andrianleah.xtratv.core.designsystem.SidePanel
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import java.time.Instant
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** The Channels tab (mockups "Following — Channels tab" and "Following — follows nobody"). */
@Composable
internal fun ChannelsTab(state: TabState<FollowedChannel>, lastChannel: String?, onChannel: (String) -> Unit, onRetry: () -> Unit) {
    when (state) {
        TabState.Loading -> ChannelGrid(rememberLazyGridState(), userScrollEnabled = false) { items(SKELETONS) { ChannelTileSkeleton() } }
        is TabState.Ready -> Channels(state.items, lastChannel, onChannel)
        TabState.Empty -> {
            val topNav = LocalTopNav.current
            val focus = remember { FocusRequester() }
            StateMessage(
                title = stringResource(R.string.following_channels_none_title),
                body = stringResource(R.string.following_channels_none_body),
                modifier = Modifier.padding(top = XtraTheme.space.stateTabs),
                content = { StateIcon(DesignR.drawable.ic_following) },
                action = {
                    PillButton(
                        stringResource(R.string.following_search), { topNav.navigate(SearchRoute) }, Modifier.focusRequester(focus),
                        icon = DesignR.drawable.ic_search, size = PillButtonSize.Large,
                    )
                },
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
        is TabState.Unreachable -> Unreachable(state.retryInSec, onRetry)
    }
}

/**
 * Every followed channel as a tile, focused once on [focusLogin]'s (else the first) when the grid appears. A reload can
 * take away the tile with the focus (a channel unfollowed from its page): the focus goes to the tile now in its place.
 */
@Composable
private fun Channels(channels: List<FollowedChannel>, focusLogin: String?, onChannel: (String) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { Instant.now() }
    val grid = rememberLazyGridState()
    val focus = remember { FocusRequester() }
    val focused = remember { FocusedTile() }
    var target by remember { mutableStateOf(focusLogin?.takeIf { login -> channels.any { it.login == login } } ?: channels.first().login) }
    // Read while composing, before the tile that leaves gives up the focus.
    val lost = remember(channels) { focused.login?.takeIf { login -> channels.none { it.login == login } } != null }
    LaunchedEffect(Unit) {
        grid.scrollToItem(channels.indexOfFirst { it.login == target }.coerceAtLeast(0))
        withFrameNanos { }
        focus.requestFocus()
    }
    LaunchedEffect(channels) {
        if (!lost) return@LaunchedEffect
        target = channels[focused.index.coerceAtMost(channels.lastIndex)].login
        withFrameNanos { }
        focus.requestFocus()
    }
    ChannelGrid(grid, Modifier.onFocusChanged { if (!it.hasFocus) focused.login = null }) {
        itemsIndexed(channels, key = { _, channel -> channel.login }) { index, channel ->
            val viewers = channel.viewers
            ChannelTile(
                channel.displayName, channel.avatarUrl, channel.colorHex, channel.login,
                status = if (viewers != null) {
                    stringResource(R.string.following_channel_live, formatViewers(viewers, locale))
                } else {
                    ageText(channel.lastLiveAt, now) ?: stringResource(R.string.following_never_live)
                },
                live = viewers != null,
                onClick = { onChannel(channel.login) },
                modifier = Modifier
                    .testTag("channel-${channel.login}")
                    .then(if (channel.login == target) Modifier.focusRequester(focus) else Modifier)
                    .onFocusChanged {
                        if (it.isFocused) {
                            focused.login = channel.login
                            focused.index = index
                        }
                    },
            )
        }
    }
}

/** Which tile has the focus, kept out of the composition's state: it only decides where the focus goes next. */
private class FocusedTile {
    var login: String? = null
    var index = 0
}

/** Tiles `result` wide, as many as fit, `grid-column` apart across and `grid-row` down; the first row under the tabs. */
@Composable
private fun ChannelGrid(state: LazyGridState, modifier: Modifier = Modifier, userScrollEnabled: Boolean = true, content: LazyGridScope.() -> Unit) {
    val space = XtraTheme.space
    LazyVerticalGrid(
        columns = GridCells.FixedSize(XtraTheme.size.result),
        state = state,
        contentPadding = PaddingValues(start = space.page, end = space.page, top = space.gridTop, bottom = space.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(space.gridColumn),
        verticalArrangement = Arrangement.spacedBy(space.gridRow),
        userScrollEnabled = userScrollEnabled,
        modifier = modifier.fillMaxSize().padding(top = space.gridTabs - space.gridTop),
        content = content,
    )
}

@Composable
private fun Unreachable(retryInSec: Int, onRetry: () -> Unit) {
    val focus = remember { FocusRequester() }
    StateMessage(
        title = stringResource(R.string.following_unreachable_title),
        body = stringResource(R.string.following_unreachable_body, retryInSec),
        modifier = Modifier.padding(top = XtraTheme.space.stateTabs),
        content = { StateIcon(DesignR.drawable.ic_info) },
        action = { PillButton(stringResource(R.string.following_retry), onRetry, Modifier.focusRequester(focus), size = PillButtonSize.Large) },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/**
 * Mockup "Following — Order panel, Last live chosen": the orders at the right edge, the [chosen] one with the check and
 * the focus. A pick chooses it; Back closes the panel.
 */
@Composable
internal fun OrderPanel(chosen: FollowedOrder, onPick: (FollowedOrder) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    SidePanel(
        stringResource(R.string.following_order),
        modifier.onPreviewKeyEvent {
            if (it.key == Key.Back || it.key == Key.Escape) {
                if (it.type == KeyEventType.KeyUp) onClose()
                true
            } else {
                false
            }
        },
    ) {
        FollowedOrder.entries.forEachIndexed { index, order ->
            val isChosen = order == chosen
            GroupRow(
                stringResource(order.label), { onPick(order) },
                Modifier.testTag("order-${order.name}").then(if (isChosen) Modifier.focusRequester(focus) else Modifier),
                trailing = if (isChosen) RowTrailing.Chosen else RowTrailing.None,
                panel = true, first = index == 0, last = index == FollowedOrder.entries.lastIndex, selected = isChosen,
            )
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** Two rows of tiles while the list loads. */
private const val SKELETONS = 14
