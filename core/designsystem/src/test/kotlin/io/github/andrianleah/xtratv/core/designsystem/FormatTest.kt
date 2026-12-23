package io.github.andrianleah.xtratv.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.util.Locale

class FormatTest {
    private val italian = Locale.forLanguageTag("it")

    @Test
    fun viewersAreCompact() {
        assertEquals("740", formatViewers(740, Locale.ENGLISH))
        assertEquals("4.2K", formatViewers(4_200, Locale.ENGLISH))
        assertEquals("4,2K", formatViewers(4_200, italian))
        assertEquals("12.3K", formatViewers(12_345, Locale.ENGLISH))
        assertEquals("1.3M", formatViewers(1_250_000, Locale.ENGLISH))
        assertEquals("999.9K", formatViewers(999_949, Locale.ENGLISH))
        assertEquals("never 1000K", "1M", formatViewers(999_950, Locale.ENGLISH))
    }

    @Test
    fun uptimeIsHoursMinutesSeconds() {
        val start = Instant.parse("2026-12-13T08:00:00Z")
        assertEquals("1:12:03", formatUptime(start, start.plusSeconds(3_600 + 12 * 60 + 3)))
        assertEquals("12:03", formatUptime(start, start.plusSeconds(12 * 60 + 3)))
        assertEquals("", formatUptime(null, start))
    }
}
