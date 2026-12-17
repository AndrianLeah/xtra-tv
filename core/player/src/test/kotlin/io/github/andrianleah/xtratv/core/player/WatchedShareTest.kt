package io.github.andrianleah.xtratv.core.player

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchedShareTest {
    private class Saved(private val ms: Map<String, Long>) : ResumePositions {
        override suspend fun get(videoId: String): Long? = ms[videoId]
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
    }

    @Test
    fun theShareIsHowFarTheVideoWasLeft() = runTest {
        assertEquals(0.25f, Saved(mapOf("a" to 150_000)).share("a", 600)!!, 0.0001f)
    }

    @Test
    fun noSavedPositionOrNoLengthHasNoShare() = runTest {
        assertNull(Saved(emptyMap()).share("a", 600))
        assertNull(Saved(mapOf("a" to 1_000)).share("a", 0))
    }

    @Test
    fun aPositionPastTheEndIsAWholeVideo() = runTest {
        assertEquals(1f, Saved(mapOf("a" to 900_000)).share("a", 600)!!, 0f)
    }
}
