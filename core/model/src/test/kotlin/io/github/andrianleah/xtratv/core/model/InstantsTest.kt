package io.github.andrianleah.xtratv.core.model

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InstantsTest {
    @Test
    fun anIsoTimeWithZParses() {
        assertEquals(Instant.parse("2026-12-18T08:00:00Z"), "2026-12-18T08:00:00Z".toInstantOrNull())
    }

    @Test
    fun fractionalSecondsParse() {
        assertEquals(Instant.ofEpochSecond(1_797_580_800, 123_000_000), "2026-12-18T08:00:00.123Z".toInstantOrNull())
    }

    @Test
    fun noTimeBlankOrUnparsableGivesNull() {
        assertNull(null.toInstantOrNull())
        assertNull("".toInstantOrNull())
        assertNull("  ".toInstantOrNull())
        assertNull("soon".toInstantOrNull())
    }
}
