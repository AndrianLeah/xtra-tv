package io.github.andrianleah.xtratv.feature.following

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.twitch.FollowedVideosSource
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.FollowedChannelsSource
import io.github.andrianleah.xtratv.core.twitch.FollowedLiveSource
import io.github.andrianleah.xtratv.core.twitch.PopularLiveSource
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class FollowingViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val created = mutableListOf<FollowingViewModel>()
    private fun stream(login: String) = LiveStream(login, login, login, null, "title", "cat", 10, null, null)

    private class FakeSource : FollowedLiveSource {
        val answers = ArrayDeque<() -> List<LiveStream>>()
        var calls = 0
        override suspend fun followedLive(): List<LiveStream> {
            calls++
            return (answers.removeFirstOrNull() ?: { emptyList() })()
        }
    }

    private class FakeTokens(var signedIn: Boolean = true) : TokenStore {
        override suspend fun current(): AuthToken? = null
        override suspend fun refreshed(refused: AuthToken): AuthToken? = null
        override suspend fun save(token: AuthToken) = Unit
        override suspend fun clear() = Unit
        override fun signedIn() = signedIn
    }

    private fun followed(login: String, viewers: Int? = null, lastLiveAt: String? = null) =
        FollowedChannel(login, login, login, null, null, null, lastLiveAt, viewers)

    /** Answers in turn, the last one again once they run out. */
    private class FakeChannels(vararg answers: suspend () -> List<FollowedChannel>) : FollowedChannelsSource {
        private val answers = ArrayDeque(answers.toList())
        var calls = 0
        override suspend fun followedChannels(): List<FollowedChannel> {
            calls++
            return (if (answers.size > 1) answers.removeFirst() else answers.first())()
        }
    }

    private fun viewModel(
        source: FollowedLiveSource,
        tokens: TokenStore = FakeTokens(),
        state: SavedStateHandle = SavedStateHandle(),
        popular: PopularLiveSource = PopularLiveSource { emptyList() },
        channels: FollowedChannelsSource = FakeChannels({ emptyList() }),
        settings: SettingsStore = MemorySettingsStore(),
        videos: FollowedVideosSource = FollowedVideosSource { _, _ -> emptyList() },
        positions: ResumePositions = NoPositions,
    ): FollowingViewModel =
        FollowingViewModel(source, popular, channels, videos, positions, settings, tokens, state).also { created += it }

    private object NoPositions : ResumePositions {
        override suspend fun get(videoId: String): Long? = null
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
    }

    private fun video(id: String, login: String = "luna") = Video(id, "title $id", 600, "2026-12-16T20:00:00Z", 10, null, login, login)

    private fun FollowingViewModel.channelLogins() = (tabs.value.channels as? TabState.Ready)?.items?.map { it.login }

    /** The view model refreshes every minute; in virtual time that would never let the test end. */
    private fun stop() = created.forEach { it.viewModelScope.cancel() }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun loadingThenLive() = runTest(dispatcher) {
        val vm = viewModel(FakeSource().apply { answers += { listOf(stream("luna")) } })
        assertEquals(FollowingState.Loading, vm.state.value)

        runCurrent()

        assertEquals(FollowingState.Live(listOf(stream("luna"))), vm.state.value)
        stop()
    }

    @Test
    fun nobodyLiveWhenEmpty() = runTest(dispatcher) {
        val vm = viewModel(FakeSource())
        runCurrent()
        assertEquals(FollowingState.NobodyLive(emptyList()), vm.state.value)
        stop()
    }

    /** The page is not left empty: who is popular now. */
    @Test
    fun nobodyLiveBringsWhoIsPopular() = runTest(dispatcher) {
        val vm = viewModel(FakeSource(), popular = { listOf(stream("big")) })
        runCurrent()
        assertEquals(FollowingState.NobodyLive(listOf(stream("big"))), vm.state.value)
        stop()
    }

    /** Popular right now follows the live list's rule: asked again every minute while Following stays open and nobody is live. */
    @Test
    fun popularIsRefreshedWhileFollowingStaysOpen() = runTest(dispatcher) {
        var asked = 0
        val vm = viewModel(FakeSource(), popular = { asked++; listOf(stream("big$asked")) })
        try {
            runCurrent()
            assertEquals(FollowingState.NobodyLive(listOf(stream("big1"))), vm.state.value)
            advanceTimeBy(61_000)
            runCurrent()
            assertEquals(2, asked)
            assertEquals(FollowingState.NobodyLive(listOf(stream("big2"))), vm.state.value)
        } finally {
            stop() // a failed assertion must not leave the minute loop running: virtual time would never end
        }
    }

    /** A refresh that fails keeps the list on show: Twitch not answering is not a reason to empty the page. */
    @Test
    fun aFailedPopularRefreshKeepsTheLastList() = runTest(dispatcher) {
        var asked = 0
        val vm = viewModel(FakeSource(), popular = { if (asked++ == 0) listOf(stream("big")) else throw IOException("down") })
        try {
            runCurrent()
            advanceTimeBy(61_000)
            runCurrent()
            assertEquals(2, asked)
            assertEquals(FollowingState.NobodyLive(listOf(stream("big"))), vm.state.value)
        } finally {
            stop()
        }
    }

    @Test
    fun whoIsPopularIsNotAskedWhenSomeoneIsLiveNorNeeded() = runTest(dispatcher) {
        var asked = 0
        val live = viewModel(FakeSource().apply { answers += { listOf(stream("luna")) } }, popular = { asked++; emptyList() })
        runCurrent()
        assertEquals(0, asked)
        assertEquals(FollowingState.Live(listOf(stream("luna"))), live.state.value)
        val without = viewModel(FakeSource(), popular = { throw IOException("down") })
        runCurrent()
        assertEquals("nobody live is still the answer", FollowingState.NobodyLive(emptyList()), without.state.value)
        stop()
    }

    @Test
    fun unreachableRetriesAfterTenSeconds() = runTest(dispatcher) {
        val source = FakeSource().apply {
            answers += { throw IOException("offline") }
            answers += { listOf(stream("luna")) }
        }
        val vm = viewModel(source)
        runCurrent()
        assertEquals(FollowingState.Unreachable(10), vm.state.value)

        advanceTimeBy(10_001)

        assertEquals(FollowingState.Live(listOf(stream("luna"))), vm.state.value)
        stop()
    }

    @Test
    fun unauthorizedLeadsToSignIn() = runTest(dispatcher) {
        // After a refused refresh the token store is empty and Twitch answers currentUser:null (a 200), not a 401.
        val source = FakeSource().apply { answers += { throw TwitchHttpException(200, "no followed channels in the answer") } }
        val vm = viewModel(source, FakeTokens(signedIn = false))

        runCurrent()

        assertEquals(FollowingState.SignedOut, vm.state.value)
        stop()
    }

    @Test
    fun refreshesEveryMinute() = runTest(dispatcher) {
        val source = FakeSource()
        viewModel(source)
        runCurrent()
        assertEquals(1, source.calls)

        advanceTimeBy(60_001)

        assertEquals(2, source.calls)
        stop()
    }

    @Test
    fun remembersOpenedChannel() = runTest(dispatcher) {
        val saved = SavedStateHandle()
        viewModel(FakeSource(), state = saved).opened("luna")

        assertEquals("luna", viewModel(FakeSource(), state = saved).lastOpened)
        stop()
    }

    @Test
    fun channelsLoadWhenTheirTabOpens() = runTest(dispatcher) {
        val channels = FakeChannels({ listOf(followed("luna")) })
        val vm = viewModel(FakeSource(), channels = channels)
        runCurrent()
        assertEquals("not asked while the Live tab shows", 0, channels.calls)

        vm.select(FollowingTab.Channels)
        assertEquals(TabState.Loading, vm.tabs.value.channels)
        runCurrent()

        assertEquals(TabState.Ready(listOf(followed("luna"))), vm.tabs.value.channels)
        assertEquals(1, channels.calls)
        stop()
    }

    @Test
    fun theOrderComesFromTheSettingAndReorders() = runTest(dispatcher) {
        val store = MemorySettingsStore().apply { set(FollowedOrderSetting, FollowedOrder.Name) }
        val channels = FakeChannels({ listOf(followed("zed", viewers = 5, lastLiveAt = "2026-12-17T08:00:00Z"), followed("amy", lastLiveAt = "2026-12-01T08:00:00Z")) })
        val vm = viewModel(FakeSource(), channels = channels, settings = store)
        vm.select(FollowingTab.Channels)
        runCurrent()
        assertEquals(FollowedOrder.Name, vm.tabs.value.order)
        assertEquals(listOf("amy", "zed"), vm.channelLogins())

        vm.choose(FollowedOrder.LastLive)
        runCurrent()

        assertEquals("remembered", FollowedOrder.LastLive, store.flow(FollowedOrderSetting).first())
        assertEquals(FollowedOrder.LastLive, vm.tabs.value.order)
        assertEquals(listOf("zed", "amy"), vm.channelLogins())
        assertEquals("reordered, not asked again", 1, channels.calls)
        stop()
    }

    @Test
    fun aFailedTabTriesAgainAfterTenSeconds() = runTest(dispatcher) {
        val channels = FakeChannels({ throw IOException("offline") }, { listOf(followed("luna")) })
        val vm = viewModel(FakeSource(), channels = channels)
        vm.select(FollowingTab.Channels)
        runCurrent()
        assertEquals(TabState.Unreachable(10), vm.tabs.value.channels)

        advanceTimeBy(10_001)

        assertEquals(TabState.Ready(listOf(followed("luna"))), vm.tabs.value.channels)
        stop()
    }

    /** Review focus 5: a channel unfollowed from its page leaves the list on return, with no loading in between. */
    @Test
    fun theSelectedTabReloadsQuietlyOnReturn() = runTest(dispatcher) {
        val answer = CompletableDeferred<List<FollowedChannel>>()
        val channels = FakeChannels({ listOf(followed("kairo"), followed("luna")) }, { answer.await() })
        val vm = viewModel(FakeSource(), channels = channels)
        vm.select(FollowingTab.Channels)
        runCurrent()
        assertEquals(listOf("kairo", "luna"), vm.channelLogins())

        vm.stop()
        vm.start()
        runCurrent()
        assertEquals(2, channels.calls)
        assertFalse("no loading while Twitch answers", vm.tabs.value.channels == TabState.Loading)
        assertEquals("the list stays until the answer", listOf("kairo", "luna"), vm.channelLogins())

        answer.complete(listOf(followed("luna")))
        runCurrent()

        assertEquals(listOf("luna"), vm.channelLogins())
        stop()
    }

    @Test
    fun theTabIsSaved() = runTest(dispatcher) {
        val saved = SavedStateHandle()
        viewModel(FakeSource(), state = saved).select(FollowingTab.Channels)

        val channels = FakeChannels({ listOf(followed("luna")) })
        val again = viewModel(FakeSource(), state = saved, channels = channels)
        runCurrent()

        assertEquals(FollowingTab.Channels, again.tabs.value.tab)
        assertEquals("its list loads at once", TabState.Ready(listOf(followed("luna"))), again.tabs.value.channels)
        stop()
    }

    @Test
    fun videosAskTheThirtyMostRecentlyLive() = runTest(dispatcher) {
        val followedChannels = (0 until 40).map { followed("c%02d".format(it), lastLiveAt = "2026-11-%02dT20:00:00Z".format(it % 28 + 1)) } + followed("never")
        var asked: Pair<List<String>, Int>? = null
        val vm = viewModel(
            FakeSource(),
            channels = FakeChannels({ followedChannels }),
            videos = { ids, perChannel -> asked = ids to perChannel; listOf(video("v1"), video("v2")) },
            positions = object : ResumePositions {
                override suspend fun get(videoId: String): Long? = if (videoId == "v1") 300_000 else null
                override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
            },
        )
        vm.select(FollowingTab.Videos)
        assertEquals(TabState.Loading, vm.tabs.value.videos)
        runCurrent()

        assertEquals(30, asked?.first?.size)
        assertEquals(recentlyLive(followedChannels), asked?.first)
        assertEquals(5, asked?.second)
        assertEquals(TabState.Ready(listOf(video("v1"), video("v2"))), vm.tabs.value.videos)
        assertEquals("the channels came with them", 41, (vm.tabs.value.channels as TabState.Ready).items.size)
        assertEquals(mapOf("v1" to 0.5f), vm.tabs.value.watched)
        stop()
    }

    @Test
    fun noChannelsMeansNoVideos() = runTest(dispatcher) {
        var asked = 0
        val vm = viewModel(FakeSource(), videos = { _, _ -> asked++; emptyList() })
        vm.select(FollowingTab.Videos)
        runCurrent()

        assertEquals(TabState.Empty, vm.tabs.value.videos)
        assertEquals(0, asked)
        stop()
    }

    @Test
    fun aFailedVideosTabTriesAgainAfterTenSeconds() = runTest(dispatcher) {
        var calls = 0
        val vm = viewModel(
            FakeSource(), channels = FakeChannels({ listOf(followed("luna", lastLiveAt = "2026-12-16T20:00:00Z")) }),
            videos = { _, _ -> if (calls++ == 0) throw IOException("offline") else listOf(video("v1")) },
        )
        vm.select(FollowingTab.Videos)
        runCurrent()
        assertEquals(TabState.Unreachable(10), vm.tabs.value.videos)

        advanceTimeBy(10_001)

        assertEquals(TabState.Ready(listOf(video("v1"))), vm.tabs.value.videos)
        stop()
    }
}
