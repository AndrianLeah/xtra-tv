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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Fixtures hand-written in the shapes the original Xtra (`master`) reads; Twitch's own answers are checked on a device (Plan 9, Task 4). */
class PointsQueriesTest {
    private val server = MockWebServer()
    private lateinit var points: PointsQueries

    @Before
    fun setUp() {
        server.start()
        points = PointsQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "0123456789abcdef0123456789abcdef", endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun theAvailableClaimIsRead() = runTest {
        server.enqueue(MockResponse().setBody(fixture("points_context.json")))
        assertEquals("claim-7f3a", points.availableClaim("strogo"))
        val sent = server.takeRequest().persisted("ChannelPointsContext", "7fe050e3761eb2cf258d70ee1a21cbd76fa8cf3d7e7b12fc437e7029d446b5e3")
        assertEquals("""{"channelLogin":"strogo","includeGoalTypes":["CREATOR","BOOST"]}""", sent["variables"].toString())
    }

    @Test
    fun noClaimIsNull() = runTest {
        server.enqueue(MockResponse().setBody(fixture("points_context_none.json")))
        assertNull(points.availableClaim("strogo"))
        server.takeRequest().persisted("ChannelPointsContext", "7fe050e3761eb2cf258d70ee1a21cbd76fa8cf3d7e7b12fc437e7029d446b5e3")
    }

    @Test
    fun aClaimSucceeds() = runTest {
        server.enqueue(MockResponse().setBody(fixture("claim_ok.json")))
        assertEquals(60, points.claim("233741947", "claim-7f3a"))
        val sent = server.takeRequest().persisted("ClaimCommunityPoints", "46aaeebe02c99afdf4fc97c7c0cba964124bf6b0af229395f1f6d1feed05b3d0")
        assertEquals("""{"input":{"channelID":"233741947","claimID":"claim-7f3a"}}""", sent["variables"].toString())
    }

    @Test
    fun aClaimWithErrorsFails() = runTest {
        server.enqueue(MockResponse().setBody(fixture("claim_error.json")))
        assertNull(points.claim("233741947", "claim-7f3a"))
        server.takeRequest().persisted("ClaimCommunityPoints", "46aaeebe02c99afdf4fc97c7c0cba964124bf6b0af229395f1f6d1feed05b3d0")
    }
}

/** Checks the request is [operation]'s persisted query, sent signed in, and returns its body. */
internal fun RecordedRequest.persisted(operation: String, hash: String): JsonObject {
    assertEquals("OAuth old", getHeader("Authorization"))
    val body = Json.parseToJsonElement(this.body.readUtf8()).jsonObject
    assertEquals(operation, body["operationName"]?.jsonPrimitive?.content)
    assertEquals(hash, body["extensions"]?.jsonObject?.get("persistedQuery")?.jsonObject?.get("sha256Hash")?.jsonPrimitive?.content)
    return body
}
