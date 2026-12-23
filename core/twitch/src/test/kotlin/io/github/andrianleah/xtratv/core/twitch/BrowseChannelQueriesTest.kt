package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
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
import java.time.Instant

/** Fixtures captured from Twitch on 2026-12-13 with the exact queries the code sends (public channels). */
class BrowseChannelQueriesTest {
    private val server = MockWebServer()
    private lateinit var browse: BrowseQueries
    private lateinit var channels: ChannelQueries

    @Before
    fun setUp() {
        server.start()
        val gql = GqlClient(OkHttpClient(), FakeTokens(), deviceId = "0123456789abcdef0123456789abcdef", endpoint = server.url("/gql"))
        browse = BrowseQueries(gql)
        channels = ChannelQueries(gql)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun ok(name: String) = MockResponse().setBody(fixture(name))

    private fun variables(): JsonObject =
        Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject.getValue("variables").jsonObject

    @Test
    fun liveSendsTheOrderAndLanguages() = runTest {
        server.enqueue(ok("browse_live_page1.json"))
        browse.liveStreams(StreamOrder.RecentlyStarted, linkedSetOf(StreamLanguage.IT, StreamLanguage.EN), null)
        assertEquals("""{"sort":"RECENT","languages":["IT","EN"]}""", variables().toString())
    }

    @Test
    fun allLanguagesSendNoLanguages() = runTest {
        server.enqueue(ok("browse_live_page1.json"))
        browse.liveStreams(StreamOrder.MostViewers, emptySet(), null)
        assertEquals("""{"sort":"VIEWER_COUNT"}""", variables().toString())
    }

    @Test
    fun liveAsksTheNextPageWithTheCursor() = runTest {
        server.enqueue(ok("browse_live_page1.json"))
        server.enqueue(ok("browse_live_page2.json"))
        val first = browse.liveStreams(StreamOrder.MostViewers, emptySet(), null)
        assertEquals(listOf("leva2k", "kr1stw"), first.items.map { it.login })
        assertEquals("eyJzIjo0ODU4LjkifQ", first.next)
        assertEquals(58986, first.items[0].viewers)
        assertEquals("Chess", first.items[0].category)
        server.takeRequest()

        val second = browse.liveStreams(StreamOrder.MostViewers, emptySet(), first.next)
        assertEquals("eyJzIjo0ODU4LjkifQ", variables().getValue("cursor").jsonPrimitive.content)
        // Twitch repeats about one stream between two pages; the pager drops it, the page gives what it was told.
        assertEquals(listOf("kr1stw", "hardparadox"), second.items.map { it.login })
    }

    @Test
    fun theLastLivePageHasNoNext() = runTest {
        server.enqueue(ok("browse_live_page2.json"))
        assertNull(browse.liveStreams(StreamOrder.MostViewers, emptySet(), "eyJzIjo0ODU4LjkifQ").next)
    }

    @Test
    fun categoriesComeInPages() = runTest {
        server.enqueue(ok("top_categories_page.json"))
        val page = browse.topCategories(null)
        assertEquals(listOf("Just Chatting", "Grand Theft Auto V"), page.items.map { it.name })
        assertEquals(297255, page.items[0].viewers)
        assertEquals("https://static-cdn.jtvnw.net/ttv-boxart/509658-180x240.jpg", page.items[0].boxArtUrl)
        assertEquals("eyJzIjo2MCwiZCI6ZmFsc2V9", page.next)
        assertTrue("cursor" !in variables())
    }

    @Test
    fun channelLiveHasItsStream() = runTest {
        server.enqueue(ok("channel_live.json"))
        val page = channels.channel("squeezie")!!
        assertEquals("52130765", page.id)
        assertEquals("Squeezie", page.displayName)
        assertEquals(5951904, page.followers)
        assertEquals(140487, page.live?.viewers)
        assertEquals("Rocket League", page.live?.category)
    }

    @Test
    fun channelOfflineHasNoStream() = runTest {
        server.enqueue(ok("channel_offline.json"))
        val page = channels.channel("pokimane")!!
        assertEquals(9422902, page.followers)
        assertNull(page.live)
        assertEquals("2026-12-10T19:30:00Z", page.lastLiveAt)
    }

    /** The stream may be what Twitch could not say: that is not "offline". */
    @Test
    fun anErrorOnTheStreamThatIsMissingIsAFailure() = runTest {
        val onTheStream = """{"message":"service error","path":["user","stream"]}"""
        val insideTheStream = """{"message":"service error","path":["user","stream","viewersCount"]}"""
        val onTheFollowers = """{"message":"service error","path":["user","followers"]}"""
        val onNothingNamed = """{"message":"service error"}"""
        for (errors in listOf(onTheStream, insideTheStream, "$onTheFollowers,$onTheStream", onNothingNamed)) {
            server.enqueue(MockResponse().setBody("""{"errors":[$errors],"data":{"user":{"id":"1","login":"luna","stream":null}}}"""))

            val failure = runCatching { channels.channel("luna") }.exceptionOrNull()

            assertTrue("$errors: $failure", failure is TwitchGqlException)
        }
    }

    /** Twitch names the field it failed on: when that is not the stream, a channel without one is offline, and its page is good. */
    @Test
    fun anErrorOnAnotherFieldLeavesAnOfflineChannelItsPage() = runTest {
        val errors = """{"message":"service error","path":["user","followers"]},{"message":"service error","path":["user","lastBroadcast"]}"""
        server.enqueue(MockResponse().setBody("""{"errors":[$errors],"data":{"user":{"id":"1","login":"luna","followers":null,"lastBroadcast":null,"stream":null}}}"""))

        assertEquals(
            ChannelPage(
                id = "1", login = "luna", displayName = "luna", avatarUrl = null, colorHex = null, followers = 0, description = null,
                live = null, lastLiveAt = null,
            ),
            channels.channel("luna"),
        )
    }

    /** A channel seen live is live, whatever else of its page is missing. */
    @Test
    fun anErrorBesideTheStreamIsLetGo() = runTest {
        server.enqueue(MockResponse().setBody("""{"errors":[{"message":"service error","path":["user","followers"]}],"data":{"user":{"id":"1","login":"luna","followers":null,"stream":{"viewersCount":12}}}}"""))

        assertEquals(12, channels.channel("luna")?.live?.viewers)
    }

    @Test
    fun unknownChannelIsNull() = runTest {
        server.enqueue(ok("channel_unknown.json"))
        assertNull(channels.channel("nobody_here"))
    }

    @Test
    fun streamInfoMapsFields() = runTest {
        server.enqueue(ok("stream_info.json"))

        val info = channels.streamInfo("strogo")

        assertEquals(
            LiveStream(
                userId = "233741947", login = "strogo", displayName = "StRoGo", avatarUrl = "https://img.test/strogo.png",
                title = "Major qualifier, day 2", category = "Counter-Strike", viewers = 68153,
                startedAt = "2026-12-13T08:00:00Z", previewUrl = "https://img.test/strogo-640x360.jpg", colorHex = "00FF1F",
                streamId = "318114209653", categoryId = "32399",
            ),
            info,
        )
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("\"login\":\"strogo\""))
    }

