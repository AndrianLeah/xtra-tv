package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UsherUrlsTest {
    @Test
    fun usherUrlHasSignedParams() {
        val url = UsherUrls.live("lunaplays", PlaybackToken("""{"a":1}""", "sig"), random = 42).toHttpUrl()

        assertEquals("usher.ttvnw.net", url.host)
        assertEquals("/api/v2/channel/hls/lunaplays.m3u8", url.encodedPath)
        assertEquals("true", url.queryParameter("allow_source"))
        assertEquals("true", url.queryParameter("allow_audio_only"))
        assertEquals("42", url.queryParameter("p"))
        assertEquals("sig", url.queryParameter("sig"))
        assertEquals("""{"a":1}""", url.queryParameter("token"))
        assertEquals("h264", url.queryParameter("supported_codecs"))
    }
}

class StreamSourceTest {
    private val server = MockWebServer()
    private lateinit var source: StreamSource

    @Before
    fun setUp() {
        server.start()
        val http = OkHttpClient()
        val gql = GqlClient(http, FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql"))
        source = StreamSource(PlaybackTokens(gql), http, usherBase = server.url("/"), random = { 42 })
    }

    @After
    fun tearDown() = server.shutdown()

    /** 1440p and 4K come as HEVC or AV1: usher offers them only to a request that says the TV can play them. */
    @Test
    fun asksUsherForTheDeviceCodecs() = runTest {
        val http = OkHttpClient()
        val gql = GqlClient(http, FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql"))
        val hevc = StreamSource(PlaybackTokens(gql), http, usherBase = server.url("/"), random = { 42 }, codecs = "h265,h264")
        repeat(2) {
            server.enqueue(MockResponse().setBody(fixture("playback_token.json")))
            server.enqueue(MockResponse().setBody("#EXTM3U\n"))
        }

        val main = hevc.resolve("lunaplays") as MasterResult.Ready
        val candidate = hevc.resolveAnonymously("lunaplays", "embed", "e".repeat(32)) as MasterResult.Ready

        assertEquals("h265,h264", main.url.toHttpUrl().queryParameter("supported_codecs"))
        assertEquals("h265,h264", candidate.url.toHttpUrl().queryParameter("supported_codecs"))
    }

    @Test
    fun resolvesMasterUrl() = runTest {
        server.enqueue(MockResponse().setBody(fixture("playback_token.json")))
        server.enqueue(MockResponse().setBody("#EXTM3U\n"))

        val result = source.resolve("lunaplays")

        assertTrue(result.toString(), result is MasterResult.Ready)
        val url = (result as MasterResult.Ready).url.toHttpUrl()
        assertEquals("/api/v2/channel/hls/lunaplays.m3u8", url.encodedPath)
        assertEquals("sig123", url.queryParameter("sig"))
    }

    @Test
    fun eachStreamGetsAFreshDeviceIdWithTheAccount() = runTest {
        // As Xtra's default (random device id on): a new X-Device-Id per stream, the user's token kept.
        repeat(2) {
            server.enqueue(MockResponse().setBody(fixture("playback_token.json")))
            server.enqueue(MockResponse().setBody("#EXTM3U\n"))
        }

        source.resolve("lunaplays")
        val first = server.takeRequest().also { server.takeRequest() }
        source.resolve("lunaplays")
        val second = server.takeRequest()

        val ids = listOf(first, second).map { it.getHeader("X-Device-Id").orEmpty() }
        assertTrue(ids.toString(), ids.all { it.matches(Regex("[0-9a-f]{32}")) && it != "d".repeat(32) })
        assertTrue("a new id for each stream: $ids", ids[0] != ids[1])
        assertEquals("OAuth old", first.getHeader("Authorization"))
    }

    @Test
    fun resolvesCandidateAnonymouslyAsGivenDevice() = runTest {
        server.enqueue(MockResponse().setBody(fixture("playback_token.json")))
        server.enqueue(MockResponse().setBody("#EXTM3U\n"))

        val result = source.resolveAnonymously("lunaplays", "popout", deviceId = "f".repeat(32))

        assertTrue(result.toString(), result is MasterResult.Ready)
        val token = server.takeRequest()
        assertFalse(token.headers.names().contains("Authorization"))
        assertEquals("f".repeat(32), token.getHeader("X-Device-Id"))
        assertTrue(token.body.readUtf8().contains("\"playerType\":\"popout\""))
    }

    @Test
    fun retriesWithoutAuthWhenForbidden() = runTest {
        server.enqueue(MockResponse().setBody(fixture("playback_token_forbidden.json")))
        server.enqueue(MockResponse().setBody(fixture("playback_token.json")))
        server.enqueue(MockResponse().setBody("#EXTM3U\n"))

        val result = source.resolve("lunaplays")

        assertTrue(result.toString(), result is MasterResult.Ready)
        assertTrue(server.takeRequest().headers.names().contains("Authorization"))
        assertFalse(server.takeRequest().headers.names().contains("Authorization"))
    }

    @Test
    fun masterUrlReportsOffline() = runTest {
        server.enqueue(MockResponse().setBody(fixture("playback_token.json")))
        server.enqueue(MockResponse().setResponseCode(404).setBody("""[{"error":"twirp error not_found"}]"""))

        assertEquals(MasterResult.Offline, source.resolve("lunaplays"))
    }
}
