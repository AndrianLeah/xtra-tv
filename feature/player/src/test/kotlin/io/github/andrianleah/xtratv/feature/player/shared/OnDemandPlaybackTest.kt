package io.github.andrianleah.xtratv.feature.player.shared

import io.github.andrianleah.xtratv.feature.player.FakePlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnDemandPlaybackTest {
    private val player = FakePlayer()
    private var listed = 0L
    private val video = OnDemandPlayback(player, endSlackMs = 1_000) { listed }

    /** Near its end it has ended; anywhere else, or with no length at all, it failed. */
    @Test
    fun aVideoThatStopsHasEndedOrFailed() = runTest {
        val ends = mutableListOf<Boolean>()
        backgroundScope.launch { video.ends.collect { ends += it } }
        runCurrent()
        fun stopsAt(ms: Long) = run { player.position = ms; player.ended.tryEmit(Unit); runCurrent() }

        video.open()
        stopsAt(29_500)
        listed = 30_000
        stopsAt(29_500)
        stopsAt(28_500)
        player.duration = 28_600
        stopsAt(28_500)
        assertEquals(listOf(false, true, false, true), ends)

        video.leave { }
        stopsAt(28_500)
        assertEquals("another screen's video", 4, ends.size)
    }

    @Test
    fun leavingReadsThePositionBeforeThePlayerStops() {
        val done = mutableListOf<String>()
        video.leave { done += "not shown yet" }
        video.open()
        video.leave { done += "stops: ${player.stops}" }
        video.leave { done += "gone already" }
        assertEquals(listOf("stops: 0"), done)
        assertEquals(1, player.stops)
    }

    @Test
    fun comingBackOpensAgainUnlessItIsStillThereOrHadEnded() {
        var opened = 0
        val open = { opened++; video.open() }
        video.comeBack(ended = false, open)
        assertEquals(1, opened)
        video.comeBack(ended = false, open)
        assertEquals("never left", 1, opened)
        video.leave { }
        video.comeBack(ended = true, open)
        assertEquals("the end screen stays", 1, opened)
        assertEquals("and is shown", true, video.active)
    }
}
