package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.VideoType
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

/** No real network; `search.json` and the group fixtures are shaped like Twitch's answers of 2026-12-17. */
class SearchQueriesTest {
    private val server = MockWebServer()
    private lateinit var search: SearchQueries

    @Before
    fun setUp() {
        server.start()
        search = SearchQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "0123456789abcdef0123456789abcdef", endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun answer(name: String) = server.enqueue(MockResponse().setBody(fixture(name)))

    @Test
    fun searchMapsChannelsAndCategories() = runTest {
        answer("search.json")

        val results = search.search("minecraft")

        val yogscast = results.channels.first { it.login == "yogscast" }
        assertEquals(3427, yogscast.viewers)
        assertEquals("Minecraft", yogscast.category)
        assertEquals("1D1C59", yogscast.colorHex)
        val offline = results.channels.first { it.login == "minecraft" }
        assertEquals(null, offline.viewers)
        assertEquals(
            Category("Minecraft", "Minecraft", "https://static-cdn.jtvnw.net/ttv-boxart/27471_IGDB-180x240.jpg", 46098),
            results.categories.first(),
        )
        val body = server.takeRequest()
        assertTrue(body.body.readUtf8().contains("searchFor"))
    }

    @Test
    fun searchKeepsTwitchsOrderOfChannels() = runTest {
        answer("search.json")

        val logins = search.search("minecraft").channels.map { it.login }

        assertEquals(listOf("minecraft", "geminitay", "yogscast"), logins)
    }

    @Test
    fun searchWithNoResults() = runTest {
        answer("search_empty.json")

        assertEquals(SearchResults(emptyList(), emptyList()), search.search("zzzz"))
    }

    /** Nothing found beside a group Twitch could not search is not "no results"; what another group found is shown. */
    @Test
    fun aGroupThatFailedIsNotNoResults() = runTest {
        val errors = """"errors":[{"message":"service timeout","path":["searchFor","channels"]}]"""
        server.enqueue(MockResponse().setBody("""{$errors,"data":{"searchFor":{"channels":null,"games":null,"videos":null}}}"""))
        server.enqueue(MockResponse().setBody("""{$errors,"data":{"searchFor":{"channels":null,"games":{"edges":[]},"videos":{"edges":[]}}}}"""))
        server.enqueue(MockResponse().setBody("""{$errors,"data":{"searchFor":{"channels":null,"games":{"edges":[{"item":{"name":"Chess"}}]},"videos":{"edges":[]}}}}"""))

        for (answer in listOf("every group failed", "one failed, the others found nothing")) {
            val failure = runCatching { search.search("chess") }.exceptionOrNull()
            assertTrue("$answer: $failure", failure is TwitchGqlException)
        }
        assertEquals(listOf("Chess"), search.search("chess").categories.map { it.name })
    }

    @Test
    fun searchFindsVideos() = runTest {
        answer("search.json")

        val videos = search.search("minecraft").videos

        assertEquals(listOf("2960465008", "2960000001"), videos.map { it.id })
        val first = videos.first()
        assertEquals("smajor", first.channelLogin)
        assertEquals("Smajor", first.channelName)
        assertEquals("Home Town Traditions - Flight SMP", first.title)
        assertEquals(5926, first.lengthSeconds)
        assertEquals(17816, first.views)
        assertEquals(VideoType.Archive, first.type)
        assertEquals(VideoType.Highlight, videos[1].type)
        assertTrue(first.previewUrl!!.endsWith("640x360.jpg"))
    }

    @Test
    fun aGroupWithACursorHasMore() = runTest {
        answer("search.json")

        val results = search.search("minecraft")

        assertEquals(setOf(SearchGroup.Channels, SearchGroup.Videos), results.more)
    }

    @Test
    fun aGroupContinuesFromItsCursor() = runTest {
        answer("search_group_videos.json")

        val page = search.videos("minecraft", "MTA=")

        assertEquals(listOf("2960000010", "2960000011"), page.items.map { it.id })
        assertEquals(VideoType.Upload, page.items[1].type)
        assertEquals("NDA=", page.next)
        val request = server.takeRequest().body.readUtf8()
        val body = Json.parseToJsonElement(request).jsonObject
        val variables = body["variables"]!!.jsonObject
        assertEquals("VOD", variables["index"]!!.jsonPrimitive.content)
        assertEquals("MTA=", variables["cursor"]!!.jsonPrimitive.content)
        assertEquals("minecraft", variables["q"]!!.jsonPrimitive.content)
        val query = body["query"]!!.jsonPrimitive.content
        assertTrue(query, query.startsWith("query SearchGroup("))
        assertTrue(query, query.contains("limit: 30"))
    }

    @Test
    fun theFirstPageSendsNoCursor() = runTest {
        answer("search_group_videos.json")

        search.videos("minecraft", null)

        val variables = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject["variables"]!!.jsonObject
        assertFalse(variables.containsKey("cursor"))
    }

    @Test
    fun aBlankGroupCursorEnds() = runTest {
        answer("search_group_end.json")

        val page = search.categories("minecraft", "NDA=")

        assertEquals(listOf("Minecraft Legends"), page.items.map { it.name })
        assertNull(page.next)
    }

    @Test
    fun channelsAskTheChannelIndex() = runTest {
        answer("search.json")

        val page = search.channels("minecraft", null)

        assertEquals(3, page.items.size)
        assertEquals("MTA=", page.next)
        val variables = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject["variables"]!!.jsonObject
        assertEquals("CHANNEL", variables["index"]!!.jsonPrimitive.content)
    }

    @Test
    fun categoriesAskTheGameIndex() = runTest {
        answer("search_group_end.json")

        search.categories("minecraft", null)

        val variables = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject["variables"]!!.jsonObject
        assertEquals("GAME", variables["index"]!!.jsonPrimitive.content)
    }
}