    @Test
    fun theStreamIdIsRead() = runTest {
        server.enqueue(ok("stream_info.json"))
        val stream = channels.streamInfo("strogo")!!
        assertEquals("318114209653", stream.streamId)
        assertEquals("32399", stream.categoryId)
    }

    @Test
    fun streamInfoIsNullWhenOfflineOrUnknown() = runTest {
        server.enqueue(ok("stream_info_offline.json"))
        server.enqueue(ok("stream_info_unknown.json"))

        assertEquals(null, channels.streamInfo("strogo"))
        assertEquals(null, channels.streamInfo("nobody"))
    }

    @Test
    fun videosComeInPages() = runTest {
        server.enqueue(ok("videos_page.json"))
        val page = channels.videos("lirik", VideoType.Archive, VideoOrder.Newest, "abc")
        assertEquals(listOf("2957775038", "2955747194"), page.items.map { it.id })
        assertEquals(23280, page.items[1].lengthSeconds)
        assertEquals(187961, page.items[1].views)
        assertEquals("lirik", page.items[1].channelLogin)
        assertEquals("LIRIK", page.items[1].channelName)
        assertEquals("2955747194|187961|2026-12-12T09:00", page.next)
        assertEquals("abc", variables().getValue("cursor").jsonPrimitive.content)
    }

