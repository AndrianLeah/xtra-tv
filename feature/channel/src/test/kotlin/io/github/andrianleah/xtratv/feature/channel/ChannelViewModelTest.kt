package io.github.andrianleah.xtratv.feature.channel

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.ChannelSource
import io.github.andrianleah.xtratv.core.twitch.ClipsSource
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.ScheduleSource
import io.github.andrianleah.xtratv.core.twitch.VideosSource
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
import java.io.IOException
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class ChannelViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val page = ChannelPage("1", "luna", "Luna", null, null, 182_000, "Cozy farming", live = null)
    private val video = Video("10", "Day 2", 3_600, "2026-12-11T10:00:00Z", 18_000, null, "luna", "Luna")
    private val clip = Clip("slug", "that jump", 30, 8_100, "kairo", null, null, "luna", "Luna")
    private val segment = ScheduleSegment(
        "s1", "Ranked grind", Instant.parse("2026-12-18T13:00:00Z"), Instant.parse("2026-12-18T20:00:00Z"), false, "League of Legends", null,
    )

    private class Positions(private val saved: Map<String, Long>) : ResumePositions {
        override suspend fun get(videoId: String) = saved[videoId]
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
    }

    /** Twitch's follow answers: [status], after [failures] questions that fail; and what was asked, in order. */
    private class Follows(var status: FollowStatus? = FollowStatus("1", own = false, followed = false), var failures: Int = 0) : FollowSource {
        val asked = mutableListOf<String>()
        override suspend fun followStatus(login: String): FollowStatus? {
            asked += "status $login"
            if (failures > 0) throw IOException("offline").also { failures-- }
            return status
        }
        override suspend fun follow(channelId: String): Boolean { asked += "follow $channelId"; return true }
        override suspend fun unfollow(channelId: String): Boolean { asked += "unfollow $channelId"; return true }
    }

    private fun viewModel(
        channel: ChannelSource = ChannelSource { page },
        videos: VideosSource = VideosSource { _, _, _, _ -> Page(listOf(video), null) },
        clips: ClipsSource = ClipsSource { _, _, _ -> Page(listOf(clip), null) },
        schedule: ScheduleSource = ScheduleSource { listOf(segment) },
        positions: ResumePositions = Positions(emptyMap()),
        follows: FollowSource = Follows(),
        settings: SettingsStore = MemorySettingsStore(),
        saved: SavedStateHandle = SavedStateHandle(mapOf("login" to "luna")),
    ) = ChannelViewModel(channel, videos, clips, schedule, follows, settings, positions, saved, PendingFollows(), CoroutineScope(SupervisorJob() + dispatcher))

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun clipsLoadOnFirstVisitAndFollowThePeriod() = runTest(dispatcher) {
        val asked = mutableListOf<Pair<String, ClipPeriod>>()
        val vm = viewModel(clips = ClipsSource { login, period, _ -> asked += login to period; Page(listOf(clip), null) })
        runCurrent()
        assertEquals(emptyList<Pair<String, ClipPeriod>>(), asked)

        vm.select(ChannelTab.Clips)
        runCurrent()
        assertEquals(listOf("luna" to ClipPeriod.LastWeek), asked)
        assertEquals(Paged.Ready(listOf(clip), More.End), vm.state.value.clips)

        vm.select(ChannelTab.Videos)
        vm.select(ChannelTab.Clips)
        vm.choosePeriod(ClipPeriod.LastMonth)
        runCurrent()
        assertEquals(listOf("luna" to ClipPeriod.LastWeek, "luna" to ClipPeriod.LastMonth), asked)
        assertEquals(ClipPeriod.LastMonth, vm.state.value.period)
    }

    /** Review Focus 5: a channel without past broadcasts is not an error, and its clips still load. */
    @Test
    fun emptyTabIsNotAnError() = runTest(dispatcher) {
        val vm = viewModel(videos = VideosSource { _, _, _, _ -> Page(emptyList(), null) })
        runCurrent()
        assertEquals(HeaderState.Ready(page), vm.state.value.header)
        assertEquals(Paged.Empty, vm.state.value.videos)

        vm.select(ChannelTab.Clips)
        runCurrent()
        assertEquals(Paged.Ready(listOf(clip), More.End), vm.state.value.clips)
    }

    @Test
    fun unknownChannelSaysSo() = runTest(dispatcher) {
        val vm = viewModel(channel = ChannelSource { null })
        runCurrent()
        assertEquals(HeaderState.Unknown, vm.state.value.header)
    }

    @Test
    fun unreachableChannelRetries() = runTest(dispatcher) {
        var calls = 0
        val vm = viewModel(channel = ChannelSource { calls++; if (calls == 1) throw IOException("offline") else page })
        runCurrent()
        assertEquals(HeaderState.Unreachable, vm.state.value.header)

        vm.retry()
        runCurrent()
        assertEquals(HeaderState.Ready(page), vm.state.value.header)
    }

    /** The purple bar under a video's preview: how much of it was watched, from the saved resume position. */
    @Test
    fun watchedShareComesFromTheResumePosition() = runTest(dispatcher) {
        val vm = viewModel(positions = Positions(mapOf("10" to 1_800_000L)))
        runCurrent()
        assertEquals(0.5f, vm.state.value.watched["10"]!!, 0.001f)
        assertTrue(vm.state.value.watched.size == 1)
    }

    @Test
    fun theFollowStateLoadsWithThePage() = runTest(dispatcher) {
        val follows = Follows()
        val vm = viewModel(follows = follows)
        assertEquals(FollowState.Hidden, vm.follow.value)
        runCurrent()
        assertEquals(listOf("status luna"), follows.asked)
        assertEquals(FollowState.Shown("1", followed = false), vm.follow.value)
    }

    @Test
    fun followAndUnfollowReachTheSource() = runTest(dispatcher) {
        val follows = Follows()
        val vm = viewModel(follows = follows)
        runCurrent()
        vm.follow()
        runCurrent()
        assertEquals(FollowState.Shown("1", followed = true), vm.follow.value)
        vm.unfollow()
        runCurrent()
        assertEquals(FollowState.Shown("1", followed = false), vm.follow.value)
        assertEquals(listOf("status luna", "follow 1", "unfollow 1"), follows.asked)
    }

    /** Channel page → Watch live → the heart in the player → Back: the page asks again, and Follow never hides meanwhile. */
    @Test
    fun theFollowStateIsAskedAgainOnReturn() = runTest(dispatcher) {
        val follows = Follows()
        val vm = viewModel(follows = follows)
        runCurrent()
        follows.status = FollowStatus("1", own = false, followed = true)
        vm.refreshFollow()
        assertEquals(FollowState.Shown("1", followed = false), vm.follow.value)
        runCurrent()
        assertEquals(listOf("status luna", "status luna"), follows.asked)
        assertEquals(FollowState.Shown("1", followed = true), vm.follow.value)
    }

    /** The status did not load with the page: the header's "Try again" asks for it too, and Follow shows. */
    @Test
    fun tryAgainAsksTheFollowStateToo() = runTest(dispatcher) {
        var calls = 0
        val follows = Follows(failures = 1)
        val vm = viewModel(channel = ChannelSource { calls++; if (calls == 1) throw IOException("offline") else page }, follows = follows)
        runCurrent()
        assertEquals(FollowState.Hidden, vm.follow.value)

        vm.retry()
        runCurrent()
        assertEquals(HeaderState.Ready(page), vm.state.value.header)
        assertEquals(FollowState.Shown("1", followed = false), vm.follow.value)
    }

    private fun video(id: String) = video.copy(id = id)

    @Test
    fun moreAppendsVideos() = runTest(dispatcher) {
        val cursors = mutableListOf<String?>()
        val vm = viewModel(videos = VideosSource { _, _, _, cursor ->
            cursors += cursor
            if (cursor == null) Page(listOf(video("1"), video("2")), "c2") else Page(listOf(video("2"), video("3")), null)
        })
        runCurrent()
        assertEquals(Paged.Ready(listOf(video("1"), video("2")), More.Idle), vm.state.value.videos)

        vm.more()
        runCurrent()
        assertEquals(listOf(null, "c2"), cursors)
        assertEquals(Paged.Ready(listOf(video("1"), video("2"), video("3")), More.End), vm.state.value.videos)
    }

    /** The clips shown are those of the period chosen last: a next page asks in it, and a new period starts over. */
    @Test
    fun aNewPeriodStartsClipsOver() = runTest(dispatcher) {
        val asked = mutableListOf<Pair<ClipPeriod, String?>>()
        val vm = viewModel(clips = ClipsSource { _, period, cursor ->
            asked += period to cursor
            Page(listOf(clip.copy(slug = "$period-${cursor ?: 1}")), "next")
        })
        vm.select(ChannelTab.Clips)
        runCurrent()
        vm.more()
        runCurrent()
        vm.choosePeriod(ClipPeriod.LastMonth)
        runCurrent()
        assertEquals(listOf(ClipPeriod.LastWeek to null, ClipPeriod.LastWeek to "next", ClipPeriod.LastMonth to null), asked)
        assertEquals(listOf("LastMonth-1"), (vm.state.value.clips as Paged.Ready).items.map { it.slug })
    }

    @Test
    fun aFailedNextPageKeepsTheVideos() = runTest(dispatcher) {
        var fail = true
        val vm = viewModel(videos = VideosSource { _, _, _, cursor ->
            if (cursor == null) Page(listOf(video("1")), "c2") else if (fail) throw IOException("offline") else Page(listOf(video("2")), null)
        })
        runCurrent()
        vm.more()
        runCurrent()
        assertEquals(Paged.Ready(listOf(video("1")), More.Failed), vm.state.value.videos)

        fail = false
        vm.retryMore()
        runCurrent()
        assertEquals(Paged.Ready(listOf(video("1"), video("2")), More.End), vm.state.value.videos)
    }

    /** Try again under a failed next page asks that list only, not the header or Follow. */
    @Test
    fun retryingTheNextPageDoesNotAskTheHeaderAgain() = runTest(dispatcher) {
        var headers = 0
        var fail = true
        val vm = viewModel(
            channel = ChannelSource { headers++; page },
            videos = VideosSource { _, _, _, cursor -> if (cursor == null) Page(listOf(video("1")), "c2") else if (fail) throw IOException("x") else Page(listOf(video("2")), null) },
        )
        runCurrent()
        vm.more()
        runCurrent()
        fail = false
        vm.retryMore()
        runCurrent()
        assertEquals(1, headers)
    }

    /** The bars of videos a next page brings are asked too. */
    @Test
    fun nextPageVideosGetTheirWatchedShare() = runTest(dispatcher) {
        val vm = viewModel(
            videos = VideosSource { _, _, _, cursor -> if (cursor == null) Page(listOf(video("1")), "c2") else Page(listOf(video("2")), null) },
            positions = Positions(mapOf("2" to 1_800_000L)),
        )
        runCurrent()
        vm.more()
        runCurrent()
        assertEquals(0.5f, vm.state.value.watched["2"]!!, 0.001f)
    }

    @Test
    fun videosAskTheChosenTypeAndOrder() = runTest(dispatcher) {
        val asked = mutableListOf<Triple<VideoType, VideoOrder, String?>>()
        val settings = MemorySettingsStore()
        val vm = viewModel(videos = VideosSource { _, type, order, cursor -> asked += Triple(type, order, cursor); Page(listOf(video), null) }, settings = settings)
        runCurrent()
        assertEquals(listOf(Triple(VideoType.Archive, VideoOrder.Newest, null)), asked)

        vm.chooseVideoType(VideoType.Highlight)
        runCurrent()
        vm.chooseVideoOrder(VideoOrder.MostViewed)
        runCurrent()
        assertEquals(VideoType.Highlight, vm.state.value.videoType)
        assertEquals(VideoOrder.MostViewed, vm.state.value.videoOrder)
        assertEquals(VideoType.Highlight, settings.flow(ChannelVideoTypeSetting).first())
        assertEquals(VideoOrder.MostViewed, settings.flow(ChannelVideoOrderSetting).first())
        assertEquals(
            listOf(
                Triple(VideoType.Archive, VideoOrder.Newest, null),
                Triple(VideoType.Highlight, VideoOrder.Newest, null),
                Triple(VideoType.Highlight, VideoOrder.MostViewed, null),
            ),
            asked,
        )
    }

    /** A page on its way for the old type never lands over the new type's videos. */
    @Test
    fun aNewTypeStartsTheVideosOver() = runTest(dispatcher) {
        val old = CompletableDeferred<Page<Video>>()
        val vm = viewModel(videos = VideosSource { _, type, _, _ ->
            if (type == VideoType.Archive) old.await() else Page(listOf(video("upload")), null)
        })
        runCurrent()
        vm.chooseVideoType(VideoType.Upload)
        runCurrent()
        old.complete(Page(listOf(video("archive")), null))
        runCurrent()
        assertEquals(listOf("upload"), (vm.state.value.videos as Paged.Ready).items.map { it.id })
    }

    @Test
    fun theChoicesAreRememberedForEveryChannel() = runTest(dispatcher) {
        val settings = MemorySettingsStore()
        val first = viewModel(settings = settings)
        runCurrent()
        first.chooseVideoType(VideoType.Upload)
        first.chooseVideoOrder(VideoOrder.MostViewed)
        first.choosePeriod(ClipPeriod.AllTime)
        runCurrent()

        val asked = mutableListOf<VideoType>()
        val second = viewModel(videos = VideosSource { _, type, _, _ -> asked += type; Page(listOf(video), null) }, settings = settings)
        runCurrent()
        assertEquals(listOf(VideoType.Upload), asked)
        assertEquals(VideoOrder.MostViewed, second.state.value.videoOrder)
        assertEquals(ClipPeriod.AllTime, second.state.value.period)
    }

    @Test
    fun clipsAskTheLast24Hours() = runTest(dispatcher) {
        val asked = mutableListOf<ClipPeriod>()
        val vm = viewModel(clips = ClipsSource { _, period, _ -> asked += period; Page(listOf(clip), null) })
        vm.select(ChannelTab.Clips)
        runCurrent()
        vm.choosePeriod(ClipPeriod.LastDay)
        runCurrent()
        assertEquals(listOf(ClipPeriod.LastWeek, ClipPeriod.LastDay), asked)
    }

    @Test
    fun clipsLoadOnlyOnceTheirTabShows() = runTest(dispatcher) {
        val asked = mutableListOf<ClipPeriod>()
        val vm = viewModel(clips = ClipsSource { _, period, _ -> asked += period; Page(listOf(clip), null) })
        runCurrent()
        vm.choosePeriod(ClipPeriod.LastDay)
        runCurrent()
        assertEquals(emptyList<ClipPeriod>(), asked)

        vm.select(ChannelTab.Clips)
        runCurrent()
        assertEquals(listOf(ClipPeriod.LastDay), asked)
    }

    @Test
    fun theScheduleLoadsOnceItsTabShows() = runTest(dispatcher) {
        val asked = mutableListOf<String>()
        val vm = viewModel(schedule = ScheduleSource { login -> asked += login; listOf(segment) })
        runCurrent()
        assertEquals(emptyList<String>(), asked)
        assertEquals(Paged.Loading, vm.state.value.schedule)

        vm.select(ChannelTab.Schedule)
        runCurrent()
        assertEquals(listOf("luna"), asked)
        assertEquals(Paged.Ready(listOf(segment), More.End), vm.state.value.schedule)

        vm.select(ChannelTab.Videos)
        vm.select(ChannelTab.Schedule)
        runCurrent()
        assertEquals(listOf("luna"), asked)
    }

    @Test
    fun anEmptyScheduleIsEmpty() = runTest(dispatcher) {
        val vm = viewModel(schedule = ScheduleSource { emptyList() })
        vm.select(ChannelTab.Schedule)
        runCurrent()
        assertEquals(Paged.Empty, vm.state.value.schedule)
    }

    /** The list is keyed by the segment's id: one Twitch answers twice shows once, as it came first. */
    @Test
    fun repeatedScheduleSegmentsShowOnce() = runTest(dispatcher) {
        val b = segment.copy(id = "s2", title = "Just Chatting")
        val vm = viewModel(schedule = ScheduleSource { listOf(segment, b, segment.copy(title = "again")) })
        vm.select(ChannelTab.Schedule)
        runCurrent()
        assertEquals(Paged.Ready(listOf(segment, b), More.End), vm.state.value.schedule)
    }

    /** Try again asks for the schedule again when it failed, and only then. */
    @Test
    fun scheduleRetryAfterAFailureLoadsIt() = runTest(dispatcher) {
        var calls = 0
        val vm = viewModel(schedule = ScheduleSource { calls++; if (calls == 1) throw IOException("offline") else listOf(segment) })
        vm.select(ChannelTab.Schedule)
        runCurrent()
        assertEquals(Paged.Unreachable, vm.state.value.schedule)

        vm.retry()
        runCurrent()
        assertEquals(Paged.Ready(listOf(segment), More.End), vm.state.value.schedule)
        vm.retry()
        runCurrent()
        assertEquals(2, calls)
    }

    /** A card's first frame has its bar: no state shows the videos Ready before their shares are in it. */
    @Test
    fun theFirstReadyStateAlreadyCarriesTheWatchedShares() = runTest(dispatcher) {
        val vm = viewModel(positions = Positions(mapOf("10" to 1_800_000L)))
        val seen = mutableListOf<ChannelState>()
        backgroundScope.launch(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)) { vm.state.toList(seen) }
        runCurrent()
        val ready = seen.filter { it.videos is Paged.Ready }
        assertTrue(ready.isNotEmpty())
        assertTrue("a Ready state without its shares: ${ready.map { it.watched }}", ready.all { it.watched["10"] == 0.5f })
    }

    /** The shares are a nicety: slow ones never hold the list back for more than a quarter of a second, and land when they come. */
    @Test
    fun slowWatchedSharesDoNotHoldTheListBack() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val slow = object : ResumePositions {
            override suspend fun get(videoId: String): Long? { gate.await(); return 1_800_000L }
            override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
        }
        val vm = viewModel(positions = slow)
        advanceTimeBy(300)
        runCurrent()
        assertTrue(vm.state.value.videos is Paged.Ready)
        assertEquals(emptyMap<String, Float>(), vm.state.value.watched)
        gate.complete(Unit)
        runCurrent()
        assertEquals(0.5f, vm.state.value.watched["10"]!!, 0.001f)
    }

    /** Android closed the app behind a clip: the page comes back on Clips, with its list. */
    @Test
    fun aSavedTabLoadsItsList() = runTest(dispatcher) {
        val saved = SavedStateHandle(mapOf("login" to "luna"))
        viewModel(saved = saved).select(ChannelTab.Clips)

        val back = viewModel(saved = saved)
        assertEquals(ChannelTab.Clips, back.state.value.tab)
        runCurrent()
        assertEquals(Paged.Ready(listOf(clip), More.End), back.state.value.clips)
    }

    /** The stream may have ended while the page was behind the player: the header is asked again, and what shows stays until the answer. */
    @Test
    fun theHeaderIsAskedAgainOnReturn() = runTest(dispatcher) {
        val live = page.copy(live = LiveStream("1", "luna", "Luna", null, "title", "Stardew Valley", 4_200, null, null))
        val answers = ArrayDeque(listOf(CompletableDeferred(live), CompletableDeferred<ChannelPage>()))
        val second = answers.last()
        var asked = 0
        val vm = viewModel(channel = ChannelSource { asked++; answers.removeFirst().await() })
        vm.refreshHeader() // the page's first start, while its first question is on its way
        runCurrent()
        assertEquals(1, asked)
        assertEquals(HeaderState.Ready(live), vm.state.value.header)

        vm.refreshHeader()
        runCurrent()
        assertEquals(2, asked)
        assertEquals(HeaderState.Ready(live), vm.state.value.header)
        second.complete(page)
        runCurrent()
        assertEquals(HeaderState.Ready(page), vm.state.value.header)
    }

    @Test
    fun aFailedHeaderRefreshKeepsThePage() = runTest(dispatcher) {
        var answer: () -> ChannelPage? = { page }
        val vm = viewModel(channel = ChannelSource { answer() })
        runCurrent()

        answer = { throw IOException("offline") }
        vm.refreshHeader()
        runCurrent()
        assertEquals(HeaderState.Ready(page), vm.state.value.header)

        answer = { null }
        vm.refreshHeader()
        runCurrent()
        assertEquals(HeaderState.Ready(page), vm.state.value.header)
    }
}
