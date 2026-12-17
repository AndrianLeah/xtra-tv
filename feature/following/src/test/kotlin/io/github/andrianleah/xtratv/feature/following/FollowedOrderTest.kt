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
}
