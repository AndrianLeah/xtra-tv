package io.github.andrianleah.xtratv.core.watch

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RaidWatchTest {
    private val createdAtSec = 1_797_662_869L

    private fun raid(id: String = "r1", jitter: Int = 2, force: Int = 90) = Raid(
        id = id,
        targetId = "1002",
        targetLogin = "driftwave",
        targetName = "DriftWave",
        targetPicture = null,
        targetCategory = null,
        targetViewers = null,
        createdAtSec = createdAtSec,
        forceSeconds = force,
        jitterSeconds = jitter,
    )

    private class Rig(val watch: RaidWatch, val followed: MutableList<Raid>)

    private fun TestScope.rig(): Rig {
        val watch = RaidWatch(
            scope = backgroundScope,
            nowMs = { createdAtSec * 1000 + testScheduler.currentTime },
            random = { it - 1 },
        )
        val followed = mutableListOf<Raid>()
        backgroundScope.launch { watch.follow.collect { followed += it } }
        runCurrent()
        return Rig(watch, followed)
    }

    @Test
    fun anUpdateShowsTheCard() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        assertEquals(RaidState(raid(), going = false), rig.watch.card.value)
    }

    @Test
    fun otherEventsAreIgnored() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.Reconnected)
        assertNull(rig.watch.card.value)
    }

    @Test
    fun goFollowsOnceAfterTheJitter() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        repeat(5) { rig.watch.on(HermesEvent.RaidGo(raid())) }
        assertTrue(rig.watch.card.value!!.going)
        advanceTimeBy(1_999)
        runCurrent()
        assertTrue(rig.followed.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(raid()), rig.followed)
        assertNull(rig.watch.card.value)
        rig.watch.on(HermesEvent.RaidGo(raid()))
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        advanceTimeBy(10_000)
        assertEquals(1, rig.followed.size)
        assertNull(rig.watch.card.value)
    }

    @Test
    fun goWithoutJitterFollowsAtOnce() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidGo(raid(jitter = 0)))
        runCurrent()
        assertEquals(listOf(raid(jitter = 0)), rig.followed)
        assertNull(rig.watch.card.value)
    }

    @Test
    fun stayHereClosesTheCardAndNeverFollows() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        rig.watch.on(HermesEvent.RaidGo(raid()))
        advanceTimeBy(500)
        rig.watch.stayHere()
        assertNull(rig.watch.card.value)
        advanceTimeBy(10_000)
        runCurrent()
        assertTrue(rig.followed.isEmpty())
        assertEquals("r1", rig.watch.stayed.value?.id)
    }

    @Test
    fun aStayedRaidDoesNotComeBack() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        rig.watch.stayHere()
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        rig.watch.on(HermesEvent.RaidGo(raid()))
        advanceTimeBy(10_000)
        assertNull(rig.watch.card.value)
        assertTrue(rig.followed.isEmpty())
    }

    @Test
    fun aNewRaidShowsAgain() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidUpdate(raid("r1")))
        rig.watch.stayHere()
        rig.watch.on(HermesEvent.RaidUpdate(raid("r2")))
        assertEquals("r2", rig.watch.card.value?.raid?.id)
        assertFalse(rig.watch.card.value!!.going)
    }

    @Test
    fun aCancelledRaidLosesItsCard() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        rig.watch.on(HermesEvent.RaidCancel("other"))
        assertEquals("r1", rig.watch.card.value?.raid?.id)
        rig.watch.on(HermesEvent.RaidCancel("r1"))
        assertNull(rig.watch.card.value)
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        assertNull(rig.watch.card.value)
    }

    @Test
    fun aCancelDuringTheFollowWaitCancelsTheFollow() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidGo(raid()))
        advanceTimeBy(1_000)
        rig.watch.on(HermesEvent.RaidCancel("r1"))
        assertNull(rig.watch.card.value)
        advanceTimeBy(10_000)
        runCurrent()
        assertTrue(rig.followed.isEmpty())
    }

    /** Stay here, then the streamer calls the raid off: it never went anywhere, so nothing was stayed away from. */
    @Test
    fun aCancelAfterStayHereForgetsTheStayedRaid() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        rig.watch.stayHere()
        rig.watch.on(HermesEvent.RaidCancel("other"))
        assertEquals("r1", rig.watch.stayed.value?.id)
        rig.watch.on(HermesEvent.RaidCancel("r1"))
        assertNull(rig.watch.stayed.value)
    }

    @Test
    fun aSilentRaidGoesFiveSecondsAfterItsTime() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        advanceTimeBy(94_999)
        runCurrent()
        assertEquals("r1", rig.watch.card.value?.raid?.id)
        advanceTimeBy(1)
        runCurrent()
        assertNull(rig.watch.card.value)
        assertTrue(rig.followed.isEmpty())
        rig.watch.on(HermesEvent.RaidGo(raid()))
        assertTrue(rig.watch.card.value!!.going)
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(1, rig.followed.size)
    }

    @Test
    fun clearForgetsEverything() = runTest {
        val rig = rig()
        rig.watch.on(HermesEvent.RaidUpdate(raid()))
        rig.watch.on(HermesEvent.RaidGo(raid()))
        rig.watch.stayHere()
        rig.watch.on(HermesEvent.RaidUpdate(raid("r2")))
        rig.watch.on(HermesEvent.RaidGo(raid("r2")))
        advanceTimeBy(500)
        rig.watch.clear()
        advanceTimeBy(100_000)
        runCurrent()
        assertTrue(rig.followed.isEmpty())
        assertNull(rig.watch.card.value)
        assertNull(rig.watch.stayed.value)
        rig.watch.on(HermesEvent.RaidUpdate(raid("r1")))
        assertEquals("r1", rig.watch.card.value?.raid?.id)
    }
}
