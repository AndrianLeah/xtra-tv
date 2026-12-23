package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PredictionQueriesTest {
    private val server = MockWebServer()
    private lateinit var predictions: PredictionQueries

    @Before
    fun setUp() {
        server.start()
        predictions = PredictionQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "0123456789abcdef0123456789abcdef", endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun theActiveOrLockedEventIsReturned() = runTest {
        server.enqueue(MockResponse().setBody(fixture("prediction_context.json")))
        val event = predictions.current("strogo")!!
        assertEquals("pred-1", event["id"]?.jsonPrimitive?.content)
        assertEquals("LOCKED", event["status"]?.jsonPrimitive?.content)
        val sent = server.takeRequest().persisted("ChannelPointsPredictionContext", "beb846598256b75bd7c1fe54a80431335996153e358ca9c7837ce7bb83d7d383")
        assertEquals("""{"count":1,"channelLogin":"strogo"}""", sent["variables"].toString())
    }

    @Test
    fun noneIsNull() = runTest {
        server.enqueue(MockResponse().setBody(fixture("prediction_context_none.json")))
        assertNull(predictions.current("strogo"))
    }

    /** Not "none runs": who asks must not take a prediction off the screen for it. */
    @Test
    fun anAnswerWithoutTheChannelIsAFailure() = runTest {
        server.enqueue(MockResponse().setBody("""{"data":{"community":null}}"""))
        val failure = runCatching { predictions.current("strogo") }.exceptionOrNull()
        assertTrue("$failure", failure is TwitchHttpException)
    }
}
