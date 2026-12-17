package io.github.andrianleah.xtratv.feature.channel

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.twitch.ChannelSource
import io.github.andrianleah.xtratv.core.twitch.ClipsSource
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.VideosSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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

@OptIn(ExperimentalCoroutinesApi::class)
class ChannelViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val page = ChannelPage("1", "luna", "Luna", null, null, 182_000, "Cozy farming", live = null)
    private val video = Video("10", "Day 2", 3_600, "2026-12-11T10:00:00Z", 18_000, null, "luna", "Luna")
    private val clip = Clip("slug", "that jump", 30, 8_100, "kairo", null, null, "luna", "Luna")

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
        videos: VideosSource = VideosSource { _, _ -> Page(listOf(video), null) },
        clips: ClipsSource = ClipsSource { _, _, _ -> Page(listOf(clip), null) },
        positions: ResumePositions = Positions(emptyMap()),
        follows: FollowSource = Follows(),
    ) = ChannelViewModel(channel, videos, clips, follows, positions, SavedStateHandle(mapOf("login" to "luna")))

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
        assertEquals(ListState.Ready(listOf(clip)), vm.state.value.clips)

        vm.select(ChannelTab.Videos)
        vm.select(ChannelTab.Clips)
        vm.selectPeriod(ClipPeriod.LastMonth)
        runCurrent()
        assertEquals(listOf("luna" to ClipPeriod.LastWeek, "luna" to ClipPeriod.LastMonth), asked)
        assertEquals(ClipPeriod.LastMonth, vm.state.value.period)
    }

    /** Review Focus 5: a channel without past broadcasts is not an error, and its clips still load. */
    @Test
    fun emptyTabIsNotAnError() = runTest(dispatcher) {
        val vm = viewModel(videos = VideosSource { _, _ -> Page(emptyList(), null) })
        runCurrent()
        assertEquals(HeaderState.Ready(page), vm.state.value.header)
        assertEquals(ListState.Empty, vm.state.value.videos)

        vm.select(ChannelTab.Clips)
        runCurrent()
        assertEquals(ListState.Ready(listOf(clip)), vm.state.value.clips)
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
}
