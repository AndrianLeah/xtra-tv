package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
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

/** Fixtures: shape captured 2026-12-19 with the exact query; values set by hand. */
class ChapterQueriesTest {
    private val server = MockWebServer()
    private lateinit var chapters: ChapterQueries

    @Before
    fun setUp() {
        server.start()
        chapters = ChapterQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun threeChaptersInOrder() = runTest {
        server.enqueue(MockResponse().setBody(fixture("chapters_three.json")))
        val list = chapters.chapters("2961991314")
        assertEquals(
            listOf("League of Legends" to 0L, "Chess" to 11_220_000L, "League of Legends" to 21_300_000L),
            list.map { it.name to it.startMs },
        )
        assertEquals(listOf(11_220_000L, 10_020_000L, 5_040_000L), list.map { it.durationMs })
        assertEquals("https://static-cdn.jtvnw.net/ttv-boxart/743-{width}x{height}.jpg", list[1].boxArtUrl)
    }

    @Test
    fun aZeroLengthChapterIsDropped() = runTest {
        server.enqueue(MockResponse().setBody(fixture("chapters_zero_length.json")))
        val list = chapters.chapters("1")
        assertEquals(1, list.size)
        assertEquals("League of Legends", list[0].name)
    }

    @Test
    fun noMomentsIsNoChapters() = runTest {
        server.enqueue(MockResponse().setBody(fixture("chapters_none.json")))
        assertEquals(emptyList<Chapter>(), chapters.chapters("1"))
    }

    @Test
    fun errorsThrow() = runTest {
        server.enqueue(MockResponse().setBody(fixture("chapters_errors.json")))
        try {
            chapters.chapters("1")
            fail("expected TwitchHttpException")
        } catch (e: TwitchHttpException) {
            assertEquals(200, e.code)
            assertTrue(e.message!!.contains("failed integrity check"))
        }
    }

    @Test
    fun theQueryIsNamedAndAnonymous() = runTest {
        server.enqueue(MockResponse().setBody(fixture("chapters_none.json")))
        chapters.chapters("2961991314")
        val request = server.takeRequest()
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("VideoMoments", body.getValue("operationName").jsonPrimitive.content)
        assertEquals("2961991314", body.getValue("variables").jsonObject.getValue("id").jsonPrimitive.content)
        assertNull(request.getHeader("Authorization"))
    }

    private fun page(cursors: List<String>, more: Boolean) = MockResponse().setBody(
        cursors.joinToString(",", """{"data":{"video":{"moments":{"edges":[""", """],"pageInfo":{"hasNextPage":$more}}}}}""") {
            """{"cursor":"$it","node":{"description":"$it","durationMilliseconds":1000,"positionMilliseconds":0}}"""
        },
    )

    /** More than one page of chapters (a day-long broadcast): all of them, the second asked for after the first's last. */
    @Test
    fun everyPageIsRead() = runTest {
        server.enqueue(page(listOf("a", "b"), more = true))
        server.enqueue(page(listOf("c"), more = false))
        assertEquals(listOf("a", "b", "c"), chapters.chapters("1").map { it.name })
        val _ = server.takeRequest()
        val variables = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject.getValue("variables").jsonObject
        assertEquals("b", variables.getValue("after").jsonPrimitive.content)
    }

    @Test
    fun aLaterPageThatFailsLeavesTheFirst() = runTest {
        server.enqueue(page(listOf("a", "b"), more = true))
        server.enqueue(MockResponse().setResponseCode(503))
        assertEquals(listOf("a", "b"), chapters.chapters("1").map { it.name })
    }
}
