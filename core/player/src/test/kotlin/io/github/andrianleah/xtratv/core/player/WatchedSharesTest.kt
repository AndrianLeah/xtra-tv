package io.github.andrianleah.xtratv.core.player

import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.Video
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class WatchedSharesTest {
    private val v1 = Video("v1", "One", 1_000, "2026-12-11T10:00:00Z", 0, null, "luna", "Luna")
    private val v2 = Video("v2", "Two", 1_000, "2026-12-11T10:00:00Z", 0, null, "luna", "Luna")

    /** Answers from [saved] (which a test may change); [gate], when set, holds the first answer until it is completed. */
    private class Positions(var saved: Map<String, Long>, private val fails: Boolean = false, private val gate: CompletableDeferred<Unit>? = null) : ResumePositions {
        var asked = 0
        override suspend fun get(videoId: String): Long? {
            asked++
            if (fails) throw IOException("unreadable")
            if (asked == 1) gate?.await()
            return saved[videoId]
        }
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
    }

    private fun TestScope.watched(positions: Positions) = WatchedShares(this, positions)

    private fun ready(vararg videos: Video) = Paged.Ready(videos.toList(), More.End)

    @Test
    fun aReadyListGivesEachVideosShare() = runTest(StandardTestDispatcher()) {
        val watched = watched(Positions(mapOf("v1" to 500_000)))
        watched.show(ready(v1, v2))
        runCurrent()
        assertEquals(mapOf("v1" to 0.5f), watched.shares.value)
    }

    @Test
    fun theSameListTwiceAsksOnce() = runTest(StandardTestDispatcher()) {
        val positions = Positions(mapOf("v1" to 500_000))
        val watched = watched(positions)
        val items = listOf(v1)
        watched.show(Paged.Ready(items, More.Idle))
        runCurrent()
        watched.show(Paged.Ready(items, More.Loading))
        runCurrent()
        assertEquals(1, positions.asked)
    }

    @Test
    fun refreshAgainAsksAgain() = runTest(StandardTestDispatcher()) {
        val positions = Positions(mapOf("v1" to 500_000))
        val watched = watched(positions)
        watched.show(ready(v1))
        runCurrent()
        positions.saved = mapOf("v1" to 750_000)
        watched.refreshAgain()
        runCurrent()
        assertEquals(2, positions.asked)
        assertEquals(mapOf("v1" to 0.75f), watched.shares.value)
    }

    @Test
    fun refreshAgainAsksNothingWhileTheListIsNotReady() = runTest(StandardTestDispatcher()) {
        val positions = Positions(mapOf("v1" to 500_000))
        val watched = watched(positions)
        watched.show(ready(v1))
        runCurrent()
        watched.show(Paged.Loading)
        watched.refreshAgain()
        runCurrent()
        assertEquals(1, positions.asked)
    }

    @Test
    fun aListThatIsNotReadyAsksNothing() = runTest(StandardTestDispatcher()) {
        val positions = Positions(mapOf("v1" to 500_000))
        val watched = watched(positions)
        watched.show(Paged.Loading)
        watched.show(Paged.Empty)
        watched.show(Paged.Unreachable)
        watched.refreshAgain()
        runCurrent()
        assertEquals(0, positions.asked)
    }

    @Test
    fun aNewerRefreshCancelsOneStillRunning() = runTest(StandardTestDispatcher()) {
        val gate = CompletableDeferred<Unit>()
        val positions = Positions(mapOf("v1" to 500_000, "v2" to 250_000), gate = gate)
        val watched = watched(positions)
        watched.show(ready(v1))
        runCurrent() // the first ask is waiting on the gate
        watched.show(ready(v2))
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(mapOf("v2" to 0.25f), watched.shares.value)
    }

    @Test
    fun aFailureGivesNoShares() = runTest(StandardTestDispatcher()) {
        val watched = watched(Positions(mapOf("v1" to 500_000), fails = true))
        watched.show(ready(v1))
        runCurrent()
        assertEquals(emptyMap<String, Float>(), watched.shares.value)
    }
}
