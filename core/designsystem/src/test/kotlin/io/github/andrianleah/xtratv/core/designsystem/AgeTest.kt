package io.github.andrianleah.xtratv.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant

class AgeTest {
    private val now = Instant.parse("2026-12-13T20:00:00Z")
    private fun ago(duration: Duration) = relativeAge(now.minus(duration), now)

    @Test
    fun ageUsesTheLargestUnitThatFits() {
        assertEquals(AgeUnit.Minutes to 1L, ago(Duration.ofSeconds(10)))
        assertEquals(AgeUnit.Hours to 5L, ago(Duration.ofHours(5).plusMinutes(40)))
        assertEquals(AgeUnit.Days to 2L, ago(Duration.ofDays(2)))
        assertEquals(AgeUnit.Weeks to 3L, ago(Duration.ofDays(23)))
        assertEquals(AgeUnit.Months to 2L, ago(Duration.ofDays(61)))
        assertEquals(AgeUnit.Years to 1L, ago(Duration.ofDays(400)))
    }

    @Test
    fun durationsShowHoursOnlyWhenThereAreSome() {
        assertEquals("4:12:08", formatDuration(4 * 3_600 + 12 * 60 + 8L))
        assertEquals("29:41", formatDuration(1_781))
        assertEquals("0:30", formatDuration(30))
        assertEquals("0:05", formatDuration(5))
        assertEquals("0:00", formatDuration(-95))
    }
}
