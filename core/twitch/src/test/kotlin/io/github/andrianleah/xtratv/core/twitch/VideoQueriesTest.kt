package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Fixtures: a public VOD's details captured 2026-12-13 with the exact query; the storyboard index trimmed by hand. */
class VideoQueriesTest {
    private val server = MockWebServer()
    private lateinit var videos: VideoQueries

    @Before
    fun setUp() {
        server.start()
        val http = OkHttpClient()
        videos = VideoQueries(GqlClient(http, FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql")), http)
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun videoDetailsCarryTheOwner() = runTest {
        server.enqueue(MockResponse().setBody(fixture("video_details.json")))
        val details = videos.video("2955747194")!!
        assertEquals("2955747194", details.video.id)
        assertEquals(23_280, details.video.lengthSeconds)
        assertEquals("lirik", details.video.channelLogin)
        assertEquals("LIRIK", details.video.channelName)
        assertEquals("23161357", details.channelId)
        assertEquals("00CCFF", details.colorHex)
        assertEquals(true, details.seekPreviewsUrl?.endsWith("/storyboards/2955747194-info.json"))
    }

    @Test
    fun missingVideoIsNull() = runTest {
        server.enqueue(MockResponse().setBody(fixture("video_missing.json")))
        assertNull(videos.video("1"))
    }

    @Test
    fun storyboardIsTheSharpOneWithFullImageUrls() = runTest {
        server.enqueue(MockResponse().setBody(fixture("storyboard.json")))
        val board = videos.storyboard(server.url("/abc/storyboards/v-info.json").toString())!!
        assertEquals(5, board.cols)
        assertEquals(10, board.rows)
        assertEquals(220, board.width)
        assertEquals(124, board.height)
        assertEquals(117, board.intervalSeconds)
        assertEquals(200, board.count)
        assertEquals(server.url("/abc/storyboards/v-high-1.jpg").toString(), board.images[1])
    }
}
