package io.github.andrianleah.xtratv.feature.player.vod

import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.player.SavedPosition
import io.github.andrianleah.xtratv.core.twitch.TwitchPosition
import io.github.andrianleah.xtratv.core.twitch.ViewingHistorySource
import io.github.andrianleah.xtratv.feature.player.FakeHistory
import io.github.andrianleah.xtratv.feature.player.WatchPeople
import io.github.andrianleah.xtratv.feature.player.signedInPerson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch

@OptIn(ExperimentalCoroutinesApi::class)
class PositionSyncTest {
    private val id = "1000000001"
    private val hour = 3_600_000L

    /** The TV's own store: [saved] for any video (a throw when [fails]), and what was set, in order. */
    private class Local(var saved: SavedPosition? = null, private val fails: Boolean = false) : ResumePositions {
        val sets = mutableListOf<Triple<String, Long, Long>>()
        override suspend fun get(videoId: String) = entry(videoId)?.ms
        override suspend fun entry(videoId: String): SavedPosition? = if (fails) error("the disk said no") else saved
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) {
            if (fails) error("the disk said no")
            sets += Triple(videoId, ms, durationMs)
        }
    }

    @Test
    fun twitchNewerWins() = runTest {
        val sync = PositionSync(Local(SavedPosition(600_000, savedAtMs = 1_000)), FakeHistory(TwitchPosition(900_000, updatedAtMs = 2_000)), WatchPeople(signedInPerson))

        assertEquals(900_000L, sync.open(id))
    }

    @Test
    fun localNewerWins() = runTest {
        val sync = PositionSync(Local(SavedPosition(600_000, savedAtMs = 3_000)), FakeHistory(TwitchPosition(900_000, updatedAtMs = 2_000)), WatchPeople(signedInPerson))

        assertEquals(600_000L, sync.open(id))
    }

    /** Watched on the phone, never on this TV; or saved here by a version that kept no time. */
    @Test
    fun onlyTwitch() = runTest {
        val twitch = FakeHistory(TwitchPosition(900_000, updatedAtMs = 2_000))

        assertEquals(900_000L, PositionSync(Local(), twitch, WatchPeople(signedInPerson)).open(id))
        assertEquals(900_000L, PositionSync(Local(SavedPosition(600_000, savedAtMs = 0)), twitch, WatchPeople(signedInPerson)).open(id))
        assertEquals(900_000L, PositionSync(Local(fails = true), twitch, WatchPeople(signedInPerson)).open(id))
    }

    @Test
    fun onlyLocal() = runTest {
        assertEquals(600_000L, PositionSync(Local(SavedPosition(600_000, savedAtMs = 1_000)), FakeHistory(), WatchPeople(signedInPerson)).open(id))
        assertNull(PositionSync(Local(), FakeHistory(), WatchPeople(signedInPerson)).open(id))
    }

    /** Nobody, or someone whose sign-in Twitch refused: Twitch is neither asked nor told. */
    @Test
    fun signedOutIsLocalOnly() = runTest {
        for (people in listOf(WatchPeople(null), WatchPeople(signedInPerson.copy(needsSignIn = true)))) {
            val local = Local(SavedPosition(600_000, savedAtMs = 1_000))
            val twitch = FakeHistory(TwitchPosition(900_000, updatedAtMs = 2_000))
            val sync = PositionSync(local, twitch, people)

            assertEquals(600_000L, sync.open(id))
            sync.save(id, 700_000, hour)

            assertEquals(0, twitch.asked)
            assertEquals(emptyList<Triple<String, String, Int>>(), twitch.saves)
            assertEquals(listOf(Triple(id, 700_000L, hour)), local.sets)
        }
    }

    /** Quietly: the TV's position, and the save kept on the TV. */
    @Test
    fun twitchFailingIsLocalOnly() = runTest {
        val local = Local(SavedPosition(600_000, savedAtMs = 1_000))
        val sync = PositionSync(local, FakeHistory(TwitchPosition(900_000, updatedAtMs = 2_000), fails = true), WatchPeople(signedInPerson))

        assertEquals(600_000L, sync.open(id))
        sync.save(id, 700_000, hour)

        assertEquals(listOf(Triple(id, 700_000L, hour)), local.sets)
        assertNull(PositionSync(Local(), FakeHistory(fails = true), WatchPeople(signedInPerson)).open(id))
    }

    /** The token would be the new person's, the history the one who opened the video's: nothing more goes to Twitch. */
    @Test
    fun anotherPersonGetsNothingWrittenOnTwitch() = runTest {
        val people = WatchPeople(signedInPerson)
        val local = Local()
        val twitch = FakeHistory()
        val sync = PositionSync(local, twitch, people)
        sync.open(id)

        sync.save(id, 754_999, hour)
        assertEquals(listOf(Triple("7", id, 754)), twitch.saves)

        people.current.value = Person("p2", twitchId = "8", login = "other", displayName = "Other", pictureUrl = null)
        sync.save(id, 800_000, hour)
        people.current.value = signedInPerson.copy(needsSignIn = true)
        sync.save(id, 810_000, hour)

        assertEquals(listOf(Triple("7", id, 754)), twitch.saves)
        assertEquals(listOf(754_999L, 800_000L, 810_000L), local.sets.map { it.second })
    }

    /** Paused, buffering, or stopped while paused: the same second again is neither saved on the TV nor sent to Twitch. */
    @Test
    fun theSameSecondIsSavedOnce() = runTest {
        val local = Local()
        val twitch = FakeHistory()
        val sync = PositionSync(local, twitch, WatchPeople(signedInPerson))
        sync.open(id)

        sync.save(id, 754_000, hour)
        sync.save(id, 754_000, hour)
        sync.save(id, 754_900, hour)
        sync.save(id, 755_000, hour)
        sync.save(id, hour, hour)

        assertEquals(listOf(754_000L, 755_000L, hour), local.sets.map { it.second })
        assertEquals(listOf(754, 755, 3_600), twitch.saves.map { it.third })
    }

    /** A Twitch that never answers holds the opening 2 s at most, then the TV's position is the one. */
    @Test
    fun aSilentTwitchGivesTheLocalPositionAfterTwoSeconds() = runTest {
        val silent = object : ViewingHistorySource {
            override suspend fun position(videoId: String): TwitchPosition? = awaitCancellation()
            override suspend fun save(userId: String, videoId: String, seconds: Int) = true
        }
        val sync = PositionSync(Local(SavedPosition(600_000, savedAtMs = 1_000)), silent, WatchPeople(signedInPerson))

        val opened = async { sync.open(id) }
        advanceTimeBy(1_999)
        runCurrent()
        assertFalse(opened.isCompleted)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(600_000L, opened.await())
    }

    /** As OkHttp's call is: a blocked thread that cancelling does not stop; the opening does not wait for it. */
    @Test
    fun aBlockedRequestDoesNotHoldTheOpening() = runTest {
        val release = CountDownLatch(1)
        val blocked = object : ViewingHistorySource {
            override suspend fun position(videoId: String): TwitchPosition = withContext(Dispatchers.IO) {
                release.await()
                TwitchPosition(900_000, updatedAtMs = 2_000)
            }
            override suspend fun save(userId: String, videoId: String, seconds: Int) = true
        }
        val sync = PositionSync(Local(SavedPosition(600_000, savedAtMs = 1_000)), blocked, WatchPeople(signedInPerson))
        try {
            val opened = async { sync.open(id) }
            advanceTimeBy(2_001)
            runCurrent()

            assertTrue(opened.isCompleted)
            assertEquals(600_000L, opened.await())
        } finally {
            release.countDown()
        }
    }
}
