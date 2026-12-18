package io.github.andrianleah.xtratv.core.player

import io.github.andrianleah.xtratv.core.model.Video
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

    private class Positions(private val saved: Map<String, Long>, private val fails: Boolean = false) : ResumePositions {
        var asked = 0
        override suspend fun get(videoId: String): Long? {
            asked++
            if (fails) throw IOException("unreadable")
            return saved[videoId]
        }
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
    }

    private fun TestScope.watched(positions: Positions) = WatchedShares(this, positions)

    @Test
    fun refreshGivesEachVideosShare() = runTest(StandardTestDispatcher()) {
        val watched = watched(Positions(mapOf("v1" to 500_000)))
        watched.refresh(listOf(v1, v2))
        runCurrent()
        assertEquals(mapOf("v1" to 0.5f), watched.shares.value)
    }

    @Test
    fun theSameListTwiceAsksOnce() = runTest(StandardTestDispatcher()) {
        val positions = Positions(mapOf("v1" to 500_000))
        val watched = watched(positions)
        val list = listOf(v1)
        watched.refresh(list)
        runCurrent()
        watched.refresh(list)
        runCurrent()
        assertEquals(1, positions.asked)
    }

    @Test
    fun refreshAgainAsksAgain() = runTest(StandardTestDispatcher()) {
        val positions = Positions(mapOf("v1" to 500_000))
        val watched = watched(positions)
        watched.refresh(listOf(v1))
        runCurrent()
        watched.refreshAgain()
        runCurrent()
        assertEquals(2, positions.asked)
    }

    @Test
    fun aFailureGivesNoShares() = runTest(StandardTestDispatcher()) {
        val watched = watched(Positions(mapOf("v1" to 500_000), fails = true))
        watched.refresh(listOf(v1))
        runCurrent()
        assertEquals(emptyMap<String, Float>(), watched.shares.value)
    }
}
