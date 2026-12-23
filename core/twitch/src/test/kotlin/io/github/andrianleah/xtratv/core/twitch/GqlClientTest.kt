package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import kotlin.coroutines.CoroutineContext

internal fun fixture(name: String): String =
    requireNotNull(object {}.javaClass.getResource("/gql/$name")) { "missing fixture $name" }.readText()

internal class FakeTokens(var token: String? = "old", private val next: String? = "new") : TokenProvider {
    var refreshCount = 0
    override suspend fun current(): AuthToken? = token?.let { AuthToken(it, "r", Long.MAX_VALUE) }
    override suspend fun refreshed(refused: AuthToken): AuthToken? {
        refreshCount++
        assertEquals("the token that was sent", token, refused.accessToken)
        token = next
        return current()
    }
}

class GqlClientTest {
    private val server = MockWebServer()
    private val tokens = FakeTokens()
    private lateinit var gql: GqlClient

    @Before
    fun setUp() {
        server.start()
        gql = GqlClient(OkHttpClient(), tokens, deviceId = "0123456789abcdef0123456789abcdef", endpoint = server.url("/gql"))
    }

    @After
    fun tearDown() = server.shutdown()

    private val greeting = MockResponse().setBody("""{"data":{"greeting":"hello"}}""")

    private suspend fun ask(client: GqlClient = gql): String? =
        client.query("query Greeting { greeting }", buildJsonObject { }) { data: JsonObject -> data["greeting"]?.jsonPrimitive?.contentOrNull }

    @Test
    fun sendsTvClientIdAndOAuth() = runTest {
        server.enqueue(greeting)

        ask()

        val request = server.takeRequest()
        assertEquals(TwitchClientIds.TV, request.getHeader("Client-Id"))
        assertEquals("OAuth old", request.getHeader("Authorization"))
        assertEquals("0123456789abcdef0123456789abcdef", request.getHeader("X-Device-Id"))
    }

    @Test
    fun refreshesOnceOn401() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"Unauthorized","status":401}"""))
        server.enqueue(greeting)

        assertEquals("hello", ask())

        assertEquals(1, tokens.refreshCount)
        assertEquals("OAuth old", server.takeRequest().getHeader("Authorization"))
        assertEquals("OAuth new", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun failsWhenStill401AfterRefresh() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401))

        try {
            ask()
            fail("expected an error")
        } catch (e: TwitchHttpException) {
            assertEquals(401, e.code)
        }
        assertEquals(1, tokens.refreshCount)
    }

    /** Twitch can send errors beside what was asked for: the answer is good, and nothing of it is lost. */
    @Test
    fun errorsBesideWhatWasAskedAreLetGo() = runTest {
        server.enqueue(MockResponse().setBody("""{"errors":[{"message":"service timeout","path":["name"]}],"data":{"greeting":"hello","name":null}}"""))

        assertEquals("hello", ask())
    }

    /** Null in place of what was asked is "not there" only when Twitch met no error. */
    @Test
    fun nothingThereIsNullAndAnErrorInItsPlaceAFailure() = runTest {
        server.enqueue(MockResponse().setBody("""{"data":{"greeting":null}}"""))
        server.enqueue(MockResponse().setBody("""{"errors":[{"message":"service error","path":["greeting"]}],"data":{"greeting":null}}"""))
        server.enqueue(MockResponse().setBody("""{"data":null}"""))

        assertNull(ask())
        val refused = runCatching { ask() }.exceptionOrNull()
        assertTrue("$refused", refused is TwitchGqlException && refused.message == "service error")
        val empty = runCatching { ask() }.exceptionOrNull()
        assertTrue("$empty", empty is TwitchGqlException)
    }

    /** The caller is the screen's thread: an answer can be a hundred channels, or a minute of a busy chat. */
    @Test
    fun theAnswerIsDecodedInTheBackground() = runTest {
        var dispatched = 0
        val counting = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched++
                block.run()
            }
        }
        val client = GqlClient(OkHttpClient(), tokens, deviceId = "d".repeat(32), endpoint = server.url("/gql"), background = counting)
        repeat(2) { server.enqueue(greeting) }

        ask(client)
        assertEquals(1, dispatched)
        client.persistedMutation("Greet", "hash", buildJsonObject { }, "greeting")
        assertEquals(2, dispatched)
    }
}
