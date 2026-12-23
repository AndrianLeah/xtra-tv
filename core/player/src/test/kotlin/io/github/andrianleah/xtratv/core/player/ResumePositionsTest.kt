package io.github.andrianleah.xtratv.core.player

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.settings.settingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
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
        assertTrue("an unknown length says nothing", shouldResume(hour / 2, 0))
        assertFalse(shouldResume(30_000, 0))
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

    /** The time it was saved, to weigh it against Twitch's; it goes with the position when the store forgets one. */
    @Test
    fun aSavedPositionKeepsItsTime() = runTest {
        val store = settingsDataStore(folder.newFile("vod_positions.preferences_pb").toOkioPath(), backgroundScope)
        var now = 1_797_663_062_000L
        val positions = DataStoreResumePositions(store, nowMs = { now })
        positions.set("1", 600_000, hour)
        now += 60_000
        positions.set("2", 900_000, hour)

        assertEquals(SavedPosition(600_000, 1_797_663_062_000L), positions.entry("1"))
        assertEquals(SavedPosition(900_000, 1_797_663_122_000L), positions.entry("2"))
        assertNull(positions.entry("3"))

        // Finished: forgotten, its time too; and the oldest, pushed out by the newest, likewise.
        positions.set("1", hour - 1_000, hour)
        for (i in 3..102) positions.set("$i", 600_000, hour)
        assertNull(positions.entry("1"))
        assertNull(positions.entry("2"))
        val keys = store.data.first().asMap().keys.map { it.name }
        assertFalse(keys.contains("t_1"))
        assertFalse(keys.contains("t_2"))
        assertTrue(keys.contains("t_102"))
    }

    /** Saved by an older version, before the time was kept: no time, so Twitch's, when there is one, is the newer. */
    @Test
    fun aPositionFromBeforeHasNoTime() = runTest {
        val store = settingsDataStore(folder.newFile("vod_positions.preferences_pb").toOkioPath(), backgroundScope)
        store.edit {
            it[longPreferencesKey("v_1")] = 600_000
            it[stringPreferencesKey("order")] = "1"
        }

        assertEquals(SavedPosition(600_000, 0), DataStoreResumePositions(store).entry("1"))
    }

    /** Left before the player knew the length: a position to come back to is saved, and one already saved is not forgotten. */
    @Test
    fun anUnknownLengthForgetsNothing() = runTest {
        val positions = DataStoreResumePositions(settingsDataStore(folder.newFile("vod_positions.preferences_pb").toOkioPath(), backgroundScope))
        positions.set("1", 600_000, 0)
        assertEquals(600_000L, positions.get("1"))
        positions.set("1", 5_000, 0)
        assertEquals(600_000L, positions.get("1"))
    }

    /** A list of forty cards asked the store forty times, and again for the whole list at each page. */
    @Test
    fun aListIsOneRead() = runTest {
        val file = settingsDataStore(folder.newFile("vod_positions.preferences_pb").toOkioPath(), backgroundScope)
        var reads = 0
        val counting = object : DataStore<Preferences> by file {
            override val data = file.data.onStart { reads++ }
        }
        val positions = DataStoreResumePositions(counting)
        positions.set("3", 900_000, hour)
        reads = 0

        val shares = positions.shares((1..40).map { Video("$it", "A title", 3_600, null, 10, null, "luna", "Luna") })

        assertEquals(mapOf("3" to 0.25f), shares)
        assertEquals(1, reads)
    }
}
