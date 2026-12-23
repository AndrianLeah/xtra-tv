package io.github.andrianleah.xtratv.feature.following

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.FollowedChannelsSource
import io.github.andrianleah.xtratv.core.twitch.FollowedLiveSource
import io.github.andrianleah.xtratv.core.twitch.FollowedVideosSource
import io.github.andrianleah.xtratv.core.twitch.LiveStreamsSource
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.SignedIn
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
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

    private fun <T> ready(items: List<T>) = Paged.Ready(items, More.End)

    private class Account(var signedIn: Boolean = true) : SignedIn {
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

    /** Who is popular is the first page of Browse's Live, the most watched first, in every language. */
    private class Popular(private val answer: suspend () -> List<LiveStream>) : LiveStreamsSource {
        override suspend fun liveStreams(order: StreamOrder, languages: Set<StreamLanguage>, cursor: String?): Page<LiveStream> {
            assertEquals(Triple(StreamOrder.MostViewers, emptySet<StreamLanguage>(), null), Triple(order, languages, cursor))
            return Page(answer(), next = "more")
        }
    }

    private fun viewModel(
        source: FollowedLiveSource,
        account: SignedIn = Account(),
        state: SavedStateHandle = SavedStateHandle(),
        popular: suspend () -> List<LiveStream> = { emptyList() },
        channels: FollowedChannelsSource = FakeChannels({ emptyList() }),
        settings: SettingsStore = MemorySettingsStore(),
        videos: FollowedVideosSource = FollowedVideosSource { _, _ -> emptyList() },
        positions: ResumePositions = NoPositions,
        pending: PendingFollows = PendingFollows(),
    ): FollowingViewModel =
        FollowingViewModel(source, Popular(popular), channels, videos, positions, settings, account, state, pending).also { created += it }

    private object NoPositions : ResumePositions {
        override suspend fun get(videoId: String): Long? = null
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
    }

    private fun video(id: String, login: String = "luna") = Video(id, "title $id", 600, "2026-12-16T20:00:00Z", 10, null, login, login)

    private fun FollowingViewModel.channelLogins() = (tabs.value.channels as? Paged.Ready)?.items?.map { it.login }

    /** The view models refresh every minute, which in virtual time would never let a test end: they stop with it, also when it fails. */
    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        try {
            block()
        } finally {
            created.forEach { it.viewModelScope.cancel() }
        }
    }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun loadingThenLive() = test {
        val vm = viewModel(FakeSource().apply { answers += { listOf(stream("luna")) } })
        assertEquals(FollowingState.Loading, vm.state.value)

        runCurrent()

        assertEquals(FollowingState.Live(listOf(stream("luna"))), vm.state.value)
    }

    @Test
    fun nobodyLiveWhenEmpty() = test {
        val vm = viewModel(FakeSource())
        runCurrent()
        assertEquals(FollowingState.NobodyLive(emptyList()), vm.state.value)
    }

    /** The page is not left empty: who is popular now. */
    @Test
    fun nobodyLiveBringsWhoIsPopular() = test {
        val vm = viewModel(FakeSource(), popular = { listOf(stream("big")) })
        runCurrent()
        assertEquals(FollowingState.NobodyLive(listOf(stream("big"))), vm.state.value)
    }

    /** Popular right now follows the live list's rule: asked again every minute while Following stays open and nobody is live. */
    @Test
    fun popularIsRefreshedWhileFollowingStaysOpen() = test {
        var asked = 0
        val vm = viewModel(FakeSource(), popular = { asked++; listOf(stream("big$asked")) })
        runCurrent()
        assertEquals(FollowingState.NobodyLive(listOf(stream("big1"))), vm.state.value)
        advanceTimeBy(61_000)
        runCurrent()
        assertEquals(2, asked)
        assertEquals(FollowingState.NobodyLive(listOf(stream("big2"))), vm.state.value)
    }

    /** A refresh that fails keeps the list on show: Twitch not answering is not a reason to empty the page. */
    @Test
    fun aFailedPopularRefreshKeepsTheLastList() = test {
        var asked = 0
        val vm = viewModel(FakeSource(), popular = { if (asked++ == 0) listOf(stream("big")) else throw IOException("down") })
        runCurrent()
        advanceTimeBy(61_000)
        runCurrent()
        assertEquals(2, asked)
        assertEquals(FollowingState.NobodyLive(listOf(stream("big"))), vm.state.value)
    }

    @Test
    fun whoIsPopularIsNotAskedWhenSomeoneIsLiveNorNeeded() = test {
        var asked = 0
        val live = viewModel(FakeSource().apply { answers += { listOf(stream("luna")) } }, popular = { asked++; emptyList() })
        runCurrent()
        assertEquals(0, asked)
        assertEquals(FollowingState.Live(listOf(stream("luna"))), live.state.value)
        val without = viewModel(FakeSource(), popular = { throw IOException("down") })
        runCurrent()
        assertEquals("nobody live is still the answer", FollowingState.NobodyLive(emptyList()), without.state.value)
    }

    @Test
    fun unreachableRetriesAfterTenSeconds() = test {
        val source = FakeSource().apply {
            answers += { throw IOException("offline") }
            answers += { listOf(stream("luna")) }
        }
        val vm = viewModel(source)
        runCurrent()
        assertEquals(FollowingState.Unreachable, vm.state.value)

        advanceTimeBy(10_001)

        assertEquals(FollowingState.Live(listOf(stream("luna"))), vm.state.value)
    }

    /** A refresh that fails keeps who is live on show, and Twitch is asked again after ten seconds, not a minute. */
    @Test
    fun aFailedRefreshKeepsTheLiveList() = test {
        val source = FakeSource().apply {
            answers += { listOf(stream("luna")) }
            answers += { throw IOException("down") }
            answers += { listOf(stream("kairo")) }
        }
        val vm = viewModel(source)
        runCurrent()
        advanceTimeBy(60_001)
        assertEquals(2, source.calls)
        assertEquals(FollowingState.Live(listOf(stream("luna"))), vm.state.value)

        advanceTimeBy(10_000)
        assertEquals(FollowingState.Live(listOf(stream("kairo"))), vm.state.value)
    }

    /** A sign-in refused later is not hidden by the list that shows, and nothing is asked any more. */
    @Test
    fun aSignInRefusedLaterWinsOverTheList() = test {
        val account = Account()
        val source = FakeSource().apply {
            answers += { listOf(stream("luna")) }
            answers += { throw TwitchHttpException(200, "no followed channels in the answer") }
        }
        val vm = viewModel(source, account)
        runCurrent()
        account.signedIn = false
        advanceTimeBy(60_001)
        assertEquals(FollowingState.SignedOut, vm.state.value)

        advanceTimeBy(120_000)
        assertEquals(2, source.calls)
    }

    /** Try again while the first request still hangs: its late failure says nothing of the new one. */
    @Test
    fun aLateFailureOfACancelledLoadIsDropped() = test {
        val late = CompletableDeferred<List<LiveStream>>()
        var calls = 0
        val account = Account()
        val vm = viewModel({ if (calls++ == 0) withContext(NonCancellable) { late.await() } else CompletableDeferred<List<LiveStream>>().await() }, account)
        runCurrent()
        vm.retry()
        runCurrent()
        assertEquals(2, calls)

        account.signedIn = false
        late.completeExceptionally(IOException("late"))
        runCurrent()

        assertEquals(FollowingState.Loading, vm.state.value)
    }

    @Test
    fun unauthorizedLeadsToSignIn() = test {
        // After a refused refresh the token store is empty and Twitch answers currentUser:null (a 200), not a 401.
        val source = FakeSource().apply { answers += { throw TwitchHttpException(200, "no followed channels in the answer") } }
        val vm = viewModel(source, Account(signedIn = false))

        runCurrent()

        assertEquals(FollowingState.SignedOut, vm.state.value)
    }

    @Test
    fun refreshesEveryMinute() = test {
        val source = FakeSource()
        viewModel(source)
        runCurrent()
        assertEquals(1, source.calls)

        advanceTimeBy(60_001)

        assertEquals(2, source.calls)
    }

    @Test
    fun remembersOpenedChannel() = test {
        val saved = SavedStateHandle()
        viewModel(FakeSource(), state = saved).opened("luna")

        assertEquals("luna", viewModel(FakeSource(), state = saved).lastOpened)
    }

    @Test
    fun channelsLoadWhenTheirTabOpens() = test {
        val channels = FakeChannels({ listOf(followed("luna")) })
        val vm = viewModel(FakeSource(), channels = channels)
        runCurrent()
        assertEquals("not asked while the Live tab shows", 0, channels.calls)

        vm.select(FollowingTab.Channels)
        assertEquals(Paged.Loading, vm.tabs.value.channels)
        runCurrent()

        assertEquals(ready(listOf(followed("luna"))), vm.tabs.value.channels)
        assertEquals(1, channels.calls)
    }

    @Test
    fun theOrderComesFromTheSettingAndReorders() = test {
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
    }

    @Test
    fun aFailedTabTriesAgainAfterTenSeconds() = test {
        val channels = FakeChannels({ throw IOException("offline") }, { listOf(followed("luna")) })
        val vm = viewModel(FakeSource(), channels = channels)
        vm.select(FollowingTab.Channels)
        runCurrent()
        assertEquals(Paged.Unreachable, vm.tabs.value.channels)

        advanceTimeBy(10_001)

        assertEquals(ready(listOf(followed("luna"))), vm.tabs.value.channels)
    }

    /** Review focus 5: a channel unfollowed from its page leaves the list on return, with no loading in between. */
    @Test
    fun theSelectedTabReloadsQuietlyOnReturn() = test {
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
        assertFalse("no loading while Twitch answers", vm.tabs.value.channels == Paged.Loading)
        assertEquals("the list stays until the answer", listOf("kairo", "luna"), vm.channelLogins())

        answer.complete(listOf(followed("luna")))
        runCurrent()

        assertEquals(listOf("luna"), vm.channelLogins())
    }

    /** A channel unfollowed while another tab showed (from the player, say) leaves the list, with no loading in between. */
    @Test
    fun channelsReloadQuietlyWhenTheirTabIsSelectedAgain() = test {
        val answer = CompletableDeferred<List<FollowedChannel>>()
        val channels = FakeChannels({ listOf(followed("kairo"), followed("luna")) }, { answer.await() })
        val vm = viewModel(FakeSource(), channels = channels)
        vm.select(FollowingTab.Channels)
        runCurrent()

        vm.select(FollowingTab.Live)
        vm.select(FollowingTab.Channels)
        runCurrent()
        assertEquals(2, channels.calls)
        assertEquals("the list stays until the answer", listOf("kairo", "luna"), vm.channelLogins())

        answer.complete(listOf(followed("luna")))
        runCurrent()

        assertEquals(listOf("luna"), vm.channelLogins())
    }

    /** The follows read since the page shows are not read again for it, page after page. */
    @Test
    fun videosReloadQuietlyWhenTheirTabIsSelectedAgain() = test {
        val channels = FakeChannels({ listOf(followed("luna", lastLiveAt = "2026-12-16T20:00:00Z")) })
        val answer = CompletableDeferred<List<Video>>()
        var calls = 0
        val vm = viewModel(FakeSource(), channels = channels, videos = { _, _ -> if (calls++ == 0) listOf(video("v1")) else answer.await() })
        vm.select(FollowingTab.Videos)
        runCurrent()

        vm.select(FollowingTab.Live)
        vm.select(FollowingTab.Videos)
        runCurrent()
        assertEquals(2, calls)
        assertEquals(ready(listOf(video("v1"))), vm.tabs.value.videos)

        answer.complete(listOf(video("v2"), video("v1")))
        runCurrent()

        assertEquals(ready(listOf(video("v2"), video("v1"))), vm.tabs.value.videos)
        assertEquals(1, channels.calls)
    }

    /**
     * Back races the unfollow on a channel's page: Twitch still lists the channel while the unfollow is on its way, and
     * answers without it once it has landed. The channel is never shown again, in flight or after, live or not.
     */
    @Test
    fun aChannelUnfollowedJustBeforeBackIsNotInChannels() = test {
        var landed = false
        val pending = PendingFollows()
        val channels = FakeChannels({ if (landed) listOf(followed("luna")) else listOf(followed("kairo"), followed("luna")) })
        val live = FollowedLiveSource { if (landed) listOf(stream("luna")) else listOf(stream("kairo"), stream("luna")) }
        val vm = viewModel(live, channels = channels, pending = pending)
        vm.select(FollowingTab.Channels)
        runCurrent()
        assertEquals(listOf("kairo", "luna"), vm.channelLogins())
        vm.stop()

        val unfollow = pending.start("kairo")
        vm.start()
        runCurrent()
        assertEquals("in flight", listOf("luna"), vm.channelLogins())
        assertEquals("in flight", FollowingState.Live(listOf(stream("luna"))), vm.state.value)

        landed = true
        unfollow.finish()
        runCurrent()
        assertEquals("landed, and asked again", 3, channels.calls)
        assertEquals(listOf("luna"), vm.channelLogins())
        assertEquals(FollowingState.Live(listOf(stream("luna"))), vm.state.value)
    }

    /** Hidden under the channel's page, Following asks nothing: it loads again when it shows. */
    @Test
    fun anUnfollowThatEndsWhileThePageIsHiddenAsksNothing() = test {
        val pending = PendingFollows()
        val source = FakeSource()
        val channels = FakeChannels({ listOf(followed("luna")) })
        val vm = viewModel(source, channels = channels, pending = pending)
        vm.select(FollowingTab.Channels)
        runCurrent()
        vm.stop()

        pending.start("kairo").finish()
        runCurrent()

        assertEquals(listOf(1, 1), listOf(source.calls, channels.calls))
    }

    @Test
    fun aFailedReloadKeepsTheChannels() = test {
        val channels = FakeChannels({ listOf(followed("luna")) }, { throw IOException("down") })
        val vm = viewModel(FakeSource(), channels = channels)
        vm.select(FollowingTab.Channels)
        runCurrent()

        vm.stop()
        vm.start()
        runCurrent()

        assertEquals(2, channels.calls)
        assertEquals(listOf("luna"), vm.channelLogins())
    }

    @Test
    fun theTabIsSaved() = test {
        val saved = SavedStateHandle()
        viewModel(FakeSource(), state = saved).select(FollowingTab.Channels)

        val channels = FakeChannels({ listOf(followed("luna")) })
        val again = viewModel(FakeSource(), state = saved, channels = channels)
        runCurrent()

        assertEquals(FollowingTab.Channels, again.tabs.value.tab)
        assertEquals("its list loads at once", ready(listOf(followed("luna"))), again.tabs.value.channels)
    }

    @Test
    fun videosAskTheThirtyMostRecentlyLive() = test {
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
        assertEquals(Paged.Loading, vm.tabs.value.videos)
        runCurrent()

        assertEquals(30, asked?.first?.size)
        assertEquals(recentlyLive(followedChannels), asked?.first)
        assertEquals(5, asked?.second)
        assertEquals(ready(listOf(video("v1"), video("v2"))), vm.tabs.value.videos)
        assertEquals("the channels came with them", 41, (vm.tabs.value.channels as Paged.Ready).items.size)
        assertEquals(mapOf("v1" to 0.5f), vm.tabs.value.watched)
    }

    @Test
    fun noChannelsMeansNoVideos() = test {
        var asked = 0
        val vm = viewModel(FakeSource(), videos = { _, _ -> asked++; emptyList() })
        vm.select(FollowingTab.Videos)
        runCurrent()

        assertEquals(Paged.Empty, vm.tabs.value.videos)
        assertEquals(0, asked)
    }

    @Test
    fun aFailedVideosTabTriesAgainAfterTenSeconds() = test {
        var calls = 0
        val vm = viewModel(
            FakeSource(), channels = FakeChannels({ listOf(followed("luna", lastLiveAt = "2026-12-16T20:00:00Z")) }),
            videos = { _, _ -> if (calls++ == 0) throw IOException("offline") else listOf(video("v1")) },
        )
        vm.select(FollowingTab.Videos)
        runCurrent()
        assertEquals(Paged.Unreachable, vm.tabs.value.videos)

        advanceTimeBy(10_001)

        assertEquals(ready(listOf(video("v1"))), vm.tabs.value.videos)
    }

    /** Whether the follows or the videos themselves fail to load again, the videos stay. */
    @Test
    fun aFailedReloadKeepsTheVideos() = test {
        var followsFail = false
        var videosFail = false
        val vm = viewModel(
            FakeSource(),
            channels = FakeChannels({ if (followsFail) throw IOException("down") else listOf(followed("luna", lastLiveAt = "2026-12-16T20:00:00Z")) }),
            videos = { _, _ -> if (videosFail) throw IOException("down") else listOf(video("v1")) },
        )
        vm.select(FollowingTab.Videos)
        runCurrent()

        videosFail = true
        vm.stop()
        vm.start()
        runCurrent()
        assertEquals(ready(listOf(video("v1"))), vm.tabs.value.videos)

        followsFail = true
        vm.stop()
        vm.start()
        runCurrent()
        assertEquals(ready(listOf(video("v1"))), vm.tabs.value.videos)
    }

    /** Back from a video, its bar moves at once, from what is saved on the TV. */
    @Test
    fun theBarsAreReadAgainOnReturnBeforeTwitchAnswers() = test {
        var savedMs = 60_000L
        var calls = 0
        val answer = CompletableDeferred<List<Video>>()
        val vm = viewModel(
            FakeSource(),
            channels = FakeChannels({ listOf(followed("luna", lastLiveAt = "2026-12-16T20:00:00Z")) }),
            videos = { _, _ -> if (calls++ == 0) listOf(video("v1")) else answer.await() },
            positions = object : ResumePositions {
                override suspend fun get(videoId: String): Long = savedMs
                override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
            },
        )
        vm.select(FollowingTab.Videos)
        runCurrent()
        assertEquals(mapOf("v1" to 0.1f), vm.tabs.value.watched)

        vm.stop()
        savedMs = 300_000
        vm.start()
        runCurrent()
        assertEquals("Twitch is still asked", 2, calls)
        assertEquals(mapOf("v1" to 0.5f), vm.tabs.value.watched)

        // The player may still be saving as the page shows: the same videos again read the bars once more.
        savedMs = 360_000
        answer.complete(listOf(video("v1")))
        runCurrent()
        assertEquals(mapOf("v1" to 0.6f), vm.tabs.value.watched)
    }
}
