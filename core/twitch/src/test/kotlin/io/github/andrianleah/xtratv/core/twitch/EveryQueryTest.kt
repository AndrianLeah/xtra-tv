package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/** What holds for every query the app asks Twitch, each asked here once: a new one goes in [queries]. */
class EveryQueryTest {
    private val server = MockWebServer()
    private lateinit var gql: GqlClient

    @Before
    fun setUp() {
        server.start()
        gql = GqlClient(OkHttpClient(), FakeTokens(), deviceId = "d".repeat(32), endpoint = server.url("/gql"))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun queries(): Map<String, suspend () -> Any?> {
        val browse = BrowseQueries(gql)
        val categories = CategoryQueries(gql)
        val channels = ChannelQueries(gql)
        val follows = FollowQueries(gql)
        val search = SearchQueries(gql)
        return mapOf(
            "who is live of those followed" to { follows.followedLive() },
            "a stream's details" to { channels.streamInfo("luna") },
            "the chat badges" to { BadgeQueries(gql).badges("luna") },
            "whose token it is" to { IdentityQueries(gql).identity(AuthToken("given", null, 0)) },
            "a stream's playback token" to { PlaybackTokens(gql).stream("luna", "site", "d".repeat(32)) },
            "a video's playback token" to { PlaybackTokens(gql).video("1") },
            "the live streams" to { browse.liveStreams(StreamOrder.MostViewers, emptySet(), null) },
            "the categories" to { browse.topCategories(null) },
            "a category" to { categories.info("Chess") },
            "a category's streams" to { categories.streams("Chess", StreamOrder.MostViewers, emptySet(), null) },
            "a category's videos" to { categories.videos("Chess", VideoType.Archive, VideoOrder.Newest, emptySet(), null) },
            "a category's clips" to { categories.clips("Chess", ClipPeriod.LastDay, emptySet(), null) },
            "whether a category is followed" to { categories.followStatus("Chess") },
            "the categories followed" to { categories.followedCategories() },
            "a channel" to { channels.channel("luna") },
            "a channel's videos" to { channels.videos("luna", VideoType.Archive, VideoOrder.Newest, null) },
            "a channel's clips" to { channels.clips("luna", ClipPeriod.LastDay, null) },
            "a channel's schedule" to { channels.schedule("luna") },
            "a channel's recording" to { channels.recording("luna") },
            "a video's chapters" to { ChapterQueries(gql).chapters("1") },
            "a clip" to { ClipPlaybackQueries(gql).clip("slug") },
            "whether a channel is followed" to { follows.followStatus("luna") },
            "the channels followed" to { follows.followedChannels() },
            "the videos of those followed" to { follows.latestVideos(listOf("1"), perChannel = 5) },
            "a bonus to claim" to { PointsQueries(gql).availableClaim("luna") },
            "a prediction" to { PredictionQueries(gql).current("luna") },
            "a search" to { search.search("luna") },
            "the channels found" to { search.channels("luna", null) },
            "the categories found" to { search.categories("luna", null) },
            "the videos found" to { search.videos("luna", null) },
            "a video's details" to { VideoQueries(gql, OkHttpClient()).video("1") },
            "where a video was left" to { ViewingHistoryQueries(gql).position("1") },
            "a video's chat" to { VodCommentsQueries(gql).comments("1", CommentsFrom.Offset(0)) },
        )
    }

    private fun alwaysAnswer(name: String) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setBody(fixture(name))
        }
    }

    /** Twitch sends its own failures with code 200, with no data at all or with null in place of what was asked. */
    @Test
    fun aServiceErrorIsAFailureAndNeverNothingThere() = runTest {
        for (answer in listOf("service_error.json", "service_error_fields.json")) {
            alwaysAnswer(answer)
            val taken = queries().mapValues { (_, ask) -> runCatching { ask() } }.filterValues { it.exceptionOrNull() !is TwitchGqlException }
            assertEquals("$answer read as an answer", emptyMap<String, Any?>(), taken)
        }
    }

    /** The error can be on what lies inside: a null or an empty list there, which alone means "not live" or "no videos", then means nothing. */
    @Test
    fun aServiceErrorInsideWhatWasAskedIsNeverNothingThere() = runTest {
        alwaysAnswer("service_error_inside.json")

        val taken = queries().mapValues { (_, ask) -> runCatching { ask() } }.filterValues { it.exceptionOrNull() !is TwitchGqlException }

        assertEquals(NEVER_SAID, taken.keys)
    }

    /** Twitch answers "service error" to a query without a name sent with an account's token. */
    @Test
    fun everyQueryHasAName() {
        val unnamed = written().filter { NAMED.matchAt(it, 0) == null }

        assertEquals(emptyList<String>(), unnamed)
    }

    /** A query [queries] leaves out would have nothing here checked. */
    @Test
    fun everyQueryWrittenIsAskedHere() = runTest {
        alwaysAnswer("service_error.json")
        queries().values.forEach { ask -> val _ = runCatching { ask() } }

        val asked = generateSequence { server.takeRequest(0, TimeUnit.SECONDS) }.mapNotNull { SENT.find(it.body.readUtf8())?.groupValues?.get(1) }.toSet()

        val names = written().filter { it.startsWith("query") }.mapNotNull { NAMED.matchAt(it, 0)?.groupValues?.get(1) }
        assertEquals(emptyList<String>(), names - asked)
    }

    /** Every query and mutation in this module's code, by its text. */
    private fun written(): List<String> = File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }
        .flatMap { file -> WRITTEN.findAll(file.readText()).map { it.groupValues[1] } }.toList()
        .also { assertTrue("no query found in the code", it.isNotEmpty()) }

    private companion object {
        /** Asked behind a video that plays on: nothing on screen says that there is none. */
        val NEVER_SAID = setOf("a channel's recording", "a video's chapters", "a prediction", "where a video was left", "a video's chat")
        val WRITTEN = Regex("""= "((?:query|mutation)\b[^"]*)""")
        val NAMED = Regex("""(?:query|mutation) (\w+)""")
        val SENT = Regex(""""query":"query (\w+)""")
    }
}
