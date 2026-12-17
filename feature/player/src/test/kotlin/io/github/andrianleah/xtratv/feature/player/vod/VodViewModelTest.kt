package io.github.andrianleah.xtratv.feature.player.vod

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.StoryboardSource
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.core.twitch.VideoDetailsSource
import io.github.andrianleah.xtratv.core.twitch.VodComment
import io.github.andrianleah.xtratv.core.twitch.VodCommentsSource
import io.github.andrianleah.xtratv.core.twitch.VodResolver
import io.github.andrianleah.xtratv.core.twitch.VodResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VodViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val id = "2955747194"
    private val url = "https://usher.test/vod/$id.m3u8"
    // No channel id: the chat replay, which polls the player for as long as it runs, stays closed (see the chat test).
    private val details = VideoDetails(Video(id, "Day 2", 15_128, "2026-12-11T17:03:54Z", 18_000, null, "luna", "Luna"), "", null, null, null)

    private class FakePlayer : LiveStreamPlayer {
        val calls = mutableListOf<String>()
        var position = 0L
        var duration = 0L
        override val adState = MutableStateFlow<AdState>(AdState.Clean)
        override val qualities = MutableStateFlow<List<Quality>>(emptyList())
        override val ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        override val mediaPlayer = null
        override val paused = MutableStateFlow(false)
        override fun play(channel: String, masterUrl: String) { calls += "live:$channel" }
        override fun playVod(url: String, startMs: Long) { calls += "vod:$url@$startMs"; position = startMs }
        override fun playClip(url: String) { calls += "clip:$url" }
        override fun playRecording(url: String, behindLiveMs: Long) = Unit
        override fun behindLiveMs() = 0L
        override fun stop() { calls += "stop" }
        override fun selectQuality(quality: Quality?) = Unit
        override fun positionMs() = position
        override fun durationMs() = duration
        override fun seekBy(deltaMs: Long) { position += deltaMs }
        override fun togglePause() { paused.value = !paused.value }
    }

    private class Positions(private val saved: Map<String, Long>) : ResumePositions {
        val sets = mutableListOf<Triple<String, Long, Long>>()
        override suspend fun get(videoId: String) = saved[videoId]
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) { sets += Triple(videoId, ms, durationMs) }
    }

    private fun viewModel(
        player: FakePlayer,
        positions: ResumePositions = Positions(emptyMap()),
        vods: VodResolver = VodResolver { VodResult.Ready(url) },
        found: VideoDetails = details,
        comments: VodCommentsSource = VodCommentsSource { _, _ -> emptyList() },
    ) = VodViewModel(
        SavedStateHandle(mapOf("videoId" to id, "login" to "luna")), vods, VideoDetailsSource { found }, StoryboardSource { null },
        positions, player, MemorySettingsStore(), comments, EmoteCatalog(emptySet()), BadgeSource { emptyList() },
    )

    private fun FakePlayer.vods() = calls.filter { it.startsWith("vod:") }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    /** Left at 1:12:40 of 4:12:08: the prompt asks first, and nothing plays until it is answered. */
    @Test
    fun opensAtTheSavedPositionAfterAsking() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(player, Positions(mapOf(id to 4_360_000L)))
        runCurrent()
        assertEquals(VodState.Resume(4_360_000), vm.state.value)
        assertEquals(emptyList<String>(), player.vods())

        vm.resume()
        runCurrent()
        assertEquals(listOf("vod:$url@4360000"), player.vods())
        assertEquals(VodState.Playing, vm.state.value)
    }

    @Test
    fun startOverPlaysFromTheBeginning() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(player, Positions(mapOf(id to 4_360_000L)))
        runCurrent()
        vm.startOver()
        runCurrent()
        assertEquals(listOf("vod:$url@0"), player.vods())
    }

    @Test
    fun nothingSavedPlaysAtOnce() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(player)
        runCurrent()
        assertEquals(listOf("vod:$url@0"), player.vods())
        assertEquals(VodState.Playing, vm.state.value)
        assertEquals(details, vm.details.value)
    }

    @Test
    fun savesThePositionWhenLeaving() = runTest(dispatcher) {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 5_000_000

        vm.stop()
        runCurrent()

        assertEquals(listOf(Triple(id, 5_000_000L, 15_128_000L)), positions.sets)
        assertEquals("stop", player.calls.last())
    }

    @Test
    fun savesThePositionEvenWhenTheViewModelIsAlreadyGoing() = runTest(dispatcher) {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 5_000_000

        // Leaving a screen can clear its view model before the screen's own stop runs.
        vm.viewModelScope.cancel()
        vm.stop()
        runCurrent()

        assertEquals(listOf(Triple(id, 5_000_000L, 15_128_000L)), positions.sets)
    }

    /** Coming back (Home, then the app again) continues where it stopped, without asking again. */
    @Test
    fun reopeningContinuesWhereItStopped() = runTest(dispatcher) {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val vm = viewModel(player)
        runCurrent()
        player.position = 5_000_000
        vm.stop()
        runCurrent()

        vm.reopen()
        runCurrent()
        assertEquals("vod:$url@5000000", player.vods().last())
        assertEquals(VodState.Playing, vm.state.value)
    }

    @Test
    fun resumeAfterStopContinuesWhereItStopped() = runTest(dispatcher) {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val vm = viewModel(player)
        runCurrent()
        player.position = 5_000_000
        vm.stop()
        runCurrent()

        vm.resumeAfterStop()
        runCurrent()
        assertEquals("vod:$url@5000000", player.vods().last())
        assertEquals(VodState.Playing, vm.state.value)
    }

    @Test
    fun resumeAfterStopWhileOpenDoesNothing() = runTest(dispatcher) {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val vm = viewModel(player)
        runCurrent()
        val before = player.vods().size

        vm.resumeAfterStop()
        runCurrent()
        assertEquals(before, player.vods().size)
    }

    /** The chat beside the video is the replay at the player's position; leaving closes it. */
    @Test
    fun theChatReplaysAtThePlayersPosition() = runTest(dispatcher) {
        val player = FakePlayer()
        val said = VodComment("c1", 5, null, "kairo", "kairo", null, emptyList(), listOf("hi" to null))
        val vm = viewModel(player, found = details.copy(channelId = "52130765"), comments = { _, _ -> listOf(said) })
        runCurrent()
        assertEquals(emptyList<String>(), vm.chatLines.value.map { it.id })

        player.position = 6_000
        advanceTimeBy(1_100)
        assertEquals(listOf("c1"), vm.chatLines.value.map { it.id })

        vm.stop()
        runCurrent()
        assertEquals(emptyList<String>(), vm.chatLines.value.map { it.id })
    }

    /** Review Focus 4. */
    @Test
    fun subscribersOnlyShowsTheMessage() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(player, vods = { VodResult.SubscribersOnly })
        runCurrent()
        assertEquals(VodState.SubscribersOnly, vm.state.value)
        assertEquals(emptyList<String>(), player.vods())
    }

    @Test
    fun theEndShowsTheEndScreenAndForgetsThePosition() = runTest(dispatcher) {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 15_128_000

        player.ended.tryEmit(Unit)
        runCurrent()

        assertEquals(VodState.Ended, vm.state.value)
        assertEquals(Triple(id, 15_128_000L, 15_128_000L), positions.sets.last())
    }

    /** Left in the back stack (the channel's page on top, then a live stream): another video's end is not this one's. */
    @Test
    fun aStoppedVodIgnoresAnotherScreensEnd() = runTest(dispatcher) {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 5_000_000
        vm.stop()
        runCurrent()
        val saved = positions.sets.toList()

        player.position = 15_128_000
        player.ended.tryEmit(Unit)
        runCurrent()

        assertEquals(VodState.Playing, vm.state.value)
        assertEquals(saved, positions.sets)
    }

    /** A second stop (the screen leaves the back stack later) neither stops the player again nor overwrites the saved position. */
    @Test
    fun aSecondStopDoesNothing() = runTest(dispatcher) {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 5_000_000
        vm.stop()
        runCurrent()
        val saved = positions.sets.toList()
        val stops = player.calls.count { it == "stop" }

        player.position = 9_000_000
        vm.stop()
        runCurrent()

        assertEquals(stops, player.calls.count { it == "stop" })
        assertEquals(saved, positions.sets)
    }
}
