package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Hand-written fixtures in the shape the Plan 7 spike saw on 2026-12-14. */
class RecordingQueryTest {
    private val server = MockWebServer()
    private lateinit var channels: ChannelQueries

    @Before
    fun setUp() {
        server.start()
        val gql = GqlClient(OkHttpClient(), FakeTokens(), deviceId = "0123456789abcdef0123456789abcdef", endpoint = server.url("/gql"))
        channels = ChannelQueries(gql)
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun aRecordingArchiveIsFound() = runTest {
        server.enqueue(MockResponse().setBody(fixture("recording.json")))
        assertEquals("2958400574", channels.recording("lirik"))
        assertEquals("OAuth old", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun aFinishedArchiveIsNotARecording() = runTest {
        server.enqueue(MockResponse().setBody(fixture("recording_finished.json")))
        assertNull(channels.recording("lirik"))
    }

    @Test
    fun noArchiveIsNone() = runTest {
        server.enqueue(MockResponse().setBody(fixture("recording_none.json")))
        assertNull(channels.recording("lirik"))
    }
}
