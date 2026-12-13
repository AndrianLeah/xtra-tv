package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.ClipPeriod
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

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

    @Test
    fun popularLiveMapsAndKeepsOrder() = runTest {
        server.enqueue(ok("popular_live.json"))
        val streams = browse.popularLive()
        assertEquals(listOf("squeezie", "eliasn97", "gothamchess"), streams.map { it.login })
        assertEquals(140487, streams[0].viewers)
        assertEquals("Rocket League", streams[0].category)
    }

    @Test
    fun topCategoriesMapBoxArtAndViewers() = runTest {
        server.enqueue(ok("top_categories.json"))
        val first = browse.topCategories().first()
        assertEquals("Just Chatting", first.name)
        assertEquals(560170, first.viewers)
        assertEquals("https://static-cdn.jtvnw.net/ttv-boxart/509658-180x240.jpg", first.boxArtUrl)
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
    }

    @Test
    fun unknownChannelIsNull() = runTest {
        server.enqueue(ok("channel_unknown.json"))
        assertNull(channels.channel("nobody_here"))
    }

    @Test
    fun videosMapLengthAndViews() = runTest {
        server.enqueue(ok("videos.json"))
        val videos = channels.videos("lirik")
        assertEquals(listOf("2957775038", "2955747194", "2955176687"), videos.map { it.id })
        assertEquals(23280, videos[1].lengthSeconds)
        assertEquals(187961, videos[1].views)
        assertEquals("lirik", videos[1].channelLogin)
        assertEquals("LIRIK", videos[1].channelName)
    }

    @Test
    fun noVideosIsEmpty() = runTest {
        server.enqueue(ok("videos_empty.json"))
        assertTrue(channels.videos("luna").isEmpty())
    }

    @Test
    fun clipsSendThePeriod() = runTest {
        server.enqueue(ok("clips.json"))
        val clips = channels.clips("lirik", ClipPeriod.LastMonth)
        assertTrue(server.takeRequest().body.readUtf8().contains("LAST_MONTH"))
        assertEquals(60, clips[0].durationSeconds)
        assertEquals(57274, clips[0].views)
        assertEquals("ToriWoo", clips[0].clipper)
    }
}
