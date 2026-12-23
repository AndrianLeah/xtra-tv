package io.github.andrianleah.xtratv.feature.following

import androidx.annotation.StringRes
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.model.toInstantOrNull
import io.github.andrianleah.xtratv.core.settings.ChoiceSetting
import io.github.andrianleah.xtratv.core.settings.enumChoice
import java.text.Collator
import java.time.Instant

/** How the Channels tab lists the followed channels; [label] is its name on the Order pill and in the panel. */
enum class FollowedOrder(@StringRes val label: Int) {
    LastLive(R.string.following_order_last_live),
    Name(R.string.following_order_name),
    FollowedSince(R.string.following_order_followed),
}

/** The order chosen, remembered per person; saved under a key that must never be renamed. */
val FollowedOrderSetting: ChoiceSetting<FollowedOrder> =
    enumChoice("following_order", R.string.following_order, FollowedOrder.LastLive) { it.label }

/**
 * The channels in [order]. Last live: the live ones first, most watched first, then by when they were last live, newest
 * first, and the ones that never streamed last. Name: by [collator]. Followed since: newest follow first, unknown last.
 * Ties go by name, so the same channels always come in the same order.
 */
fun List<FollowedChannel>.ordered(order: FollowedOrder, collator: Collator): List<FollowedChannel> {
    val byName = compareBy(collator) { channel: FollowedChannel -> channel.displayName }.thenBy { it.login }
    return when (order) {
        FollowedOrder.Name -> sortedWith(byName)
        FollowedOrder.LastLive -> withLastLive().sortedWith(lastLiveFirst(byName)).map { it.first }
        FollowedOrder.FollowedSince -> map { it to it.followedAt.toInstantOrNull() }
            .sortedWith(
                compareBy<Pair<FollowedChannel, Instant?>> { (_, followed) -> followed == null }
                    .thenByDescending { (_, followed) -> followed }
                    .thenBy(byName) { (channel, _) -> channel },
            )
            .map { it.first }
    }
}

/**
 * The ids of the [count] channels the Videos tab asks about: the live ones first (most watched first), then by when they
 * were last live, newest first. A channel that never streamed has no videos to ask for, so it is left out.
 */
fun recentlyLive(channels: List<FollowedChannel>, count: Int = 30): List<String> =
    channels.withLastLive()
        .filter { (channel, lastLive) -> channel.viewers != null || lastLive != null }
        .sortedWith(lastLiveFirst(compareBy { it.login }))
        .take(count)
        .map { (channel, _) -> channel.id }

/** Each channel with when it was last live, read once and not at each comparison. */
private fun List<FollowedChannel>.withLastLive(): List<Pair<FollowedChannel, Instant?>> = map { it to it.lastLiveAt.toInstantOrNull() }

/**
 * The live channels first, most watched first, then by when they were last live, newest first, and the ones that never
 * streamed last; ties go by [ties].
 */
private fun lastLiveFirst(ties: Comparator<FollowedChannel>): Comparator<Pair<FollowedChannel, Instant?>> =
    compareBy<Pair<FollowedChannel, Instant?>> { (channel, lastLive) -> if (channel.viewers != null) 0 else if (lastLive != null) 1 else 2 }
        .thenByDescending { (channel, _) -> channel.viewers }
        .thenByDescending { (_, lastLive) -> lastLive }
        .thenBy(ties) { (channel, _) -> channel }
