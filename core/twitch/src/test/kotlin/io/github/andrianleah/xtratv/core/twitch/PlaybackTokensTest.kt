package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PlaybackTokensTest {
    private val server = MockWebServer()
    private lateinit var tokens: PlaybackTokens

    @Before
    fun setUp() {
        server.start()
        tokens = PlaybackTokens(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun answer(name: String) = server.enqueue(MockResponse().setBody(fixture(name)))

    @Test
    fun theTokenIsRead() = runTest {
        answer("playback_token.json")

        val token = tokens.stream("lunaplays", "site", DEVICE)

        assertEquals("sig123", token.signature)
        assertTrue(token.value.contains("\"channel\":\"lunaplays\""))
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("ed230aa1e33e07eebb8928504583da78a5173989fadfb1ac94be06a04f3cdbe9"))
        assertTrue(body, body.contains("\"login\":\"lunaplays\""))
        assertTrue(body, body.contains("\"playerType\":\"site\""))
        assertTrue(body, body.contains("\"platform\":\"web\""))
    }

    @Test
    fun autoplayAsksAsAndroid() = runTest {
        answer("playback_token.json")

        tokens.stream("lunaplays", "autoplay", DEVICE)

        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("\"platform\":\"android\""))
    }

    @Test
    fun theMobileFeedAsksAsAndroid() = runTest {
        answer("playback_token.json")

        tokens.stream("lunaplays", "mobile_feed", DEVICE, withAuth = false)

        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("\"platform\":\"android\""))
    }

    @Test
    fun withoutTheAccountNoTokenOfItsIsSent() = runTest {
        answer("playback_token.json")

        tokens.stream("lunaplays", "site", DEVICE, withAuth = false)

        assertFalse(server.takeRequest().headers.names().contains("Authorization"))
    }

    @Test
    fun theGivenDeviceAsks() = runTest {
        answer("playback_token.json")

        tokens.stream("lunaplays", "popout", "f".repeat(32), withAuth = false)

        assertEquals("f".repeat(32), server.takeRequest().getHeader("X-Device-Id"))
    }

    private companion object {
        val DEVICE = "e".repeat(32)
    }
}
