package io.github.andrianleah.xtratv.feature.category

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.CategoryInfo
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.settings.StreamLanguagesSetting
import io.github.andrianleah.xtratv.core.twitch.CategoryFollowSource
import io.github.andrianleah.xtratv.core.twitch.CategorySource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.LIVE_LIST_AGE_MS
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val chess = CategoryInfo("Chess", "Chess", "https://box/chess.jpg", 18_100, 1_200)

    private fun stream(login: String) = LiveStream(login, login, login, null, "title", "Chess", 10, null, null)
    private fun video(id: String) = Video(id, "title $id", 3_600, null, 9_100, null, "rookplays", "rookplays")
    private fun clip(slug: String) = Clip(slug, "title $slug", 30, 41_000, null, null, null, "rookplays", "rookplays")

    /**
     * Twitch's answers for the category "Chess", one line per request in [asked]: `live <order> <languages> <cursor>`,
     * `videos <type> <order> <languages> <cursor>`, `clips <period> <languages> <cursor>`. Only the name "Chess" is asked.
     */
    private inner class FakeCategories(
        private val live: (String?) -> Page<LiveStream> = { Page(listOf(stream("a")), null) },
        private val videos: (String?) -> Page<Video> = { Page(listOf(video("1")), null) },
        private val clips: (String?) -> Page<Clip> = { Page(listOf(clip("s1")), null) },
    ) : CategorySource {
        val asked = mutableListOf<String>()
        private fun Set<StreamLanguage>.text() = sorted().joinToString(",", "[", "]")

        override suspend fun info(name: String): CategoryInfo? {
            assertEquals("Chess", name)
            asked += "info"
            return chess
        }

        override suspend fun streams(name: String, order: StreamOrder, languages: Set<StreamLanguage>, cursor: String?): Page<LiveStream> {
            assertEquals("Chess", name)
            asked += "live $order ${languages.text()} $cursor"
            return live(cursor)
        }

        override suspend fun videos(name: String, type: VideoType, order: VideoOrder, languages: Set<StreamLanguage>, cursor: String?): Page<Video> {
            assertEquals("Chess", name)
            asked += "videos $type $order ${languages.text()} $cursor"
            return videos(cursor)
        }

        override suspend fun clips(name: String, period: ClipPeriod, languages: Set<StreamLanguage>, cursor: String?): Page<Clip> {
            assertEquals("Chess", name)
            asked += "clips $period ${languages.text()} $cursor"
            return clips(cursor)
        }

        /** The requests for the lists, without the header's. */
        val lists: List<String> get() = asked.filter { it != "info" }
    }

    /** Following the category: [status] null when nobody is signed in. A fake: nothing here ever reaches Twitch. */
    private class FakeFollows(var status: FollowStatus? = FollowStatus("game-1", own = false, followed = false)) : CategoryFollowSource {
        val asked = mutableListOf<String>()
        override suspend fun followStatus(login: String): FollowStatus? = status.also { asked += "status $login" }
        override suspend fun follow(channelId: String): Boolean { asked += "follow $channelId"; return true }
        override suspend fun unfollow(channelId: String): Boolean { asked += "unfollow $channelId"; return true }
    }

    /** Where each video was left, in ms; [saved] can change while the page is away. */
    private class Positions(var saved: Map<String, Long> = emptyMap()) : ResumePositions {
        override suspend fun get(videoId: String) = saved[videoId]
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
    }

    private fun viewModel(
        categories: CategorySource = FakeCategories(),
        follows: CategoryFollowSource = FakeFollows(),
        settings: SettingsStore = MemorySettingsStore(),
        positions: ResumePositions = Positions(),
        clock: Clock = Clock.systemUTC(),
    ) = CategoryViewModel(SavedStateHandle(mapOf("name" to "Chess", "displayName" to "Chess")), categories, follows, settings, positions, PendingFollows(), CoroutineScope(SupervisorJob() + dispatcher), clock)

    /** The wall clock, moved by hand. */
    private class HandClock(var ms: Long = 0) : Clock() {
        override fun millis() = ms
        override fun instant(): Instant = Instant.ofEpochMilli(ms)
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
    }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    /** The page opens with the route's name as its title; the header (box art, viewers, channels) comes from Twitch. */
    @Test
    fun theHeaderLoads() = runTest(dispatcher) {
        val categories = FakeCategories()
        val vm = viewModel(categories)
        assertEquals("Chess", vm.title)
        assertEquals(null, vm.state.value.info)
        runCurrent()

        assertEquals(chess, vm.state.value.info)
        assertEquals(1, categories.asked.count { it == "info" })
    }

    /** Live loads at once, in the order chosen last time; Videos and Clips wait for their tabs. */
    @Test
    fun liveAsksTheRememberedChoices() = runTest(dispatcher) {
        val settings = MemorySettingsStore().apply {
            set(CategoryOrderSetting, StreamOrder.RecentlyStarted)
            set(CategoryVideoTypeSetting, VideoType.Upload)
            set(CategoryVideoOrderSetting, VideoOrder.MostViewed)
            set(CategoryClipPeriodSetting, ClipPeriod.AllTime)
        }
        val categories = FakeCategories()
        val vm = viewModel(categories, settings = settings)
        runCurrent()

        assertEquals(listOf("live RecentlyStarted [] null"), categories.lists)
        val state = vm.state.value
        assertEquals(CategoryTab.Live, state.tab)
        assertEquals(Paged.Ready(listOf(stream("a")), More.End), state.live)
        assertEquals(StreamOrder.RecentlyStarted, state.order)
        assertEquals(VideoType.Upload, state.videoType)
        assertEquals(VideoOrder.MostViewed, state.videoOrder)
        assertEquals(ClipPeriod.AllTime, state.period)
    }

    @Test
    fun theDefaultsAreMostViewersPastBroadcastsNewestFirstAndLastWeek() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        val state = vm.state.value
        assertEquals(StreamOrder.MostViewers, state.order)
        assertEquals(VideoType.Archive, state.videoType)
        assertEquals(VideoOrder.Newest, state.videoOrder)
        assertEquals(ClipPeriod.LastWeek, state.period)
        assertEquals(emptySet<StreamLanguage>(), state.languages)
    }

    /** Nobody live in the category: the list is empty, not a failure (the search page's test, moved). */
    @Test
    fun nobodyLiveIsEmpty() = runTest(dispatcher) {
        val vm = viewModel(FakeCategories(live = { Page(emptyList(), null) }))
        runCurrent()
        assertEquals(Paged.Empty, vm.state.value.live)
    }

    /** The languages are Browse's, one setting for every list: chosen there before the page opens, they are the page's too. */
    @Test
    fun theLanguagesAreBrowses() = runTest(dispatcher) {
        val settings = MemorySettingsStore().apply { set(StreamLanguagesSetting, setOf(StreamLanguage.IT)) }
        val categories = FakeCategories()
        val vm = viewModel(categories, settings = settings)
        runCurrent()

        assertEquals(setOf(StreamLanguage.IT), vm.state.value.languages)
        vm.select(CategoryTab.Videos)
        runCurrent()
        vm.select(CategoryTab.Clips)
        runCurrent()
        assertEquals(listOf("live MostViewers [IT] null", "videos Archive Newest [IT] null", "clips LastWeek [IT] null"), categories.lists)

        // A language picked here is every list's: Browse's too, and all three of the page's ask again.
        vm.pickLanguage(StreamLanguage.DE)
        runCurrent()
        assertEquals(setOf(StreamLanguage.DE, StreamLanguage.IT), settings.flow(StreamLanguagesSetting).first())
        assertEquals(
            setOf("live MostViewers [DE,IT] null", "videos Archive Newest [DE,IT] null", "clips LastWeek [DE,IT] null"),
            categories.lists.drop(3).toSet(),
        )
        assertEquals(6, categories.lists.size)

        vm.pickLanguage(null)
        runCurrent()
        assertEquals(emptySet<StreamLanguage>(), vm.state.value.languages)
        assertEquals("live MostViewers [] null", categories.lists.drop(6).first { it.startsWith("live") })
    }

    @Test
    fun videosLoadWhenTheirTabShows() = runTest(dispatcher) {
        val categories = FakeCategories()
        val vm = viewModel(categories)
        runCurrent()
        assertEquals(Paged.Loading, vm.state.value.videos)
        assertEquals(Paged.Loading, vm.state.value.clips)

        vm.select(CategoryTab.Videos)
        runCurrent()
        assertEquals(CategoryTab.Videos, vm.state.value.tab)
        assertEquals(Paged.Ready(listOf(video("1")), More.End), vm.state.value.videos)

        // Back and forth asks nothing more: each list loads the first time its tab shows.
        vm.select(CategoryTab.Live)
        vm.select(CategoryTab.Videos)
        runCurrent()
        assertEquals(listOf("live MostViewers [] null", "videos Archive Newest [] null"), categories.lists)

        vm.select(CategoryTab.Clips)
        runCurrent()
        assertEquals(Paged.Ready(listOf(clip("s1")), More.End), vm.state.value.clips)
        assertEquals("clips LastWeek [] null", categories.lists.last())
    }

    /** Opened on Videos again (the tab saved with the page), the videos load at once with Live. */
    @Test
    fun aSavedTabLoadsItsList() = runTest(dispatcher) {
        val categories = FakeCategories()
        val vm = CategoryViewModel(
            SavedStateHandle(mapOf("name" to "Chess", "displayName" to "Chess", "tab" to "Videos")), categories, FakeFollows(), MemorySettingsStore(), Positions(), PendingFollows(), CoroutineScope(SupervisorJob() + dispatcher), Clock.systemUTC(),
        )
        runCurrent()
        assertEquals(CategoryTab.Videos, vm.state.value.tab)
        assertEquals(setOf("live MostViewers [] null", "videos Archive Newest [] null"), categories.lists.toSet())
    }

    @Test
    fun aTypeReloadsVideos() = runTest(dispatcher) {
        val settings = MemorySettingsStore()
        val categories = FakeCategories()
        val vm = viewModel(categories, settings = settings)
        runCurrent()
        vm.select(CategoryTab.Videos)
        runCurrent()

        vm.chooseVideoType(VideoType.Highlight)
        runCurrent()
        assertEquals(VideoType.Highlight, vm.state.value.videoType)
        assertEquals(VideoType.Highlight, settings.flow(CategoryVideoTypeSetting).first())

        vm.chooseVideoOrder(VideoOrder.MostViewed)
        runCurrent()
        assertEquals(VideoOrder.MostViewed, vm.state.value.videoOrder)
        assertEquals(VideoOrder.MostViewed, settings.flow(CategoryVideoOrderSetting).first())

        assertEquals(
            listOf("live MostViewers [] null", "videos Archive Newest [] null", "videos Highlight Newest [] null", "videos Highlight MostViewed [] null"),
            categories.lists,
        )
    }

    @Test
    fun anOrderReloadsLive() = runTest(dispatcher) {
        val settings = MemorySettingsStore()
        val categories = FakeCategories()
        val vm = viewModel(categories, settings = settings)
        runCurrent()

        vm.chooseOrder(StreamOrder.Recommended)
        runCurrent()

        assertEquals(StreamOrder.Recommended, vm.state.value.order)
        assertEquals(StreamOrder.Recommended, settings.flow(CategoryOrderSetting).first())
        assertEquals(listOf("live MostViewers [] null", "live Recommended [] null"), categories.lists)
    }

    @Test
    fun aPeriodReloadsClips() = runTest(dispatcher) {
        val settings = MemorySettingsStore()
        val categories = FakeCategories()
        val vm = viewModel(categories, settings = settings)
        runCurrent()
        vm.select(CategoryTab.Clips)
        runCurrent()

        vm.choosePeriod(ClipPeriod.LastDay)
        runCurrent()

        assertEquals(ClipPeriod.LastDay, vm.state.value.period)
        assertEquals(ClipPeriod.LastDay, settings.flow(CategoryClipPeriodSetting).first())
        assertEquals(listOf("live MostViewers [] null", "clips LastWeek [] null", "clips LastDay [] null"), categories.lists)
    }

    /** The next page is the shown tab's, after its last cursor; a repeat Twitch sends shows once. */
    @Test
    fun moreAppendsTheShownTab() = runTest(dispatcher) {
        val categories = FakeCategories(
            live = { cursor -> if (cursor == null) Page(listOf(stream("a"), stream("b")), "l1") else Page(listOf(stream("b"), stream("c")), null) },
            videos = { cursor -> if (cursor == null) Page(listOf(video("1")), "v1") else Page(listOf(video("2")), null) },
        )
        val vm = viewModel(categories)
        runCurrent()
        assertEquals(Paged.Ready(listOf(stream("a"), stream("b")), More.Idle), vm.state.value.live)

        vm.more()
        runCurrent()
        assertEquals(Paged.Ready(listOf(stream("a"), stream("b"), stream("c")), More.End), vm.state.value.live)

        vm.select(CategoryTab.Videos)
        runCurrent()
        vm.more()
        runCurrent()
        assertEquals(Paged.Ready(listOf(video("1"), video("2")), More.End), vm.state.value.videos)
        assertEquals(
            listOf("live MostViewers [] l1", "videos Archive Newest [] null", "videos Archive Newest [] v1"),
            categories.lists.drop(1),
        )
    }

    /**
     * The bar under a video's preview, as on the channel page: how much of it was watched, from where it was left, for
     * every page that lands; back on the page, as it is now.
     */
    @Test
    fun videosKnowHowMuchWasWatched() = runTest(dispatcher) {
        // Each video is an hour long: 30 minutes is half of it.
        val positions = Positions(mapOf("1" to 1_800_000L, "2" to 900_000L))
        val categories = FakeCategories(videos = { cursor -> if (cursor == null) Page(listOf(video("1"), video("3")), "v1") else Page(listOf(video("2")), null) })
        val vm = viewModel(categories, positions = positions)
        runCurrent()
        assertEquals(emptyMap<String, Float>(), vm.state.value.watched)

        vm.select(CategoryTab.Videos)
        runCurrent()
        assertEquals(mapOf("1" to 0.5f), vm.state.value.watched)

        vm.more()
        runCurrent()
        assertEquals(mapOf("1" to 0.5f, "2" to 0.25f), vm.state.value.watched)

        // Watched further meanwhile: back on the page, the bar has moved.
        positions.saved = mapOf("1" to 3_600_000L, "2" to 900_000L)
        vm.refreshWatched()
        runCurrent()
        assertEquals(mapOf("1" to 1f, "2" to 0.25f), vm.state.value.watched)
    }

    /** Try again is the shown tab's: its first page, or its next one. */
    @Test
    fun retryAsksTheShownTabAgain() = runTest(dispatcher) {
        var fail = true
        val categories = FakeCategories(videos = { if (fail) throw java.io.IOException("offline") else Page(listOf(video("1")), null) })
        val vm = viewModel(categories)
        runCurrent()
        vm.select(CategoryTab.Videos)
        runCurrent()
        assertEquals(Paged.Unreachable, vm.state.value.videos)

        fail = false
        vm.retry()
        runCurrent()
        assertEquals(Paged.Ready(listOf(video("1")), More.End), vm.state.value.videos)
        assertEquals(1, categories.lists.count { it.startsWith("live") })
    }

    /** Nobody signed in: no Follow, as on a channel's page. */
    @Test
    fun followIsHiddenWhenSignedOut() = runTest(dispatcher) {
        val follows = FakeFollows(status = null)
        val vm = viewModel(follows = follows)
        runCurrent()
        assertEquals(FollowState.Hidden, vm.follow.value)
        assertEquals(listOf("status Chess"), follows.asked)
    }

    /** Follow and Unfollow go to Twitch with the game's id; the state is asked by the category's name. */
    @Test
    fun followThenUnfollow() = runTest(dispatcher) {
        val follows = FakeFollows()
        val vm = viewModel(follows = follows)
        assertEquals(FollowState.Hidden, vm.follow.value)
        runCurrent()
        assertEquals(FollowState.Shown("game-1", followed = false), vm.follow.value)

        vm.follow()
        runCurrent()
        assertEquals(FollowState.Shown("game-1", followed = true), vm.follow.value)

        vm.unfollow()
        runCurrent()
        assertEquals(FollowState.Shown("game-1", followed = false), vm.follow.value)

        // Back on the page, Twitch is asked again: the follow may have changed elsewhere.
        follows.status = FollowStatus("game-1", own = false, followed = true)
        vm.refreshFollow()
        runCurrent()
        assertEquals(FollowState.Shown("game-1", followed = true), vm.follow.value)
        assertEquals(listOf("status Chess", "follow game-1", "unfollow game-1", "status Chess"), follows.asked)
    }

    /** Try again under a list asks only that list's next page: not the header, not Follow, not the other tabs. */
    @Test
    fun tryAgainUnderTheListAsksOnlyTheNextPage() = runTest(dispatcher) {
        var failSecond = true
        val categories = object : CategorySource by FakeCategories(live = { cursor ->
            if (cursor == null) Page(listOf(stream("a")), "c1") else if (failSecond) throw java.io.IOException("offline") else Page(listOf(stream("b")), null)
        }) {
            var infoAsked = 0
            override suspend fun info(name: String): CategoryInfo? { infoAsked++; throw java.io.IOException("offline") }
        }
        val follows = FakeFollows()
        val vm = viewModel(categories, follows)
        runCurrent()
        vm.more()
        runCurrent()
        assertEquals(More.Failed, (vm.state.value.live as Paged.Ready).more)
        assertEquals(1, categories.infoAsked)
        assertEquals(1, follows.asked.size)

        failSecond = false
        vm.retryMore()
        runCurrent()
        assertEquals(listOf("a", "b"), (vm.state.value.live as Paged.Ready).items.map { it.login })
        assertEquals(1, categories.infoAsked)
        assertEquals(1, follows.asked.size)
    }

    /** A header that failed alone (the list loaded) asks again when the page starts again; a header that loaded does not. */
    @Test
    fun aFailedHeaderLoadsOnStart() = runTest(dispatcher) {
        var fail = true
        val base = FakeCategories()
        val categories = object : CategorySource by base {
            override suspend fun info(name: String): CategoryInfo? { base.asked += "info"; if (fail) throw java.io.IOException("offline") else return chess }
        }
        val vm = viewModel(categories)
        runCurrent()
        assertEquals(null, vm.state.value.info)

        fail = false
        vm.start()
        runCurrent()
        assertEquals(chess, vm.state.value.info)
        assertEquals(2, base.asked.count { it == "info" })

        vm.start()
        runCurrent()
        assertEquals(2, base.asked.count { it == "info" })
    }

    /** A card's first frame has its bar: no state shows the videos Ready before their shares are in it. */
    @Test
    fun theFirstReadyStateAlreadyCarriesTheWatchedShares() = runTest(dispatcher) {
        val categories = FakeCategories(videos = { Page(listOf(video("1")), null) })
        val vm = viewModel(categories, positions = Positions(mapOf("1" to 1_800_000L)))
        val seen = mutableListOf<CategoryState>()
        backgroundScope.launch(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)) { vm.state.toList(seen) }
        runCurrent()
        vm.select(CategoryTab.Videos)
        runCurrent()
        val ready = seen.filter { it.videos is Paged.Ready }
        assertTrue(ready.isNotEmpty())
        assertTrue("a Ready state without its shares: ${ready.map { it.watched }}", ready.all { it.watched["1"] == 0.5f })
    }

    /** The shares are a nicety: slow ones never hold the list back for more than a quarter of a second, and land when they come. */
    @Test
    fun slowWatchedSharesDoNotHoldTheListBack() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val slow = object : ResumePositions {
            override suspend fun get(videoId: String): Long? { gate.await(); return 1_800_000L }
            override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
        }
        val vm = viewModel(FakeCategories(videos = { Page(listOf(video("1")), null) }), positions = slow)
        vm.select(CategoryTab.Videos)
        advanceTimeBy(300)
        runCurrent()
        assertTrue(vm.state.value.videos is Paged.Ready)
        assertEquals(emptyMap<String, Float>(), vm.state.value.watched)
        gate.complete(Unit)
        runCurrent()
        assertEquals(0.5f, vm.state.value.watched["1"]!!, 0.001f)
    }

    /** Back on the page after a stream: Live a few minutes old is asked again, quietly, in the same choices. */
    @Test
    fun anOldLiveListIsAskedAgainOnStart() = runTest(dispatcher) {
        val clock = HandClock()
        var now = "a"
        val categories = FakeCategories(live = { Page(listOf(stream(now)), null) })
        val vm = viewModel(categories, clock = clock)
        vm.start()
        runCurrent()
        now = "b"
        clock.ms = LIVE_LIST_AGE_MS
        vm.start()
        runCurrent()
        assertEquals(Paged.Ready(listOf(stream("a")), More.End), vm.state.value.live)

        clock.ms = LIVE_LIST_AGE_MS + 1
        vm.start()
        runCurrent()
        assertEquals(listOf("live MostViewers [] null", "live MostViewers [] null"), categories.asked.filter { it.startsWith("live") })
        assertEquals(Paged.Ready(listOf(stream("b")), More.End), vm.state.value.live)
    }
}
