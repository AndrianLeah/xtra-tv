package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.FollowStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class FollowToggleTest {
    private class FakeSource : FollowSource {
        var status = CompletableDeferred<FollowStatus?>()
        var follows = mutableListOf<CompletableDeferred<Boolean>>()
        var unfollows = mutableListOf<CompletableDeferred<Boolean>>()
        override suspend fun followStatus(login: String): FollowStatus? = status.await()
        override suspend fun follow(channelId: String): Boolean =
            CompletableDeferred<Boolean>().also { follows += it }.await()
        override suspend fun unfollow(channelId: String): Boolean =
            CompletableDeferred<Boolean>().also { unfollows += it }.await()
    }

    private val scope = TestScope(StandardTestDispatcher())
    private val source = FakeSource()
    private val toggle = FollowToggle(source, scope)

    private fun shown(followed: Boolean, working: Boolean = false, failed: Boolean = false) =
        FollowState.Shown("1", followed, working, failed)

    private fun loaded(followed: Boolean) {
        toggle.load("login")
        scope.runCurrent()
        source.status.complete(FollowStatus("1", own = false, followed = followed))
        scope.runCurrent()
    }

    @Test
    fun loadShowsTheState() {
        toggle.load("login")
        scope.runCurrent()
        assertEquals(FollowState.Hidden, toggle.state.value)
        source.status.complete(FollowStatus("1", own = false, followed = true))
        scope.runCurrent()
        assertEquals(shown(followed = true), toggle.state.value)
    }

    @Test
    fun ownChannelIsHidden() {
        toggle.load("login")
        source.status.complete(FollowStatus("1", own = true, followed = false))
        scope.runCurrent()
        assertEquals(FollowState.Hidden, toggle.state.value)
    }

    @Test
    fun nobodySignedInIsHidden() {
        toggle.load("login")
        source.status.complete(null)
        scope.runCurrent()
        assertEquals(FollowState.Hidden, toggle.state.value)
    }

    @Test
    fun anUnansweredStatusIsHidden() {
        toggle.load("login")
        source.status.completeExceptionally(IOException("down"))
        scope.runCurrent()
        assertEquals(FollowState.Hidden, toggle.state.value)
    }

    @Test
    fun followShowsFollowedAtOnce() {
        loaded(followed = false)
        toggle.follow()
        assertEquals(shown(followed = true, working = true), toggle.state.value)
    }

    @Test
    fun aFollowThatSucceedsStopsWorking() {
        loaded(followed = false)
        toggle.follow()
        scope.runCurrent()
        source.follows.single().complete(true)
        scope.runCurrent()
        assertEquals(shown(followed = true), toggle.state.value)
    }

    @Test
    fun aRefusedFollowFailsThenGoesBack() {
        loaded(followed = false)
        toggle.follow()
        scope.runCurrent()
        source.follows.single().complete(false)
        scope.runCurrent()
        assertEquals(shown(followed = false, failed = true), toggle.state.value)
        scope.advanceTimeBy(5_000)
        scope.runCurrent()
        assertEquals(shown(followed = false), toggle.state.value)
    }

    @Test
    fun anExceptionIsAFailure() {
        loaded(followed = false)
        toggle.follow()
        scope.runCurrent()
        source.follows.single().completeExceptionally(IOException("down"))
        scope.runCurrent()
        assertEquals(shown(followed = false, failed = true), toggle.state.value)
    }

    @Test
    fun pressesWhileWorkingAreIgnored() {
        loaded(followed = false)
        toggle.follow()
        toggle.follow()
        toggle.unfollow()
        scope.runCurrent()
        assertEquals(1, source.follows.size)
        assertEquals(0, source.unfollows.size)
        assertEquals(shown(followed = true, working = true), toggle.state.value)
    }

    @Test
    fun aRetryAfterAFailedUnfollowDoesNotAsk() {
        loaded(followed = true)
        toggle.unfollow()
        scope.runCurrent()
        source.unfollows.single().complete(false)
        scope.runCurrent()
        assertEquals(shown(followed = true, failed = true), toggle.state.value)
        toggle.retry()
        scope.runCurrent()
        assertEquals(shown(followed = false, working = true), toggle.state.value)
        assertEquals(2, source.unfollows.size)
    }

    @Test
    fun aRetryCancelsTheWayBack() {
        loaded(followed = false)
        toggle.follow()
        scope.runCurrent()
        source.follows.single().complete(false)
        scope.runCurrent()
        scope.advanceTimeBy(2_000)
        toggle.retry()
        scope.runCurrent()
        scope.advanceTimeBy(10_000)
        scope.runCurrent()
        assertEquals(shown(followed = true, working = true), toggle.state.value)
    }
}
