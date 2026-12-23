package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Fixtures: the shape Twitch answered on 2026-12-19 with the TV token; the ids are invented. */
class ViewingHistoryQueriesTest {
    private val server = MockWebServer()
    private lateinit var history: ViewingHistoryQueries

    @Before
    fun setUp() {
        server.start()
        history = ViewingHistoryQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun RecordedRequest.json(): JsonObject = Json.parseToJsonElement(body.readUtf8()).jsonObject

    @Test
    fun readsThePositionAndItsTime() = runTest {
        server.enqueue(MockResponse().setBody(fixture("viewing_history.json")))

        // 600 s, updated at 2026-12-19T06:51:02Z.
        assertEquals(TwitchPosition(600_000, 1_797_663_062_000), history.position("1000000001"))

        val request = server.takeRequest()
        val body = request.json()
        assertEquals("VideoViewingHistory", body.getValue("operationName").jsonPrimitive.content)
        assertEquals("1000000001", body.getValue("variables").jsonObject.getValue("id").jsonPrimitive.content)
        assertEquals("OAuth old", request.getHeader("Authorization"))
    }

    @Test
    fun neverWatchedIsNull() = runTest {
        server.enqueue(MockResponse().setBody(fixture("viewing_history_none.json")))

        assertNull(history.position("1000000001"))
    }

    /** The place is known even when its time cannot be read. */
    @Test
    fun aTimeThatIsNoTimeIsNone() = runTest {
        server.enqueue(MockResponse().setBody("""{"data":{"video":{"self":{"viewingHistory":{"position":600,"updatedAt":"yesterday"}}}}}"""))

        assertEquals(TwitchPosition(600_000, 0), history.position("1000000001"))
    }

    @Test
    fun savesInSeconds() = runTest {
        server.enqueue(MockResponse().setBody(fixture("viewed_video_saved.json")))

        assertTrue(history.save(userId = "1000000002", videoId = "1000000001", seconds = 754))

        val request = server.takeRequest()
        val body = request.json()
        assertEquals("updateUserViewedVideo", body.getValue("operationName").jsonPrimitive.content)
        val input = body.getValue("variables").jsonObject.getValue("input").jsonObject
        assertEquals("1000000002", input.getValue("userID").jsonPrimitive.content)
        assertEquals("754", input.getValue("position").jsonPrimitive.content)
        assertFalse(input.getValue("position").jsonPrimitive.isString)
        assertEquals("1000000001", input.getValue("videoID").jsonPrimitive.content)
        assertEquals("VOD", input.getValue("videoType").jsonPrimitive.content)
        assertEquals("OAuth old", request.getHeader("Authorization"))
    }

    @Test
    fun aRefusedSaveIsFalse() = runTest {
        server.enqueue(MockResponse().setBody(fixture("viewed_video_errors.json")))

        assertFalse(history.save(userId = "1000000002", videoId = "1000000001", seconds = 754))
    }
}
