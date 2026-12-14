package io.github.andrianleah.xtratv.feature.player

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.chat.ChatEventSource
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.ChatWidth
import kotlinx.coroutines.flow.emptyFlow
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.MasterResolver
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.StreamInfoSource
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
class PlayerViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val info = LiveStream("1", "luna", "Luna", null, "title", "cat", 10, null, null)

    private class FakePlayer : LiveStreamPlayer {
        val played = mutableListOf<Pair<String, String>>()
        val calls = mutableListOf<String>()
        override val adState = MutableStateFlow<AdState>(AdState.Clean)
        override val qualities = MutableStateFlow<List<Quality>>(emptyList())
        override val ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        override val mediaPlayer = null
        override fun play(channel: String, masterUrl: String) { played += channel to masterUrl; calls += "play" }
        override fun stop() = Unit
        override fun selectQuality(quality: Quality?) { calls += "quality:$quality" }
        override val paused = MutableStateFlow(false)
        override fun playVod(url: String, startMs: Long) { calls += "vod:$url@$startMs" }
        override fun playClip(url: String) { calls += "clip:$url" }
        override fun playRecording(url: String, behindLiveMs: Long) = Unit
        override fun behindLiveMs() = 0L
        override fun positionMs() = 0L
        override fun durationMs() = 0L
        override fun seekBy(deltaMs: Long) = Unit
        override fun togglePause() = Unit
    }

    private class FakeResolver(vararg answers: MasterResult) : MasterResolver {
        val queue = ArrayDeque(answers.toList())
        var calls = 0
        override suspend fun resolve(login: String, playerType: String): MasterResult { calls++; return queue.removeFirst() }
    }

    private fun viewModel(resolver: MasterResolver, player: LiveStreamPlayer, master: String? = null, store: SettingsStore = MemorySettingsStore()) = PlayerViewModel(
        SavedStateHandle(mapOf("login" to "luna", "master" to master)), resolver, StreamInfoSource { info }, player,
        store, ChatEventSource { emptyFlow() }, EmoteCatalog(emptySet()), BadgeSource { emptyList() },
    )

    private val ready = MasterResult.Ready("https://usher/luna.m3u8")

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun animatedEmotesStartOnAndCanBeSwitchedOff() = runTest(dispatcher) {
        val store = MemorySettingsStore()
        val vm = viewModel(FakeResolver(ready), FakePlayer(), store = store)
        runCurrent()
        assertEquals(true, vm.chatStyle.value.animatedEmotes)

        store.set(ChatSettings.animatedEmotes, false)
        runCurrent()

        assertEquals(false, vm.chatStyle.value.animatedEmotes)
    }

    /** Review Focus 4: resizing or moving the chat must not restart the stream. */
    @Test
    fun changingWidthKeepsThePlayer() = runTest(dispatcher) {
        val store = MemorySettingsStore()
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(ready), player, store = store)
        runCurrent()

        store.set(ChatSettings.width, ChatWidth.Wide)
        store.set(ChatSettings.side, ChatSide.Left)
        runCurrent()

        assertEquals(1, player.played.size)
        assertEquals(ChatWidth.Wide, vm.chatStyle.value.width)
        assertEquals(ChatSide.Left, vm.chatStyle.value.side)
    }

    @Test
    fun chatOptionsComeFromTheStore() = runTest(dispatcher) {
        val store = MemorySettingsStore()
        store.set(ChatSettings.position, ChatPosition.OverSolid)
        val vm = viewModel(FakeResolver(ready), FakePlayer(), store = store)
        runCurrent()
        assertEquals(ChatPosition.OverSolid, vm.chatPosition.value)
    }

    @Test
    fun servicesSwitchedOffReachTheSession() = runTest(dispatcher) {
        val store = MemorySettingsStore()
        val vm = viewModel(FakeResolver(ready), FakePlayer(), store = store)
        store.set(ChatSettings.bttv, false)
        runCurrent()
        assertEquals(setOf(EmoteSource.Twitch, EmoteSource.SevenTv, EmoteSource.Ffz), vm.emoteSources.value)

        store.set(ChatSettings.emotes, false)
        runCurrent()
        assertEquals(emptySet<EmoteSource>(), vm.emoteSources.value)
    }

    @Test
    fun opensResolvedStream() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(MasterResult.Ready("https://usher/luna.m3u8")), player)

        runCurrent()

        assertEquals(listOf("luna" to "https://usher/luna.m3u8"), player.played)
        assertEquals(PlayerState.Playing(info), vm.state.value)
    }

    @Test
    fun offlineOnOpen() = runTest(dispatcher) {
        val vm = viewModel(FakeResolver(MasterResult.Offline), FakePlayer())
        runCurrent()
        assertEquals(PlayerState.Offline("luna"), vm.state.value)
    }

    @Test
    fun endedStreamShowsOffline() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(MasterResult.Ready("https://usher/luna.m3u8"), MasterResult.Offline), player)
        runCurrent()

        player.ended.tryEmit(Unit)
        runCurrent()

        assertEquals(PlayerState.Offline("luna"), vm.state.value)
    }

    @Test
    fun newStreamStartsOnAuto() = runTest(dispatcher) {
        // One player serves the whole app: a quality picked on the last channel must not cap this one.
        val player = FakePlayer()
        viewModel(FakeResolver(MasterResult.Ready("https://usher/luna.m3u8")), player)

        runCurrent()

        assertEquals(listOf("quality:null", "play"), player.calls)
    }

    @Test
    fun debugMasterSkipsResolve() = runTest(dispatcher) {
        val player = FakePlayer()
        val resolver = FakeResolver()
        viewModel(resolver, player, master = "https://x")

        runCurrent()

        assertEquals(listOf("luna" to "https://x"), player.played)
        assertEquals(0, resolver.calls)
    }
}
