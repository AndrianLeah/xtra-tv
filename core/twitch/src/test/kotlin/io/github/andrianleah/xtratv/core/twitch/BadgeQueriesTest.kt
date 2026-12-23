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

class BadgeQueriesTest {
    private val server = MockWebServer()
    private lateinit var badges: BadgeQueries

    @Before
    fun setUp() {
        server.start()
        badges = BadgeQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun answer(name: String) = server.enqueue(MockResponse().setBody(fixture(name)))

    @Test
    fun badgesMergeChannelOverGlobal() = runTest {
        answer("badges.json")

        val found = badges.badges("strogo")

        assertEquals("https://channel.test/subscriber-0.png", found.single { it.setId == "subscriber" && it.version == "0" }.imageUrl)
        assertEquals(
            "https://static-cdn.jtvnw.net/badges/v1/3267646d-33f0-4b17-b3df-f923a41db1d0/2",
            found.single { it.setId == "moderator" }.imageUrl,
        )
    }

    @Test
    fun badgeRequestsUseTheChannelLogin() = runTest {
        answer("badges.json")

        badges.badges("strogo")

        val request = server.takeRequest()
        assertTrue(request.body.readUtf8().contains("\"login\":\"strogo\""))
        assertFalse(request.headers.names().contains("Authorization"))
    }
}
