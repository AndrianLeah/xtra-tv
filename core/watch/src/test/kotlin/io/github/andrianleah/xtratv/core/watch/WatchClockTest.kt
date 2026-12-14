package io.github.andrianleah.xtratv.core.watch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchClockTest {
    private fun clock(vararg offsets: Int): WatchClock {
        val next = offsets.toMutableList()
        return WatchClock(nextOffset = { next.removeAt(0) })
    }

    @Test
    fun theFirstMinuteAfterTheOffset() {
        val clock = clock(17).apply { start(); update(playing = true, nowMs = 0) }
        assertEquals(17, clock.secondsOffset)
        assertNull(clock.takeMinuteIfDue(16_999))
        assertEquals(1, clock.takeMinuteIfDue(17_000))
        assertNull(clock.takeMinuteIfDue(17_001))
    }

    @Test
    fun thenEverySixtySeconds() {
        val clock = clock(0).apply { start(); update(playing = true, nowMs = 0) }
        assertEquals(1, clock.takeMinuteIfDue(0))
        assertNull(clock.takeMinuteIfDue(59_999))
        assertEquals(2, clock.takeMinuteIfDue(60_000))
        assertEquals(3, clock.takeMinuteIfDue(120_000))
    }

    @Test
    fun pausedTimeDoesNotCount() {
        val clock = clock(10).apply { start(); update(playing = true, nowMs = 0) }
        clock.update(playing = false, nowMs = 5_000)
        assertNull("paused for a long time: still 5 s played", clock.takeMinuteIfDue(600_000))
        clock.update(playing = true, nowMs = 600_000)
        assertNull(clock.takeMinuteIfDue(604_999))
        assertEquals(1, clock.takeMinuteIfDue(605_000))
    }

    @Test
    fun bufferingDoesNotCount() {
        val clock = clock(0).apply { start(); update(playing = true, nowMs = 0) }
        assertEquals(1, clock.takeMinuteIfDue(0))
        clock.update(playing = false, nowMs = 30_000)
        clock.update(playing = true, nowMs = 50_000)
        assertNull("20 s of buffering do not count", clock.takeMinuteIfDue(60_000))
        assertEquals(2, clock.takeMinuteIfDue(80_000))
    }

    @Test
    fun resetStartsAgain() {
        val clock = clock(5, 30).apply { start(); update(playing = true, nowMs = 0) }
        assertEquals(1, clock.takeMinuteIfDue(5_000))
        clock.reset()
        assertNull(clock.secondsOffset)
        assertNull("stopped: nothing is due", clock.takeMinuteIfDue(70_000))
        clock.start()
        clock.update(playing = true, nowMs = 100_000)
        assertEquals(30, clock.secondsOffset)
        assertNull(clock.takeMinuteIfDue(129_999))
        assertEquals("a new session counts from 1", 1, clock.takeMinuteIfDue(130_000))
    }
}
