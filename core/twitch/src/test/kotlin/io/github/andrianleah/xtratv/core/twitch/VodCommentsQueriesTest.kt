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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        val got = comments.comments("2955747194", CommentsFrom.Offset(60)).comments
        assertTrue(server.takeRequest().body.readUtf8().contains("\"offset\":60"))
        assertEquals(listOf(50, 51, 57), got.map { it.offsetSeconds })
        val bot = got[2]
        assertEquals("fossabot", bot.login)
        assertEquals("#1976D2", bot.color)
        assertEquals(CommentFragment("PogChamp", "305954156"), bot.fragments[1])
        assertEquals(listOf(BadgeRef("moderator", "1"), BadgeRef("bot-badge", "1")), bot.badges)
    }

    private fun page(cursor: String, more: Boolean) = MockResponse().setBody(
        """{"data":{"video":{"comments":{"edges":[{"cursor":"$cursor","node":{"id":"$cursor","contentOffsetSeconds":60,"commenter":{"login":"luna"}}}],"pageInfo":{"hasNextPage":$more}}}}}""",
    )

    /** The page after another is asked for by its cursor alone; the last one leads nowhere. */
    @Test
    fun aPageLeadsToTheNext() = runTest {
        server.enqueue(page("c1", more = true))
        server.enqueue(page("c2", more = false))
        val first = comments.comments("1", CommentsFrom.Offset(60))
        assertEquals(CommentsFrom.Cursor("c1"), first.next)
        val second = comments.comments("1", first.next!!)
        assertEquals(listOf("c2"), second.comments.map { it.id })
        assertNull(second.next)
        val _ = server.takeRequest()
        val variables = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject.getValue("variables").jsonObject
        assertEquals("c1", variables.getValue("after").jsonPrimitive.content)
        assertFalse("offset" in variables)
    }

    /** Not an empty chat: the replay asks again. */
    @Test
    fun anAnswerWithoutCommentsThrows() = runTest {
        server.enqueue(MockResponse().setBody("""{"errors":[{"message":"service timeout"}],"data":{"video":null}}"""))
        val answer = runCatching { comments.comments("1", CommentsFrom.Offset(60)) }
        assertTrue("$answer", answer.exceptionOrNull() is TwitchGqlException)
    }
}
