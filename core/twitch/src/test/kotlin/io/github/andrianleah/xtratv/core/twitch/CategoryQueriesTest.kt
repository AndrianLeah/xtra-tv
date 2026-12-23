package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.CategoryInfo
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.VideoOrder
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
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * No real network. `category_follow_ok`, `category_unfollow_ok` and the first game of `followed_categories` are Twitch's
 * real answers (following and unfollowing Chess on 2026-12-17); the rest are invented, shaped like Twitch's answers.
 */
class CategoryQueriesTest {
    private val server = MockWebServer()
    private lateinit var categories: CategoryQueries

    @Before
    fun setUp() {
        server.start()
        categories = CategoryQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "0123456789abcdef0123456789abcdef", endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun answer(name: String) = server.enqueue(MockResponse().setBody(fixture(name)))

    /** Takes the next plain request: a named operation [operation]; returns its body. */
    private fun plainRequest(operation: String) = server.takeRequest().let { request ->
        Json.parseToJsonElement(request.body.readUtf8()).jsonObject.also { body ->
            val query = body["query"]!!.jsonPrimitive.content
            assertTrue(query, query.startsWith("query $operation(") || query.startsWith("query $operation {"))
        }
    }

    @Test
    fun infoHasViewersAndChannels() = runTest {
        answer("category_info.json")
        answer("category_info_no_channels.json")
        val info = categories.info("Minecraft")
        assertEquals(
            CategoryInfo("Minecraft", "Minecraft", "https://static-cdn.jtvnw.net/ttv-boxart/27471_IGDB-264x352.jpg", 59210, 1873), info,
        )
        assertEquals("""{"name":"Minecraft"}""", plainRequest("CategoryInfo")["variables"].toString())
        assertNull(categories.info("Chess")!!.channels)
    }

    @Test
    fun anUnknownCategoryHasNoInfo() = runTest {
        answer("category_unknown.json")
        assertNull(categories.info("nothing"))
    }

    @Test
    fun streamsSendTheOrderAndLanguages() = runTest {
        answer("category_streams.json")
        val page = categories.streams("Minecraft", StreamOrder.RecentlyStarted, setOf(StreamLanguage.IT, StreamLanguage.ZH_HK), "c0")
        assertEquals(listOf("yogscast", "geminitay"), page.items.map { it.login })
        assertEquals("c2", page.next)
        val first = page.items.first()
        assertEquals("20786541", first.userId)
        assertEquals(3427, first.viewers)
        assertEquals("Minecraft", first.category)
        assertEquals("1D1C59", first.colorHex)
        assertEquals("""{"name":"Minecraft","sort":"RECENT","languages":["IT","ZH_HK"],"cursor":"c0"}""", plainRequest("CategoryStreams")["variables"].toString())
    }

    @Test
    fun streamsWithoutLanguagesOrCursorSendNeither() = runTest {
        answer("category_streams.json")
        categories.streams("Minecraft", StreamOrder.MostViewers, emptySet(), null)
        assertEquals("""{"name":"Minecraft","sort":"VIEWER_COUNT"}""", plainRequest("CategoryStreams")["variables"].toString())
    }

    @Test
    fun videosSendTypeOrderAndLowerCaseLanguages() = runTest {
        answer("category_videos.json")
        categories.videos("Minecraft", VideoType.Highlight, VideoOrder.MostViewed, setOf(StreamLanguage.IT), null)
        assertEquals(
            """{"name":"Minecraft","types":["HIGHLIGHT"],"sort":"VIEWS","languages":["it"]}""",
            plainRequest("CategoryVideos")["variables"].toString(),
        )
        answer("category_videos.json")
        categories.videos("Minecraft", VideoType.Archive, VideoOrder.Newest, setOf(StreamLanguage.ZH_HK), "x")
        assertEquals(
            """{"name":"Minecraft","types":["ARCHIVE"],"sort":"TIME","languages":["zh-hk"],"cursor":"x"}""",
            plainRequest("CategoryVideos")["variables"].toString(),
        )
        answer("category_videos.json")
        categories.videos("Minecraft", VideoType.Upload, VideoOrder.Newest, emptySet(), null)
        assertEquals("""{"name":"Minecraft","types":["UPLOAD"],"sort":"TIME"}""", plainRequest("CategoryVideos")["variables"].toString())
    }

    @Test
    fun videosKnowTheirChannel() = runTest {
        answer("category_videos.json")
        val page = categories.videos("Minecraft", VideoType.Highlight, VideoOrder.Newest, emptySet(), null)
        // The second video has no owner: it is not a video of any channel and is left out.
        val video = page.items.single()
        assertEquals("2961225577", video.id)
        assertEquals("lunaplays", video.channelLogin)
        assertEquals("LunaPlays", video.channelName)
        assertEquals(VideoType.Highlight, video.type)
        assertEquals(7260, video.lengthSeconds)
        assertEquals("2961225578|0|2026-12-17T12:00:00Z", page.next)
    }

    @Test
    fun clipsSendThePeriodAndLanguages() = runTest {
        answer("category_clips.json")
        val page = categories.clips("Minecraft", ClipPeriod.LastMonth, setOf(StreamLanguage.ZH_HK, StreamLanguage.EN), "p")
        assertEquals("NDA=", page.next)
        assertEquals(
            """{"name":"Minecraft","period":"LAST_MONTH","languages":["ZH_HK","EN"],"cursor":"p"}""",
            plainRequest("CategoryClips")["variables"].toString(),
        )
        answer("category_clips.json")
        categories.clips("Minecraft", ClipPeriod.AllTime, emptySet(), null)
        assertEquals("""{"name":"Minecraft","period":"ALL_TIME"}""", plainRequest("CategoryClips")["variables"].toString())
    }

    @Test
    fun clipsKnowTheirChannel() = runTest {
        answer("category_clips.json")
        val clip = categories.clips("Minecraft", ClipPeriod.LastWeek, emptySet(), null).items.single()
        assertEquals("ReliablePowerfulOilBatChest", clip.slug)
        assertEquals("lirik", clip.channelLogin)
        assertEquals("LIRIK", clip.channelName)
        assertEquals("ToriWoo", clip.clipper)
        assertEquals(57274, clip.views)
    }

    @Test
    fun theStatusSaysFollowed() = runTest {
        answer("category_follow_status_followed.json")
        assertEquals(FollowStatus("743", own = false, followed = true), categories.followStatus("Chess"))
        assertEquals("""{"name":"Chess"}""", plainRequest("CategoryFollow")["variables"].toString())
    }

    @Test
    fun theStatusSaysNotFollowed() = runTest {
        answer("category_follow_status_not_followed.json")
        assertEquals(FollowStatus("743", own = false, followed = false), categories.followStatus("Chess"))
    }

    @Test
    fun nobodySignedInHasNoStatus() = runTest {
        answer("category_follow_status_signed_out.json")
        assertNull(categories.followStatus("Chess"))
    }

    @Test
    fun anUnknownCategoryHasNoStatus() = runTest {
        answer("category_follow_status_unknown.json")
        assertNull(categories.followStatus("nothing"))
    }

    /** The follow may be what Twitch could not say: that is not "not followed". One that is there is sure. */
    @Test
    fun anErrorBesideNoFollowIsAFailure() = runTest {
        server.enqueue(MockResponse().setBody("""{"errors":[{"message":"service error","path":["game","self","follow"]}],"data":{"currentUser":{"id":"1"},"game":{"id":"743","self":{"follow":null}}}}"""))
        server.enqueue(MockResponse().setBody("""{"errors":[{"message":"service error"}],"data":{"currentUser":{"id":"1"},"game":{"id":"743","self":{"follow":{"followedAt":null}}}}}"""))

        val failure = runCatching { categories.followStatus("Chess") }.exceptionOrNull()

        assertTrue("$failure", failure is TwitchGqlException)
        assertEquals(FollowStatus("743", own = false, followed = true), categories.followStatus("Chess"))
    }

    @Test
    fun followSendsTheGameId() = runTest {
        answer("category_follow_ok.json")
        assertTrue(categories.follow("743"))
        val sent = server.takeRequest().persisted("FollowGameButton_FollowGame", "b846b65ba4bc9a3561dbe2d069d95deed9b9e031bcfda2482d1bedd84a1c2eb3")
        assertEquals("""{"input":{"gameID":"743"}}""", sent["variables"].toString())
    }

    @Test
    fun aFollowWithoutAFollowFails() = runTest {
        answer("category_follow_no_follow.json")
        assertFalse(categories.follow("743"))
        server.takeRequest()
        answer("follow_empty.json")
        assertFalse(categories.follow("743"))
        server.takeRequest()
    }

    @Test
    fun aFollowWithErrorsFails() = runTest {
        answer("follow_errors.json")
        assertFalse(categories.follow("743"))
        server.takeRequest()
    }

    @Test
    fun unfollowSendsTheGameId() = runTest {
        answer("category_unfollow_ok.json")
        assertTrue(categories.unfollow("743"))
        val sent = server.takeRequest().persisted("FollowGameButton_UnfollowGame", "811e02e396ebba0664f21ff002f2eff3c6f57e8af9aedb4f4dfa77cefd0db43d")
        assertEquals("""{"input":{"gameID":"743"}}""", sent["variables"].toString())
    }

    @Test
    fun anUnfollowWithErrorsFails() = runTest {
        answer("follow_errors.json")
        assertFalse(categories.unfollow("743"))
        server.takeRequest()
        answer("category_unfollow_empty.json")
        assertFalse(categories.unfollow("743"))
        server.takeRequest()
    }

    @Test
    fun followedCategoriesMostWatchedFirst() = runTest {
        answer("followed_categories.json")
        val followed = categories.followedCategories()
        assertEquals(listOf("Minecraft", "Chess", "Just Chatting"), followed.map { it.name })
        assertEquals(59210, followed.first().viewers)
        assertEquals("https://static-cdn.jtvnw.net/ttv-boxart/743-180x240.jpg", followed[1].boxArtUrl)
        plainRequest("FollowedCategories")
    }

    @Test
    fun followedCategoriesWithoutAPersonThrow() = runTest {
        answer("follows_signed_out.json")
        try {
            categories.followedCategories()
            fail("expected TwitchGqlException")
        } catch (_: TwitchGqlException) {
        }
    }
}
