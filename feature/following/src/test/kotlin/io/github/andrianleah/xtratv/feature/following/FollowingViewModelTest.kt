package io.github.andrianleah.xtratv.feature.following

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.twitch.FollowedLiveSource
import io.github.andrianleah.xtratv.core.twitch.PopularLiveSource
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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
        override suspend fun refreshed(): AuthToken? = null
        override suspend fun save(token: AuthToken) = Unit
        override suspend fun clear() = Unit
        override fun signedIn() = signedIn
    }

    private fun viewModel(source: FollowedLiveSource, tokens: TokenStore = FakeTokens(), state: SavedStateHandle = SavedStateHandle(), popular: PopularLiveSource = PopularLiveSource { emptyList() }): FollowingViewModel =
        FollowingViewModel(source, popular, tokens, state).also { created += it }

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

    /** The page is not left empty: who is popular now, asked once while nobody is live. */
    @Test
    fun nobodyLiveBringsWhoIsPopular() = runTest(dispatcher) {
        var asked = 0
        val vm = viewModel(FakeSource(), popular = { asked++; listOf(stream("big")) })
        runCurrent()
        assertEquals(FollowingState.NobodyLive(listOf(stream("big"))), vm.state.value)
        advanceTimeBy(61_000)
        runCurrent()
        assertEquals(FollowingState.NobodyLive(listOf(stream("big"))), vm.state.value)
        assertEquals(1, asked)
        stop()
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
}
