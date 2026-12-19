package io.github.andrianleah.xtratv.core.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrentResumePositionsTest {
    private class Memory : ResumePositions {
        val saved = mutableMapOf<String, Long>()
        override suspend fun get(videoId: String) = saved[videoId]
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) { saved[videoId] = ms }
        override suspend fun entry(videoId: String) = saved[videoId]?.let { SavedPosition(it, savedAtMs = 1_000) }
    }

    @Test
    fun positionsFollowTheCurrentPerson() = runTest {
        val a = Memory()
        val b = Memory()
        val current = MutableStateFlow<ResumePositions?>(a)
        val positions = CurrentResumePositions(current)

        positions.set("v1", 120_000, 3_600_000)
        current.value = b

        assertNull(positions.get("v1"))
        current.value = a
        assertEquals(120_000L, positions.get("v1"))
    }

    /** The current person's own entry, with the time it was saved (the default would drop it). */
    @Test
    fun theEntryKeepsItsTime() = runTest {
        val a = Memory()
        val positions = CurrentResumePositions(MutableStateFlow(a))

        positions.set("v1", 120_000, 3_600_000)

        assertEquals(SavedPosition(120_000, 1_000), positions.entry("v1"))
        assertNull(CurrentResumePositions(MutableStateFlow(null)).entry("v1"))
    }

    @Test
    fun withNobodyNothingIsSaved() = runTest {
        val positions = CurrentResumePositions(MutableStateFlow(null))

        positions.set("v1", 120_000, 3_600_000)

        assertNull(positions.get("v1"))
    }
}
