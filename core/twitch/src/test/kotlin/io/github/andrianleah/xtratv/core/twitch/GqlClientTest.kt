package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.LiveStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import kotlin.coroutines.CoroutineContext

internal fun fixture(name: String): String =
    requireNotNull(object {}.javaClass.getResource("/gql/$name")) { "missing fixture $name" }.readText()

internal class FakeTokens(var token: String? = "old", private val next: String? = "new") : TokenProvider {
    var refreshCount = 0
    override suspend fun current(): AuthToken? = token?.let { AuthToken(it, "r", Long.MAX_VALUE) }
    override suspend fun refreshed(refused: AuthToken): AuthToken? {
        refreshCount++
        assertEquals("the token that was sent", token, refused.accessToken)
        token = next
        return current()
    }
}

class GqlClientTest {
    private val server = MockWebServer()
    private val tokens = FakeTokens()
    private lateinit var gql: GqlClient

    @Before
    fun setUp() {
        server.start()
        gql = GqlClient(OkHttpClient(), tokens, deviceId = "0123456789abcdef0123456789abcdef", endpoint = server.url("/gql"))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun ok(name: String) = MockResponse().setBody(fixture(name))

    @Test
    fun followedLiveMapsFields() = runTest {
        server.enqueue(ok("followed_single.json"))

        val streams = gql.followedLive()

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
        server.enqueue(ok("followed_colour.json"))

        val streams = gql.followedLive()

        assertEquals(listOf("FF90B3", null), streams.map { it.colorHex })
        assertEquals("https://img.test/luna-640x360.jpg", streams.first().previewUrl)
        assertEquals(null, streams.last().category)
    }

    @Test
    fun followedLiveSendsPlainQueryWithColour() = runTest {
        server.enqueue(ok("followed_single.json"))

        gql.followedLive()

        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("\"query\"") && body.contains("followedLiveUsers") && body.contains("primaryColorHex"))
        assertFalse(body, body.contains("persistedQuery"))
    }

    @Test
    fun streamInfoMapsFields() = runTest {
        server.enqueue(ok("stream_info.json"))

        val info = gql.streamInfo("strogo")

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
        val stream = gql.streamInfo("strogo")!!
        assertEquals("318114209653", stream.streamId)
        assertEquals("32399", stream.categoryId)
    }

    @Test
    fun streamInfoIsNullWhenOfflineOrUnknown() = runTest {
        server.enqueue(ok("stream_info_offline.json"))
        server.enqueue(ok("stream_info_unknown.json"))

        assertEquals(null, gql.streamInfo("strogo"))
        assertEquals(null, gql.streamInfo("nobody"))
    }

    @Test
    fun followsCursorAcrossPages() = runTest {
        server.enqueue(ok("followed_page1.json"))
        server.enqueue(ok("followed_page2.json"))

        val streams = gql.followedLive()

        assertEquals(103, streams.size)
        assertEquals("chan103", streams.last().login)
        server.takeRequest()
        val second = server.takeRequest().body.readUtf8()
        assertTrue(second, second.contains("\"cursor\":\"c100\""))
    }

    /** Twitch answering the same cursor twice (a list that would never end) ends the list, with each channel once. */
    @Test
    fun followedLiveStopsOnARepeatedCursor() = runTest {
        repeat(5) { server.enqueue(ok("followed_repeat_cursor.json")) }

        val streams = gql.followedLive()

        assertEquals(2, server.requestCount)
        assertEquals(listOf("lunaplays"), streams.map { it.login })
    }

    /** A channel on two pages (it moved while the list is sorted by viewers) shows once, as and where it came first. */
    @Test
    fun aChannelOnTwoPagesIsLiveOnce() = runTest {
        server.enqueue(ok("followed_repeat_cursor.json"))
        server.enqueue(ok("followed_overlap.json"))

        val streams = gql.followedLive()

        assertEquals(listOf("lunaplays", "novaplays"), streams.map { it.login })
        assertEquals(4200, streams.first().viewers)
    }

    @Test
    fun followedLiveStopsOnABlankCursor() = runTest {
        repeat(5) { server.enqueue(ok("followed_blank_cursor.json")) }

        assertEquals(1, gql.followedLive().size)

        assertEquals(1, server.requestCount)
    }

    @Test
    fun sendsTvClientIdAndOAuth() = runTest {
        server.enqueue(ok("followed_single.json"))

        gql.followedLive()

        val request = server.takeRequest()
        assertEquals(TwitchClientIds.TV, request.getHeader("Client-Id"))
        assertEquals("OAuth old", request.getHeader("Authorization"))
        assertEquals("0123456789abcdef0123456789abcdef", request.getHeader("X-Device-Id"))
    }

