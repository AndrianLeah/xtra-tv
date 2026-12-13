package io.github.andrianleah.xtratv.core.player

import io.github.andrianleah.xtratv.core.settings.settingsDataStore
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ResumePositionsTest {
    @get:Rule val folder = TemporaryFolder()

    private val hour = 3_600_000L

    /** Review Focus 3: no prompt for the first minute or the last 5 %. */
    @Test
    fun resumeOnlyInTheMiddle() {
        assertFalse(shouldResume(null, hour))
        assertFalse(shouldResume(30_000, hour))
        assertTrue(shouldResume(hour / 2, hour))
        assertFalse(shouldResume(hour * 97 / 100, hour))
        assertFalse(shouldResume(hour / 2, 0))
    }

    @Test
    fun positionsAreKeptPerVideo() = runTest {
        val positions = DataStoreResumePositions(settingsDataStore(folder.newFile("vod_positions.preferences_pb").toOkioPath(), backgroundScope))
        positions.set("1", 600_000, hour)
        positions.set("2", 900_000, hour)
        assertEquals(600_000L, positions.get("1"))
        assertEquals(900_000L, positions.get("2"))
        assertNull(positions.get("3"))
    }

    /** Watched to the end (or barely started): nothing to come back to, so the slot is freed. */
    @Test
    fun finishedVideoIsForgotten() = runTest {
        val positions = DataStoreResumePositions(settingsDataStore(folder.newFile("vod_positions.preferences_pb").toOkioPath(), backgroundScope))
        positions.set("1", 600_000, hour)
        positions.set("1", hour - 1_000, hour)
        assertNull(positions.get("1"))
    }

    @Test
    fun oldestPositionsAreForgotten() = runTest {
        val positions = DataStoreResumePositions(settingsDataStore(folder.newFile("vod_positions.preferences_pb").toOkioPath(), backgroundScope))
        for (i in 1..101) positions.set("v$i", 600_000L + i, hour)

        assertNull(positions.get("v1"))
        assertEquals(600_002L, positions.get("v2"))
        assertEquals(600_101L, positions.get("v101"))

        // Watching an old one again makes it the most recent.
        positions.set("v2", 700_000, hour)
        positions.set("v102", 600_000, hour)
        assertEquals(700_000L, positions.get("v2"))
        assertNull(positions.get("v3"))
    }
}
