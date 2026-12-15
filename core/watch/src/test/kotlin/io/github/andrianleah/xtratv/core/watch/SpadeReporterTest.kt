package io.github.andrianleah.xtratv.core.watch

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentLinkedQueue

class SpadeReporterTest {
    private val server = MockWebServer()
    private val posts = ConcurrentLinkedQueue<RecordedRequest>()
    private val trackAnswers = ArrayDeque<Int>()
    private var pageHits = 0
    private var page = ""

    private val minute = MinuteWatched(
        broadcastId = "318114209653", channelId = "233741947", login = "strogo", game = "Counter-Strike", gameId = "32399",
        userId = "1619291571", minutesLogged = 3, secondsOffset = 42, clientTimeMs = Instant.parse("2026-12-14T18:03:42.123Z").toEpochMilli(),
    )

    /** Twitch's CDN and channel pages, served here: the client's requests to them are sent to the mock server. */
    private val http = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        val local = if (request.url.host == "static.twitchcdn.net") request.newBuilder().url(server.url(request.url.encodedPath)).build() else request
        chain.proceed(local)
    }.build()

    private lateinit var reporter: SpadeReporter

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/strogo" -> { pageHits++; MockResponse().setBody(page) }
                "/config/settings.4f1c2b.js" -> MockResponse().setBody("""window.__twilightSettings = {"spade_url":"${trackUrl()}","other":1}""")
                "/track" -> { posts.add(request); MockResponse().setResponseCode(synchronized(trackAnswers) { trackAnswers.removeFirstOrNull() } ?: 204) }
                else -> MockResponse().setResponseCode(404)
            }
        }
        server.start()
        page = """<script>window.__config = {"spade_url":"${trackUrl().replace("/", "\\/")}"};</script>"""
        // Twitch's address is the mock server's /track here.
        reporter = SpadeReporter(http, pageUrl = { server.url("/$it").toString() }, trusted = { it.encodedPath == "/track" })
    }

    @After
    fun tearDown() = server.shutdown()

    private fun trackUrl() = server.url("/track").toString()

    private fun RecordedRequest.event(): JsonObject {
        assertEquals("application/x-www-form-urlencoded", headers["Content-Type"]?.substringBefore(";"))
        val form = body.readUtf8()
        assertTrue(form, form.startsWith("data="))
        val events = Json.parseToJsonElement(String(Base64.getDecoder().decode(form.removePrefix("data=")))).jsonArray
        assertEquals(1, events.size)
        return events[0].jsonObject
    }

    @Test
    fun theSpadeUrlIsFoundInThePage() = runTest {
        assertTrue(reporter.report(minute))
        assertEquals(1, posts.size)
        assertTrue(reporter.report(minute.copy(minutesLogged = 4)))
        assertEquals("the address is kept for the session", 1, pageHits)
    }

    /** A channel's page also holds what its streamer wrote: an address planted there must not get who is watching. */
    @Test
    fun anAddressThatIsNotTwitchsIsPassedOver() = runTest {
        page = "<title>'spade_url':'${server.url("/steal")}'</title>" + page
        assertTrue(reporter.report(minute))
        assertEquals("/track", posts.single().path)
    }

    @Test
    fun onlyTwitchOverHttpsIsTrusted() {
        assertTrue(isTwitch("https://spade.twitch.tv/track".toHttpUrl()))
        assertFalse(isTwitch("http://spade.twitch.tv/track".toHttpUrl()))
        assertFalse(isTwitch("https://spade.twitch.tv.evil.com/track".toHttpUrl()))
        assertFalse(isTwitch("https://eviltwitch.tv/track".toHttpUrl()))
    }

    @Test
    fun orInTheSettingsScript() = runTest {
        page = """<link href="https://static.twitchcdn.net/config/settings.4f1c2b.js" rel="preload">"""
        assertTrue(reporter.report(minute))
        assertEquals(1, posts.size)
    }

    @Test
    fun theEventIsEncodedAsTwitchExpects() = runTest {
        reporter.report(minute)
        val event = posts.single().event()
        assertEquals("minute-watched", event["event"]!!.jsonPrimitive.content)
        val p = event["properties"]!!.jsonObject
        fun s(key: String) = p[key]!!.jsonPrimitive.content
        assertEquals("318114209653", s("broadcast_id"))
        assertEquals("233741947", s("channel_id"))
        assertEquals("strogo", s("channel"))
        assertEquals("2026-12-14T18:03:42.123Z", s("client_time"))
        assertEquals("Counter-Strike", s("game"))
        assertEquals("32399", s("game_id"))
        assertFalse(p["hidden"]!!.jsonPrimitive.boolean)
        assertTrue(p["is_live"]!!.jsonPrimitive.boolean)
        assertTrue(p["live"]!!.jsonPrimitive.boolean)
        assertTrue(p["logged_in"]!!.jsonPrimitive.boolean)
        assertEquals("channel", s("location"))
        assertEquals(3, p["minutes_logged"]!!.jsonPrimitive.int)
        assertFalse(p["muted"]!!.jsonPrimitive.boolean)
        assertEquals("site", s("player"))
        assertEquals(42, p["seconds_offset"]!!.jsonPrimitive.int)
        assertEquals("1619291571", s("user_id"))
        assertEquals(16, p.size)
    }

    @Test
    fun aFailedPostFindsTheUrlAgainOnce() = runTest {
        assertTrue(reporter.report(minute))
        synchronized(trackAnswers) { trackAnswers.add(500) }
        assertTrue(reporter.report(minute.copy(minutesLogged = 4)))
        assertEquals(2, pageHits)
        assertEquals(3, posts.size)
    }

    @Test
    fun aSecondFailureGivesUp() = runTest {
        assertTrue(reporter.report(minute))
        synchronized(trackAnswers) { trackAnswers.addAll(listOf(500, 500)) }
        assertFalse(reporter.report(minute.copy(minutesLogged = 4)))
        assertEquals(3, posts.size)
        assertTrue("the next minute looks for the address again", reporter.report(minute.copy(minutesLogged = 5)))
        assertEquals(3, pageHits)
    }
}
