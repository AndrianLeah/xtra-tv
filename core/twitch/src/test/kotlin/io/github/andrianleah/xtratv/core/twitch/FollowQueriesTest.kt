package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.LiveStream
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
 * No real network. `follow_ok`, `unfollow_ok` and `follows_blank_cursor` are Twitch's real answers (following and
 * unfollowing riotgames on 2026-12-17; the last with `hasNextPage` set to true); the rest are invented, shaped like them.
 */
class FollowQueriesTest {
    private val server = MockWebServer()
    private lateinit var follows: FollowQueries

    @Before
    fun setUp() {
        server.start()
        follows = FollowQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "0123456789abcdef0123456789abcdef", endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun answer(name: String) = server.enqueue(MockResponse().setBody(fixture(name)))

    /** Takes the next plain request: signed in, a named operation [operation]; returns its body. */
    private fun plainRequest(operation: String) = server.takeRequest().let { request ->
        assertEquals("OAuth old", request.getHeader("Authorization"))
        Json.parseToJsonElement(request.body.readUtf8()).jsonObject.also { body ->
            val query = body["query"]!!.jsonPrimitive.content
            assertTrue(query, query.startsWith("query $operation("))
        }
    }

    @Test
    fun theStatusSaysFollowed() = runTest {
        answer("follow_status_followed.json")
        assertEquals(FollowStatus("36029255", own = false, followed = true), follows.followStatus("lunaplays"))
        assertEquals("""{"login":"lunaplays"}""", plainRequest("FollowStatus")["variables"].toString())
    }

    @Test
    fun theStatusSaysNotFollowed() = runTest {
        answer("follow_status_not_followed.json")
        assertEquals(FollowStatus("36029255", own = false, followed = false), follows.followStatus("lunaplays"))
    }

    @Test
    fun ownChannelIsOwn() = runTest {
        answer("follow_status_own.json")
        assertEquals(FollowStatus("36029255", own = true, followed = false), follows.followStatus("lunaplays"))
    }

    @Test
    fun nobodySignedInHasNoStatus() = runTest {
        answer("follow_status_signed_out.json")
        assertNull(follows.followStatus("lunaplays"))
    }

    @Test
    fun anUnknownChannelHasNoStatus() = runTest {
        answer("follow_status_unknown.json")
        assertNull(follows.followStatus("nobody"))
    }

    /** The follow may be what Twitch could not say: that is not "not followed". One that is there is sure. */
    @Test
    fun anErrorBesideNoFollowIsAFailure() = runTest {
        server.enqueue(MockResponse().setBody("""{"errors":[{"message":"service error","path":["user","self","follower"]}],"data":{"currentUser":{"id":"1"},"user":{"id":"2","self":{"follower":null}}}}"""))
        server.enqueue(MockResponse().setBody("""{"errors":[{"message":"service error"}],"data":{"currentUser":{"id":"1"},"user":{"id":"2","self":{"follower":{"followedAt":null}}}}}"""))

        val failure = runCatching { follows.followStatus("lunaplays") }.exceptionOrNull()

        assertTrue("$failure", failure is TwitchGqlException)
        assertEquals(FollowStatus("2", own = false, followed = true), follows.followStatus("lunaplays"))
    }

    @Test
    fun followSendsTheInput() = runTest {
        answer("follow_ok.json")
        assertTrue(follows.follow("36029255"))
        val sent = server.takeRequest().persisted("FollowButton_FollowUser", "800e7346bdf7e5278a3c1d3f21b2b56e2639928f86815677a7126b093b2fdd08")
        assertEquals("""{"input":{"targetID":"36029255","disableNotifications":false}}""", sent["variables"].toString())
    }

    @Test
    fun aFollowWithAnErrorFails() = runTest {
        answer("follow_error.json")
        assertFalse(follows.follow("36029255"))
        server.takeRequest()
    }

    @Test
    fun aFollowWithErrorsFails() = runTest {
        answer("follow_errors.json")
        assertFalse(follows.follow("36029255"))
        server.takeRequest()
    }

    /** An answer that does not say the follow was made is not a follow. */
    @Test
    fun aFollowWithoutAFollowFails() = runTest {
        answer("follow_empty.json")
        assertFalse(follows.follow("36029255"))
        server.takeRequest()
    }

    @Test
    fun unfollowSendsTheInput() = runTest {
        answer("unfollow_ok.json")
        assertTrue(follows.unfollow("36029255"))
        val sent = server.takeRequest().persisted("FollowButton_UnfollowUser", "f7dae976ebf41c755ae2d758546bfd176b4eeb856656098bb40e0a672ca0d880")
        assertEquals("""{"input":{"targetID":"36029255"}}""", sent["variables"].toString())
    }

    /** Twitch refused it with `errors`, or answered without the unfollow (its real answer has no `error` field). */
    @Test
    fun aFailedUnfollowFails() = runTest {
        answer("follow_errors.json")
        assertFalse(follows.unfollow("36029255"))
        server.takeRequest()
        answer("unfollow_empty.json")
        assertFalse(follows.unfollow("36029255"))
        server.takeRequest()
    }

    @Test
    fun followedLiveMapsFields() = runTest {
        answer("followed_single.json")

        val streams = follows.followedLive()

        assertEquals(
            listOf(LiveStream(
                userId = "1", login = "lunaplays", displayName = "lunaplays", avatarUrl = "https://img.test/luna.png",
                title = "Cozy farm marathon", category = "Stardew Valley", viewers = 4200,
                startedAt = "2026-12-12T09:00:00Z", previewUrl = "https://img.test/luna-{width}x{height}.jpg", colorHex = null,
                streamId = "s1", categoryId = "g",
            )),
            streams,
        )
    }

    @Test
    fun followedLiveReadsChannelColour() = runTest {
        answer("followed_colour.json")

        val streams = follows.followedLive()

        assertEquals(listOf("FF90B3", null), streams.map { it.colorHex })
        assertEquals("https://img.test/luna-640x360.jpg", streams.first().previewUrl)
        assertEquals(null, streams.last().category)
    }

    @Test
    fun followedLiveSendsPlainQueryWithColour() = runTest {
        answer("followed_single.json")

        follows.followedLive()

        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("\"query\"") && body.contains("followedLiveUsers") && body.contains("primaryColorHex"))
        assertFalse(body, body.contains("persistedQuery"))
    }

