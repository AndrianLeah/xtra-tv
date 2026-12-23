package io.github.andrianleah.xtratv.feature.following

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.ChannelTile
import io.github.andrianleah.xtratv.core.designsystem.ChoicePanel
import io.github.andrianleah.xtratv.core.designsystem.FocusedMessage
import io.github.andrianleah.xtratv.core.designsystem.PagedContent
import io.github.andrianleah.xtratv.core.designsystem.TileGrid
import io.github.andrianleah.xtratv.core.designsystem.TileGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.channelKey
import io.github.andrianleah.xtratv.core.designsystem.enumChoiceGroup
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.model.Paged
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
    state: Paged<FollowedChannel>,
    order: FollowedOrder,
    lastChannel: String?,
    ordering: Boolean,
    onChannel: (String) -> Unit,
    onRetry: () -> Unit,
) {
    PagedContent(
        state,
        loading = { TileGridSkeleton(top = XtraTheme.space.gridTabs, topRoom = true, packed = true) },
        empty = {
            val topNav = LocalTopNav.current
            // Emptied under the open panel, the list has no Order pill to go back to: Search takes the focus when it closes.
            FocusedMessage(
                title = stringResource(R.string.following_channels_none_title), icon = DesignR.drawable.ic_following, top = XtraTheme.space.stateTabs,
                body = stringResource(R.string.following_channels_none_body), action = stringResource(R.string.following_search),
                onAction = { topNav.navigate(SearchRoute) }, actionIcon = DesignR.drawable.ic_search, takeFocus = !ordering,
            )
        },
        unreachable = { Unreachable(onRetry, takeFocus = !ordering) },
    ) { channels, _ -> Channels(channels, order, lastChannel, ordering, onChannel) }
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
    // No prefix: the panel has one group, and its rows keep the keys they have always had (`choice-LastLive`…).
    val orders = enumChoiceGroup(null, prefix = "", FollowedOrder.entries, chosen, { it.label }, onPick)
    ChoicePanel(stringResource(R.string.following_order), listOf(orders), onClose, modifier)
}
