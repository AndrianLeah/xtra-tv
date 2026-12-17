package io.github.andrianleah.xtratv.feature.player.clip

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.ClipPlayback
import io.github.andrianleah.xtratv.core.twitch.ClipPlaybackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClipViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val url = "https://clips.test/a-1080.mp4?sig=s&token=t"
    private val playback = ClipPlayback(url, Clip("a", "that jump", 30, 8_100, "kairo_tv", null, "2026-12-10T20:00:00Z", "luna", "Luna"), null, null)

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
        override fun playVod(url: String, startMs: Long) { calls += "vod:$url" }
        override fun playClip(url: String) { calls += "clip:$url"; position = 0 }
        override fun playRecording(url: String, behindLiveMs: Long) = Unit
        override fun behindLiveMs() = 0L
        override fun stop() { calls += "stop" }
        override fun selectQuality(quality: Quality?) = Unit
        override fun positionMs() = position
        override fun durationMs() = duration
        override fun seekBy(deltaMs: Long) { position += deltaMs }
        override fun togglePause() { paused.value = !paused.value }
    }

    private fun viewModel(player: FakePlayer, clips: ClipPlaybackSource = ClipPlaybackSource { playback }) =
        ClipViewModel(SavedStateHandle(mapOf("slug" to "a", "login" to "luna")), clips, player)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun playsTheSignedUrl() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(player)
        runCurrent()
        assertEquals(listOf("clip:$url"), player.calls)
        assertEquals(ClipState.Playing, vm.state.value)
        assertEquals(playback, vm.playback.value)
    }

    @Test
    fun resumeAfterStopOpensAgain() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(player)
        runCurrent()
        vm.stop()
        vm.resume()
        runCurrent()
        assertEquals(listOf("clip:$url", "stop", "clip:$url"), player.calls)
    }

    @Test
    fun resumeWhileOpenDoesNothing() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(player)
        runCurrent()
        vm.resume()
        runCurrent()
        assertEquals(listOf("clip:$url"), player.calls)
    }

    @Test
    fun endedOffersReplay() = runTest(dispatcher) {
        val player = FakePlayer().apply { duration = 30_000 }
        val vm = viewModel(player)
        runCurrent()
        player.position = 30_000
        player.ended.tryEmit(Unit)
        runCurrent()
        assertEquals(ClipState.Ended, vm.state.value)

        vm.replay()
        runCurrent()
        assertEquals(listOf("clip:$url", "clip:$url"), player.calls)
        assertEquals(ClipState.Playing, vm.state.value)
    }

    @Test
    fun missingClipSaysSo() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(player, clips = { null })
        runCurrent()
        assertEquals(ClipState.Missing, vm.state.value)
        assertEquals(emptyList<String>(), player.calls)
    }

    /** Left in the back stack: another video's end or error is not this clip's. */
    @Test
    fun aStoppedClipIgnoresAnotherScreensEnd() = runTest(dispatcher) {
        val player = FakePlayer()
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
        val player = FakePlayer()
        val vm = viewModel(player)
        runCurrent()
        vm.stop()
        vm.stop()

        assertEquals(listOf("clip:$url", "stop"), player.calls)
    }
}