    @Test
    fun refreshesOnceOn401() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"Unauthorized","status":401}"""))
        server.enqueue(ok("followed_single.json"))

        assertEquals(1, gql.followedLive().size)

        assertEquals(1, tokens.refreshCount)
        assertEquals("OAuth old", server.takeRequest().getHeader("Authorization"))
        assertEquals("OAuth new", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun failsWhenStill401AfterRefresh() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401))

        try {
            gql.followedLive()
            fail("expected an error")
        } catch (e: TwitchHttpException) {
            assertEquals(401, e.code)
        }
        assertEquals(1, tokens.refreshCount)
    }

    @Test
    fun playbackTokenParses() = runTest {
        server.enqueue(ok("playback_token.json"))

        val token = gql.playbackToken("lunaplays", "site")

        assertEquals("sig123", token.signature)
        assertTrue(token.value.contains("\"channel\":\"lunaplays\""))
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("ed230aa1e33e07eebb8928504583da78a5173989fadfb1ac94be06a04f3cdbe9"))
        assertTrue(body, body.contains("\"login\":\"lunaplays\""))
        assertTrue(body, body.contains("\"playerType\":\"site\""))
        assertTrue(body, body.contains("\"platform\":\"web\""))
    }

    @Test
    fun playbackTokenUsesAndroidPlatformForAutoplay() = runTest {
        server.enqueue(ok("playback_token.json"))

        gql.playbackToken("lunaplays", "autoplay")

        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("\"platform\":\"android\""))
    }

    @Test
    fun playbackTokenUsesAndroidPlatformForMobileFeed() = runTest {
        server.enqueue(ok("playback_token.json"))

        gql.playbackToken("lunaplays", "mobile_feed", withAuth = false)

        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("\"platform\":\"android\""))
    }

    @Test
    fun playbackTokenWithoutAuthSendsNoAuthorization() = runTest {
        server.enqueue(ok("playback_token.json"))

        gql.playbackToken("lunaplays", "site", withAuth = false)

        assertFalse(server.takeRequest().headers.names().contains("Authorization"))
    }

    @Test
    fun playbackTokenUsesGivenDeviceId() = runTest {
        server.enqueue(ok("playback_token.json"))

        gql.playbackToken("lunaplays", "popout", withAuth = false, deviceId = "f".repeat(32))

        assertEquals("f".repeat(32), server.takeRequest().getHeader("X-Device-Id"))
    }

    /** Twitch can send errors beside what was asked for: the answer is good, and nothing of it is lost. */
    @Test
    fun errorsBesideWhatWasAskedAreLetGo() = runTest {
        val error = """{"errors":[{"message":"service timeout","path":["user","stream","game"]}],"""
        server.enqueue(MockResponse().setBody(error + fixture("stream_info.json").trimStart().removePrefix("{")))

        assertEquals("strogo", gql.streamInfo("strogo")?.login)
    }

    @Test
    fun anAnswerWithoutDataIsAFailure() = runTest {
        server.enqueue(MockResponse().setBody("""{"data":null}"""))

        val answer = runCatching { gql.streamInfo("strogo") }

        assertTrue("$answer", answer.exceptionOrNull() is TwitchGqlException)
    }

    /** The caller is the screen's thread: an answer can be a hundred channels, or a minute of a busy chat. */
    @Test
    fun theAnswerIsDecodedInTheBackground() = runTest {
        var dispatched = 0
        val counting = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched++
                block.run()
            }
        }
        val client = GqlClient(OkHttpClient(), tokens, deviceId = "d".repeat(32), endpoint = server.url("/gql"), background = counting)
        server.enqueue(ok("stream_info.json"))
        server.enqueue(ok("follow_ok.json"))

        client.streamInfo("strogo")
        assertEquals(1, dispatched)
        client.persistedMutation("FollowUser", "hash", buildJsonObject { }, "followUser")
        assertEquals(2, dispatched)
    }

    @Test
    fun badgesMergeChannelOverGlobal() = runTest {
        server.enqueue(ok("badges.json"))

        val badges = gql.badges("strogo")

        assertEquals("https://channel.test/subscriber-0.png", badges.single { it.setId == "subscriber" && it.version == "0" }.imageUrl)
        assertEquals(
            "https://static-cdn.jtvnw.net/badges/v1/3267646d-33f0-4b17-b3df-f923a41db1d0/2",
            badges.single { it.setId == "moderator" }.imageUrl,
        )
    }

    @Test
    fun badgeRequestsUseTheChannelLogin() = runTest {
        server.enqueue(ok("badges.json"))

        gql.badges("strogo")

        val request = server.takeRequest()
        assertTrue(request.body.readUtf8().contains("\"login\":\"strogo\""))
        assertFalse(request.headers.names().contains("Authorization"))
    }
}