    @Test
    fun followsCursorAcrossPages() = runTest {
        answer("followed_page1.json")
        answer("followed_page2.json")

        val streams = follows.followedLive()

        assertEquals(103, streams.size)
        assertEquals("chan103", streams.last().login)
        server.takeRequest()
        val second = server.takeRequest().body.readUtf8()
        assertTrue(second, second.contains("\"cursor\":\"c100\""))
    }

    /** Twitch answering the same cursor twice (a list that would never end) ends the list, with each channel once. */
    @Test
    fun followedLiveStopsOnARepeatedCursor() = runTest {
        repeat(5) { answer("followed_repeat_cursor.json") }

        val streams = follows.followedLive()

        assertEquals(2, server.requestCount)
        assertEquals(listOf("lunaplays"), streams.map { it.login })
    }

    /** A channel on two pages (it moved while the list is sorted by viewers) shows once, as and where it came first. */
    @Test
    fun aChannelOnTwoPagesIsLiveOnce() = runTest {
        answer("followed_repeat_cursor.json")
        answer("followed_overlap.json")

        val streams = follows.followedLive()

        assertEquals(listOf("lunaplays", "novaplays"), streams.map { it.login })
        assertEquals(4200, streams.first().viewers)
    }

    @Test
    fun followedLiveStopsOnABlankCursor() = runTest {
        repeat(5) { answer("followed_blank_cursor.json") }

        assertEquals(1, follows.followedLive().size)

        assertEquals(1, server.requestCount)
    }

