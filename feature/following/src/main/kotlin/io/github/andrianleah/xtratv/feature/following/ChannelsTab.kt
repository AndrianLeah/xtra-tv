package io.github.andrianleah.xtratv.feature.following

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.ChannelTile
import io.github.andrianleah.xtratv.core.designsystem.ChoiceGroup
import io.github.andrianleah.xtratv.core.designsystem.ChoicePanel
import io.github.andrianleah.xtratv.core.designsystem.ChoiceRow
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.TileGrid
import io.github.andrianleah.xtratv.core.designsystem.TileGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.channelKey
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import java.time.Instant
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * The Channels tab (mockups "Following — Channels tab" and "Following — follows nobody"), its list in [order]. While the
 * Order panel is open ([ordering]) nothing here takes the focus: the panel keeps it, and Back still closes it.
 */
@Composable
internal fun ChannelsTab(
    state: TabState<FollowedChannel>,
    order: FollowedOrder,
    lastChannel: String?,
    ordering: Boolean,
    onChannel: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when (state) {
        TabState.Loading -> TileGridSkeleton(top = XtraTheme.space.gridTabs, topRoom = true, packed = true)
        is TabState.Ready -> Channels(state.items, order, lastChannel, ordering, onChannel)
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
            // Emptied under the open panel, the list has no Order pill to go back to: Search takes the focus when it closes.
            LaunchedEffect(ordering) { if (!ordering) focus.requestFocus() }
        }
        is TabState.Unreachable -> Unreachable(state.retryInSec, onRetry, takeFocus = !ordering)
    }
}

/**
 * Every followed channel as a tile, `result` wide and `grid-column` apart from the left, the first row under the tabs with
 * `grid-top` of room above it. [lastChannel]'s tile has the focus on return; a new [order] shows the list from its first tile.
 */
@Composable
private fun Channels(channels: List<FollowedChannel>, order: FollowedOrder, lastChannel: String?, ordering: Boolean, onChannel: (String) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { Instant.now() }
    // Read once, when the list shows: it takes the focus unless the Order panel has it. The grid takes the focus again
    // whenever takeFocus turns true, so `!ordering` itself would take it from the Order pill as the panel closes.
    val takeFocus = remember { !ordering }
    TileGrid(
        channels, key = { channelKey(it.login) }, focusKey = lastChannel?.let(::channelKey), takeFocus = takeFocus,
        top = XtraTheme.space.gridTabs, resetKey = order, topRoom = true, packed = true,
    ) { channel, modifier ->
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
            modifier = modifier,
        )
    }
}

/**
 * Mockup "Following — Order panel, Last live chosen": the orders at the right edge, one group without a label, the
 * [chosen] one with the check and the focus. A pick chooses it; Back closes the panel.
 */
@Composable
internal fun OrderPanel(chosen: FollowedOrder, onPick: (FollowedOrder) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val rows = FollowedOrder.entries.map { ChoiceRow(it.name, stringResource(it.label), it == chosen) }
    ChoicePanel(stringResource(R.string.following_order), listOf(ChoiceGroup(null, rows) { onPick(FollowedOrder.valueOf(it)) }), onClose, modifier)
}
