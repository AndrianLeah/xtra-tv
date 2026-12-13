package io.github.andrianleah.xtratv.feature.channel

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.twitch.ChannelSource
import io.github.andrianleah.xtratv.core.twitch.ClipsSource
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

    private fun viewModel(
        channel: ChannelSource = ChannelSource { page },
        videos: VideosSource = VideosSource { listOf(video) },
        clips: ClipsSource = ClipsSource { _, _ -> listOf(clip) },
        positions: ResumePositions = Positions(emptyMap()),
    ) = ChannelViewModel(channel, videos, clips, positions, SavedStateHandle(mapOf("login" to "luna")))

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun clipsLoadOnFirstVisitAndFollowThePeriod() = runTest(dispatcher) {
        val asked = mutableListOf<Pair<String, ClipPeriod>>()
        val vm = viewModel(clips = ClipsSource { login, period -> asked += login to period; listOf(clip) })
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
        val vm = viewModel(videos = VideosSource { emptyList() })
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
}
