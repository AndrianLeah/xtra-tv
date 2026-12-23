package io.github.andrianleah.xtratv.feature.player.shared

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UntilAnsweredTest {
    @Test
    fun eachWaitIsTwiceTheLastUpToTheLongest() = runTest {
        val asked = mutableListOf<Long>()
        val answer = untilAnswered(firstWaitMs = 5_000, maxWaitMs = 15_000) {
            asked += currentTime
            when (asked.size) {
                1 -> throw IOException("lost")
                in 2..4 -> null
                else -> "here"
            }
        }
        assertEquals("here", answer)
        assertEquals(listOf(0L, 5_000L, 15_000L, 30_000L, 45_000L), asked)
    }

    @Test
    fun itEndsWithItsCoroutine() = runTest {
        val asking = launch { val _ = untilAnswered<String> { null } }
        testScheduler.advanceTimeBy(60_000)
        asking.cancel()
        asking.join()
        assertTrue(asking.isCancelled)
    }
}
