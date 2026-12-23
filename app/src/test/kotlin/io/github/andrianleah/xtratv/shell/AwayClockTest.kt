package io.github.andrianleah.xtratv.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Coming back after at least half an hour away counts as a start (Andrian: "Dopo 30 minuti fuori"). */
class AwayClockTest {
    private var now = 1_000_000L
    private val clock = AwayClock { now }

    @Test
    fun theFirstStartIsNotAReturn() = assertFalse(clock.started())

    @Test
    fun backWithinHalfAnHourContinues() {
        clock.stopped()
        now += 29 * 60_000L
        assertFalse(clock.started())
    }

    /** Review Focus 4. */
    @Test
    fun awayLongerThanHalfAnHourStartsAgain() {
        clock.stopped()
        now += 31 * 60_000L
        assertTrue(clock.started())
    }

    /** Android killed the app behind another one: the screens it kept are the last person's, and the start rule asks who watches. */
    @Test
    fun aNewProcessKeepsNoScreens() = assertNull(clock.kept("the screens"))

    /** The TV's language changed: Android makes the activity again, and the person stays where they were. */
    @Test
    fun aNewActivityInTheSameProcessKeepsThem() {
        val _ = clock.kept(null)
        clock.stopped()
        now += 1_000
        assertEquals("the screens", clock.kept("the screens"))
    }

    @Test
    fun aNewActivityAfterHalfAnHourKeepsNone() {
        val _ = clock.kept(null)
        clock.stopped()
        now += 31 * 60_000L
        assertNull(clock.kept("the screens"))
    }
}
