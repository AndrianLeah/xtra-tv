package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class RecordingFinderTest {
    private fun finder(source: RecordingSource, vod: VodResult) = RecordingFinder(source) { vod }

    @Test
    fun aReadableRecordingHasItsPlaylist() = runTest {
        val found = finder({ "2958400574" }, VodResult.Ready("u")).find("lirik")
        assertEquals(Recording.Readable("2958400574", "u"), found)
    }

    @Test
    fun noRecordingIsNone() = runTest {
        assertEquals(Recording.None, finder({ null }, VodResult.Ready("u")).find("lirik"))
    }

    @Test
    fun subscribersOnlyIsNone() = runTest {
        assertEquals(Recording.None, finder({ "1" }, VodResult.SubscribersOnly).find("lirik"))
    }

    /** Not "none", which opens the playlist proxies and gives up on rewinding: the next question may be answered. */
    @Test
    fun aFailureSaysNothing() = runTest {
        assertEquals(Recording.Unknown, finder({ throw IOException("offline") }, VodResult.Ready("u")).find("lirik"))
        assertEquals(Recording.Unknown, finder({ "1" }, VodResult.Failed(IOException("usher"))).find("lirik"))
        assertThrows(CancellationException::class.java) {
            kotlinx.coroutines.runBlocking { finder({ throw CancellationException("gone") }, VodResult.Ready("u")).find("lirik") }
        }
    }
}
