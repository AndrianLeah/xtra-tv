package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.DeviceCode
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DeviceCodeAuthTest {
    private val server = MockWebServer()
    private lateinit var auth: DeviceCodeAuth
    private val now = 1_800_000_000L

    @Before
    fun setUp() {
        server.start()
        auth = DeviceCodeAuth(OkHttpClient(), clientId = "cid", baseUrl = server.url("/"), nowEpochSec = { now })
    }

    @After
    fun tearDown() = server.shutdown()

    private val code = DeviceCode("d", "HXYFNDSC", "https://www.twitch.tv/activate", 1800, 5)

    private fun error(message: String) =
        MockResponse().setResponseCode(400).setBody("""{"status":400,"message":"$message"}""")

    @Test
    fun startParsesCode() = runTest {
        server.enqueue(MockResponse().setBody(
            """{"device_code":"d","expires_in":1800,"interval":5,"user_code":"HXYFNDSC","verification_uri":"https://www.twitch.tv/activate"}""",
        ))

        assertEquals(code, auth.start(listOf("user:read:follows")))

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/oauth2/device", request.path)
        val form = request.body.readUtf8()
        assertTrue(form, form.contains("client_id=cid"))
        assertTrue(form, form.contains("scopes=user%3Aread%3Afollows"))
    }

    @Test
    fun pollPendingWhileUnconfirmed() = runTest {
        server.enqueue(error("authorization_pending"))
        assertEquals(PollResult.Pending, auth.poll(code))
    }

    @Test
    fun pollSlowDown() = runTest {
        server.enqueue(error("slow_down"))
        assertEquals(PollResult.SlowDown, auth.poll(code))
    }

    @Test
    fun pollExpired() = runTest {
        server.enqueue(error("expired_token"))
        assertEquals(PollResult.Expired, auth.poll(code))
    }

    @Test
    fun pollDenied() = runTest {
        server.enqueue(error("access_denied"))
        assertEquals(PollResult.Denied, auth.poll(code))
    }

    @Test
    fun pollSuccess() = runTest {
        server.enqueue(MockResponse().setBody(
            """{"access_token":"a","refresh_token":"r","expires_in":14400,"scope":["user:read:follows"],"token_type":"bearer"}""",
        ))

        assertEquals(PollResult.Success(AuthToken("a", "r", now + 14400)), auth.poll(code))

        val request = server.takeRequest()
        assertEquals("/oauth2/token", request.path)
        val form = request.body.readUtf8()
        assertTrue(form, form.contains("grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code"))
        assertTrue(form, form.contains("device_code=d"))
        assertTrue(form, form.contains("client_id=cid"))
    }

    @Test
    fun tokenWithoutExpiryNeverExpiresByTime() = runTest {
        // Seen on 2026-12-13: Twitch's TV client gets a token answer with no expires_in (the app crashed on it).
        server.enqueue(MockResponse().setBody("""{"access_token":"a","refresh_token":"r","scope":[],"token_type":"bearer"}"""))

        assertEquals(PollResult.Success(AuthToken("a", "r", Long.MAX_VALUE)), auth.poll(code))
    }

    @Test
    fun refreshUsesRefreshGrant() = runTest {
        server.enqueue(MockResponse().setBody(
            """{"access_token":"a2","refresh_token":"r2","expires_in":14400,"token_type":"bearer"}""",
        ))

        assertEquals(AuthToken("a2", "r2", now + 14400), auth.refresh("r"))

        val form = server.takeRequest().body.readUtf8()
        assertTrue(form, form.contains("grant_type=refresh_token"))
        assertTrue(form, form.contains("refresh_token=r"))
        assertTrue(form, form.contains("client_id=cid"))
    }

    /** Twitch answers 200 with nothing in it. */
    @Test
    fun revokeNamesTheTokenAndWhoseItIs() = runTest {
        server.enqueue(MockResponse())

        auth.revoke("a")

        assertEquals(1, server.requestCount)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/oauth2/revoke", request.path)
        assertEquals("client_id=cid&token=a", request.body.readUtf8())
    }
}