    @Test
    fun everyPageOfFollowsIsRead() = runTest {
        answer("follows_page1.json")
        answer("follows_page2.json")
        val channels = follows.followedChannels()
        assertEquals(listOf("lunaplays", "quietone", "nevershown"), channels.map { it.login })
        assertEquals("""{"cursor":null}""", plainRequest("FollowedChannels")["variables"].toString())
        assertEquals("""{"cursor":"c2"}""", plainRequest("FollowedChannels")["variables"].toString())
    }

    /** Twitch gives the last channel an empty cursor: asking from "" again would never end. */
    @Test
    fun aBlankCursorEndsTheFollows() = runTest {
        answer("follows_blank_cursor.json")
        answer("follows_page2.json")
        assertEquals(listOf("riotgames"), follows.followedChannels().map { it.login })
        assertEquals(1, server.requestCount)
    }

    @Test
    fun followedChannelsStopOnARepeatedCursor() = runTest {
        repeat(5) { answer("follows_repeat_cursor.json") }
        assertEquals(listOf("riotgames"), follows.followedChannels().map { it.login })
        assertEquals(2, server.requestCount)
    }

    /** A channel on two pages shows once, as and where it came first. */
    @Test
    fun aChannelOnTwoPagesIsFollowedOnce() = runTest {
        answer("follows_page1.json")
        answer("follows_overlap.json")
        val channels = follows.followedChannels()
        assertEquals(listOf("lunaplays", "quietone", "nevershown"), channels.map { it.login })
        assertEquals(1234, channels.first().viewers)
    }

    @Test
    fun aChannelThatNeverStreamedHasNoLastLive() = runTest {
        answer("follows_page1.json")
        answer("follows_page2.json")
        val never = follows.followedChannels().single { it.login == "nevershown" }
        assertNull(never.lastLiveAt)
        assertNull(never.viewers)
        assertEquals("2025-01-15T20:00:00Z", never.followedAt)
    }

    @Test
    fun aLiveChannelHasViewers() = runTest {
        answer("follows_page1.json")
        answer("follows_page2.json")
        val channels = follows.followedChannels()
        val live = channels.first()
        assertEquals(1234, live.viewers)
        assertEquals("2026-12-16T18:00:00Z", live.lastLiveAt)
        assertEquals("9146FF", live.colorHex)
        assertNull(channels[1].viewers)
        assertNull(channels[1].colorHex)
    }

    @Test
    fun videosOfEveryTypeNewestFirst() = runTest {
        answer("follow_videos.json")
        val videos = follows.latestVideos(listOf("36029255", "2002"), perChannel = 2)
        assertEquals(listOf("v1", "v2", "v4", "v3"), videos.map { it.id })
        assertEquals(listOf(VideoType.Archive, VideoType.Upload, VideoType.Upload, VideoType.Highlight), videos.map { it.type })
        assertEquals("lunaplays", videos[0].channelLogin)
        assertEquals("QuietOne", videos[1].channelName)
        val sent = plainRequest("FollowedVideos")["variables"].toString()
        assertEquals("""{"ids":["36029255","2002"],"first":2}""", sent)
    }

    @Test
    fun followsWithoutACurrentUserThrow() = runTest {
        answer("follows_signed_out.json")
        try {
            follows.followedChannels()
            fail("expected TwitchGqlException")
        } catch (_: TwitchGqlException) {
        }
    }

    /** A GraphQL error is not "No videos yet": it fails, so the tab offers to try again. */
    @Test
    fun aVideosAnswerWithErrorsThrows() = runTest {
        answer("follow_videos_errors.json")
        try {
            follows.latestVideos(listOf("36029255"), perChannel = 5)
            fail("expected TwitchGqlException")
        } catch (_: TwitchGqlException) {
        }
    }

    @Test
    fun noChannelsAskNothing() = runTest {
        assertEquals(emptyList<Any>(), follows.latestVideos(emptyList(), perChannel = 5))
        assertEquals(0, server.requestCount)
    }
}
