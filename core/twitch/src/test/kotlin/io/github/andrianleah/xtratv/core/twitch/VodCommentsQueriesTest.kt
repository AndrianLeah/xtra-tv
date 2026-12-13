package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Fixture: a public VOD's chat around one minute, captured 2026-12-13 with the exact query, trimmed to three comments. */
class VodCommentsQueriesTest {
    private val server = MockWebServer()
    private lateinit var comments: VodCommentsQueries

    @Before
    fun setUp() {
        server.start()
        comments = VodCommentsQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun vodCommentsMapFragments() = runTest {
        server.enqueue(MockResponse().setBody(fixture("vod_comments.json")))
        val got = comments.comments("2955747194", 60)
        assertTrue(server.takeRequest().body.readUtf8().contains("\"offset\":60"))
        assertEquals(listOf(50, 51, 57), got.map { it.offsetSeconds })
        val bot = got[2]
        assertEquals("fossabot", bot.login)
        assertEquals("#1976D2", bot.color)
        assertEquals("PogChamp" to "305954156", bot.fragments[1])
        assertEquals(listOf("moderator" to "1", "bot-badge" to "1"), bot.badges)
    }
}
