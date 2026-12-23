package io.github.andrianleah.xtratv.feature.player.clip

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.testing.MainDispatcherRule
import io.github.andrianleah.xtratv.core.twitch.ClipPlayback
import io.github.andrianleah.xtratv.core.twitch.ClipPlaybackSource
import io.github.andrianleah.xtratv.feature.player.FakePlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClipViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val url = "https://clips.test/a-1080.mp4?sig=s&token=t"
    private val playback = ClipPlayback(url, Clip("a", "that jump", 30, 8_100, "kairo_tv", null, "2026-12-10T20:00:00Z", "luna", "Luna"), null, null)

    private fun viewModel(player: FakePlayer, clips: ClipPlaybackSource = ClipPlaybackSource { playback }) =
        ClipViewModel(SavedStateHandle(mapOf("slug" to "a", "login" to "luna")), clips, player)

    @get:Rule val main = MainDispatcherRule(dispatcher)

    @Test
    fun playsTheSignedUrl() = runTest(dispatcher) {
        val player = FakePlayer(recordsQuality = false)
        val vm = viewModel(player)
        runCurrent()
        assertEquals(listOf("clip:$url"), player.calls)
        assertEquals(ClipState.Playing, vm.state.value)
        assertEquals(playback, vm.playback.value)
    }

    @Test
    fun resumeAfterStopOpensAgain() = runTest(dispatcher) {
        val player = FakePlayer(recordsQuality = false)
        val vm = viewModel(player)
        runCurrent()
        vm.stop()
        vm.resume()
        runCurrent()
        assertEquals(listOf("clip:$url", "stop", "clip:$url"), player.calls)
    }

    @Test
    fun resumeWhileOpenDoesNothing() = runTest(dispatcher) {
        val player = FakePlayer(recordsQuality = false)
        val vm = viewModel(player)
        runCurrent()
        vm.resume()
        runCurrent()
        assertEquals(listOf("clip:$url"), player.calls)
    }

    /** The end screen leaves nothing in the player for the remote's play key to start behind it, heard and not seen. */
    @Test
    fun endedOffersReplay() = runTest(dispatcher) {
        val player = FakePlayer(recordsQuality = false).apply { duration = 30_000 }
        val vm = viewModel(player)
        runCurrent()
        player.position = 30_000
        player.ended.tryEmit(Unit)
        runCurrent()
        assertEquals(ClipState.Ended, vm.state.value)
        assertEquals(listOf("clip:$url", "stop"), player.calls)

        vm.replay()
        runCurrent()
        assertEquals(listOf("clip:$url", "stop", "clip:$url"), player.calls)
        assertEquals(ClipState.Playing, vm.state.value)
    }

    /** The same when playback fails mid-clip; Try again looks the clip up and plays it. */
    @Test
    fun aClipThatFailsLeavesThePlayerEmpty() = runTest(dispatcher) {
        val player = FakePlayer(recordsQuality = false).apply { duration = 30_000 }
        val vm = viewModel(player)
        runCurrent()
        player.position = 5_000
        player.ended.tryEmit(Unit)
        runCurrent()
        assertEquals(ClipState.Failed, vm.state.value)
        assertEquals(listOf("clip:$url", "stop"), player.calls)

        vm.retry()
        runCurrent()
        assertEquals(listOf("clip:$url", "stop", "clip:$url"), player.calls)
    }

    /** A lookup that failed is made again by Try again, and the clip plays once Twitch answers. */
    @Test
    fun retryLoadsAFailedClipAgain() = runTest(dispatcher) {
        var answers = 0
        val player = FakePlayer(recordsQuality = false)
        val vm = viewModel(player, clips = { if (answers++ == 0) error("offline") else playback })
        runCurrent()
        assertEquals(ClipState.Failed, vm.state.value)
        assertEquals(emptyList<String>(), player.calls)

        vm.retry()
        runCurrent()
        assertEquals(ClipState.Playing, vm.state.value)
        assertEquals(listOf("clip:$url"), player.calls)
    }

    @Test
    fun missingClipSaysSo() = runTest(dispatcher) {
        val player = FakePlayer(recordsQuality = false)
        val vm = viewModel(player, clips = { null })
        runCurrent()
        assertEquals(ClipState.Missing, vm.state.value)
        assertEquals(emptyList<String>(), player.calls)
    }

    /** Left in the back stack: another video's end or error is not this clip's. */
    @Test
    fun aStoppedClipIgnoresAnotherScreensEnd() = runTest(dispatcher) {
        val player = FakePlayer(recordsQuality = false)
        val vm = viewModel(player)
        runCurrent()
        vm.stop()

        player.ended.tryEmit(Unit)
        runCurrent()

        assertEquals(ClipState.Playing, vm.state.value)
    }

    /** A screen leaving the back stack stops nothing: the app's one player may be another screen's now. */
    @Test
    fun aSecondStopDoesNothing() = runTest(dispatcher) {
        val player = FakePlayer(recordsQuality = false)
        val vm = viewModel(player)
        runCurrent()
        vm.stop()
        vm.stop()

        assertEquals(listOf("clip:$url", "stop"), player.calls)
    }

    /** Ended, the TV asleep, back: the end screen waits as it was left, and Replay looks the clip up again. */
    @Test
    fun backAfterTheEndShowsTheEndScreen() = runTest(dispatcher) {
        var asked = 0
        val player = FakePlayer(recordsQuality = false).apply { duration = 30_000 }
        val vm = viewModel(player, clips = { asked++; playback })
        runCurrent()
        player.position = 30_000
        player.ended.tryEmit(Unit)
        runCurrent()
        vm.stop()
        vm.resume()
        runCurrent()
        assertEquals(ClipState.Ended, vm.state.value)
        assertEquals("at the end, and as its screen went", listOf("clip:$url", "stop", "stop"), player.calls)

        vm.replay()
        runCurrent()
        assertEquals(ClipState.Playing, vm.state.value)
        assertEquals("its address has expired", 2, asked)
    }
}
