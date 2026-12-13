package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ClipPlaybackTest {
    private val server = MockWebServer()
    private lateinit var clips: ClipPlaybackQueries

    @Before
    fun setUp() {
        server.start()
        clips = ClipPlaybackQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun clipUrlIsTheBestQualitySigned() = runTest {
        server.enqueue(MockResponse().setBody(fixture("clip_playback.json")))
        val url = clips.clip("a")!!.url.toHttpUrl()
        assertEquals("/a-1080.mp4", url.encodedPath)
        assertEquals("clipsig", url.queryParameter("sig"))
        assertEquals("""{"clip_uri":"a"}""", url.queryParameter("token"))
    }

    @Test
    fun missingClipIsNull() = runTest {
        server.enqueue(MockResponse().setBody(fixture("clip_missing.json")))
        assertNull(clips.clip("gone"))
    }

    /** The clip player shows who clipped it, its views and age, and the channel. Hand-written fixture. */
    @Test
    fun clipComesWithItsDetails() = runTest {
        server.enqueue(MockResponse().setBody(fixture("clip_playback.json")))
        val playback = clips.clip("a")!!
        assertEquals("that jump was clean", playback.clip.title)
        assertEquals("kairo_tv", playback.clip.clipper)
        assertEquals(8_100, playback.clip.views)
        assertEquals(30, playback.clip.durationSeconds)
        assertEquals("lunaplays", playback.clip.channelLogin)
        assertEquals("FF90B3", playback.colorHex)
    }
}
