package io.github.andrianleah.xtratv.feature.following

import io.github.andrianleah.xtratv.core.model.FollowedChannel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.Collator
import java.util.Locale

class FollowedOrderTest {
    private val collator = Collator.getInstance(Locale.ENGLISH).apply { strength = Collator.PRIMARY }

    private fun channel(name: String, viewers: Int? = null, lastLiveAt: String? = null, followedAt: String? = null) =
        FollowedChannel(name, name.lowercase(), name, null, null, followedAt, lastLiveAt, viewers)

    private fun List<FollowedChannel>.names(order: FollowedOrder) = ordered(order, collator).map { it.displayName }

    @Test
    fun lastLivePutsLiveFirstByViewers() {
        val channels = listOf(
            channel("yesterday", lastLiveAt = "2026-12-16T20:00:00Z"),
            channel("small", viewers = 10, lastLiveAt = "2026-12-17T08:00:00Z"),
            channel("big", viewers = 48_100, lastLiveAt = "2026-12-17T06:00:00Z"),
            channel("lastWeek", lastLiveAt = "2026-12-10T20:00:00Z"),
        )
        assertEquals(listOf("big", "small", "yesterday", "lastWeek"), channels.names(FollowedOrder.LastLive))
    }

    /** Review focus 4: a channel that never streamed is still listed, after every one that did, by name. */
    @Test
    fun neverLiveComeLastUnderLastLive() {
        val channels = listOf(
            channel("zeta"),
            channel("longAgo", lastLiveAt = "2020-01-01T00:00:00Z"),
            channel("Alpha"),
            channel("live", viewers = 3, lastLiveAt = "2026-12-17T08:00:00Z"),
        )
        assertEquals(listOf("live", "longAgo", "Alpha", "zeta"), channels.names(FollowedOrder.LastLive))
    }

    @Test
    fun nameIgnoresCase() {
        val channels = listOf(channel("charlie"), channel("Bravo"), channel("alpha"))
        assertEquals("by letters, not by code points", listOf("alpha", "Bravo", "charlie"), channels.names(FollowedOrder.Name))
    }

    @Test
    fun followedSinceNewestFirst() {
        val channels = listOf(
            channel("old", followedAt = "2021-03-01T00:00:00Z"),
            channel("unknown"),
            channel("new", followedAt = "2026-12-01T00:00:00Z"),
        )
        assertEquals(listOf("new", "old", "unknown"), channels.names(FollowedOrder.FollowedSince))
    }

    private fun ids(vararg channels: FollowedChannel) = recentlyLive(channels.toList())

    @Test
    fun recentlyLiveTakesLiveFirstThenTheNewest() {
        val old = channel("old", lastLiveAt = "2026-12-01T20:00:00Z")
        val recent = channel("recent", lastLiveAt = "2026-12-16T20:00:00Z")
        // A stream started hours ago is older than another channel's later, finished broadcast; live still comes first.
        val live = channel("live", viewers = 5, lastLiveAt = "2026-12-10T08:00:00Z")
        val liveUnknown = channel("liveUnknown", viewers = 3)
        assertEquals(listOf("live", "liveUnknown", "recent", "old"), ids(old, recent, liveUnknown, live))
    }

    @Test
    fun recentlyLiveLeavesOutTheNeverLive() {
        assertEquals(listOf("seen"), ids(channel("never"), channel("seen", lastLiveAt = "2026-12-16T20:00:00Z")))
    }

    @Test
    fun recentlyLiveStopsAtThirty() {
        val channels = (0 until 40).map { channel("c%02d".format(it), lastLiveAt = "2026-11-%02dT20:00:00Z".format(it % 28 + 1)) }
        assertEquals(30, recentlyLive(channels).size)
        assertEquals(3, recentlyLive(channels, count = 3).size)
    }

    /** The Videos tab asks about the channels at the head of Last live. */
    @Test
    fun recentlyLiveAreTheFirstOfLastLive() {
        val channels = listOf(channel("never")) + (0 until 40).map {
            channel("c%02d".format(it), viewers = if (it % 7 == 0) 100 + it else null, lastLiveAt = "2026-11-%02dT%02d:00:00Z".format(it % 28 + 1, it % 24))
        }
        assertEquals(channels.names(FollowedOrder.LastLive).take(30), recentlyLive(channels))
    }
}