    @Test
    fun noVideosIsEmpty() = runTest {
        server.enqueue(ok("videos_empty.json"))
        val page = channels.videos("luna", VideoType.Archive, VideoOrder.Newest, null)
        assertTrue(page.items.isEmpty())
        assertNull(page.next)
    }

    @Test
    fun videosSendTheTypeAndOrder() = runTest {
        server.enqueue(ok("videos_highlights.json"))
        val page = channels.videos("lirik", VideoType.Highlight, VideoOrder.MostViewed, null)
        val v = variables()
        assertEquals("""["HIGHLIGHT"]""", v.getValue("types").toString())
        assertEquals("VIEWS", v.getValue("sort").jsonPrimitive.content)
        assertEquals(VideoType.Highlight, page.items[0].type)
        assertEquals("2922946401|29472|2026-11-08T07:51:37Z|14391", page.next)
    }

    @Test
    fun aVideoKeepsItsType() = runTest {
        server.enqueue(ok("videos_highlights.json"))
        val page = channels.videos("lirik", VideoType.Highlight, VideoOrder.Newest, null)
        assertEquals(VideoType.Upload, page.items[1].type)
    }

    @Test
    fun theScheduleListsTheComingSegments() = runTest {
        server.enqueue(ok("schedule.json"))
        val segments = channels.schedule("lck")
        assertEquals("lck", variables().getValue("login").jsonPrimitive.content)
        assertEquals(listOf("seg1", "seg2"), segments.map { it.id })
        assertEquals(listOf("LCK", "Just Chatting"), segments.map { it.title })
        assertEquals(Instant.parse("2026-12-18T08:30:00Z"), segments[0].startAt)
        assertEquals(Instant.parse("2026-12-18T12:30:00Z"), segments[0].endAt)
        assertEquals(listOf(false, true), segments.map { it.cancelled })
        assertEquals("League of Legends", segments[0].category)
        assertEquals("https://static-cdn.jtvnw.net/ttv-boxart/21779-144x192.jpg", segments[0].boxArtUrl)
    }

    @Test
    fun noScheduleIsEmpty() = runTest {
        server.enqueue(ok("schedule_none.json"))
        server.enqueue(ok("schedule_empty.json"))
        assertTrue(channels.schedule("luna").isEmpty())
        assertTrue(channels.schedule("luna").isEmpty())
    }

    @Test
    fun aSegmentWithoutEndOrCategory() = runTest {
        server.enqueue(ok("schedule_partial.json"))
        val segment = channels.schedule("luna").single()
        assertNull(segment.endAt)
        assertNull(segment.category)
        assertNull(segment.boxArtUrl)
    }

    @Test
    fun aSegmentWithoutStartIsDropped() = runTest {
        server.enqueue(ok("schedule_partial.json"))
        assertEquals(listOf("seg3"), channels.schedule("luna").map { it.id })
    }

    @Test
    fun clipsGiveTheCursorOnTheLastEdge() = runTest {
        server.enqueue(ok("clips_page.json"))
        val page = channels.clips("lirik", ClipPeriod.LastMonth, null)
        assertEquals(3, page.items.size)
        assertEquals(60, page.items[0].durationSeconds)
        assertEquals(57274, page.items[0].views)
        assertEquals("ToriWoo", page.items[0].clipper)
        assertEquals("NDA=", page.next)
    }

    @Test
    fun aDayOfClipsAsksLastDay() = runTest {
        server.enqueue(ok("clips_page.json"))
        channels.clips("lirik", ClipPeriod.LastDay, null)
        assertEquals("LAST_DAY", variables().getValue("period").jsonPrimitive.content)
    }

    @Test
    fun theEndOfAListIsAnyOfTheFiveSigns() {
        assertEquals("c2", nextCursor("c2", hasNextPage = true, hasEdges = true, asked = "c1"))
        assertNull(nextCursor("c2", hasNextPage = false, hasEdges = true, asked = null))
        assertNull(nextCursor(null, hasNextPage = true, hasEdges = true, asked = null))
        assertNull(nextCursor("", hasNextPage = true, hasEdges = true, asked = null))
        assertNull(nextCursor("  ", hasNextPage = true, hasEdges = true, asked = null))
        assertNull(nextCursor("c2", hasNextPage = true, hasEdges = false, asked = null))
        assertNull(nextCursor("c1", hasNextPage = true, hasEdges = true, asked = "c1"))
    }
}
