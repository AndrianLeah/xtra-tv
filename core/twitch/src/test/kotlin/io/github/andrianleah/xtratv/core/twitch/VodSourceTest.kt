package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Hand-written fixtures: a captured playback token carries the requester's IP address. */
class VodSourceTest {
    private val server = MockWebServer()
    private lateinit var source: VodSource

    @Before
    fun setUp() {
        server.start()
        val http = OkHttpClient()
        val gql = GqlClient(http, FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql"))
        source = VodSource(PlaybackTokens(gql), http, codecs = "h265,h264", usherBase = server.url("/"), random = { 42 })
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun vodUrlCarriesTokenAndCodecs() = runTest {
        server.enqueue(MockResponse().setBody(fixture("vod_token.json")))
        server.enqueue(MockResponse().setBody("#EXTM3U\n"))

        val result = source.resolve("2955747194")

        assertTrue(result.toString(), result is VodResult.Ready)
        val url = (result as VodResult.Ready).url.toHttpUrl()
        assertEquals("/vod/2955747194.m3u8", url.encodedPath)
        assertEquals("vodsig", url.queryParameter("sig"))
        assertEquals("h265,h264", url.queryParameter("supported_codecs"))
        assertTrue(server.takeRequest().body.readUtf8().contains("\"isVod\":true"))
    }

    /** Review Focus 4: a subscriber-only VOD says so instead of failing. */
    @Test
    fun forbiddenVodIsSubscribersOnly() = runTest {
        server.enqueue(MockResponse().setBody(fixture("vod_token_forbidden.json")))
        assertEquals(VodResult.SubscribersOnly, source.resolve("2955747194"))
    }

    @Test
    fun usherRefusingIsSubscribersOnly() = runTest {
        server.enqueue(MockResponse().setBody(fixture("vod_token.json")))
        server.enqueue(MockResponse().setResponseCode(403))
        assertEquals(VodResult.SubscribersOnly, source.resolve("2955747194"))
    }
}
