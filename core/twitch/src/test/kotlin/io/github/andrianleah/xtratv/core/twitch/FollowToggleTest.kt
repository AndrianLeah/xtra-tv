package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.FollowPhase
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
        var statuses = 0
        var follows = mutableListOf<CompletableDeferred<Boolean>>()
        var unfollows = mutableListOf<CompletableDeferred<Boolean>>()
        override suspend fun followStatus(name: String): FollowStatus? { statuses++; return status.await() }
        var answered = 0
        override suspend fun follow(id: String): Boolean =
            CompletableDeferred<Boolean>().also { follows += it }.await().also { answered++ }
        override suspend fun unfollow(id: String): Boolean =
            CompletableDeferred<Boolean>().also { unfollows += it }.await().also { answered++ }
    }

    private val scope = TestScope(StandardTestDispatcher())
    private val source = FakeSource()
    private val toggle = FollowToggle(source, scope, scope)

    private fun shown(followed: Boolean, phase: FollowPhase = FollowPhase.Settled) = FollowState.Shown("1", followed, phase)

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
        assertEquals(shown(followed = true, phase = FollowPhase.Working), toggle.state.value)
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
        assertEquals(shown(followed = false, phase = FollowPhase.Failed), toggle.state.value)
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
        assertEquals(shown(followed = false, phase = FollowPhase.Failed), toggle.state.value)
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
        assertEquals(shown(followed = true, phase = FollowPhase.Working), toggle.state.value)
    }

    @Test
    fun aRetryAfterAFailedUnfollowDoesNotAsk() {
        loaded(followed = true)
        toggle.unfollow()
        scope.runCurrent()
        source.unfollows.single().complete(false)
        scope.runCurrent()
        assertEquals(shown(followed = true, phase = FollowPhase.Failed), toggle.state.value)
        toggle.retry()
        scope.runCurrent()
        assertEquals(shown(followed = false, phase = FollowPhase.Working), toggle.state.value)
        assertEquals(2, source.unfollows.size)
    }

    /** Try again that works is over: the button says what Twitch has, no longer Try again, and a refresh is asked again. */
    @Test
    fun aRetryThatWorksSettles() {
        loaded(followed = false)
        toggle.follow()
        scope.runCurrent()
        source.follows.single().complete(false)
        scope.runCurrent()
        toggle.retry()
        scope.runCurrent()
        source.follows.last().complete(true)
        scope.runCurrent()
        assertEquals(shown(followed = true), toggle.state.value)
        toggle.refresh("login")
        scope.runCurrent()
        assertEquals(2, source.statuses)
    }

    /** Refused twice: Try again shows for its time again, then goes. */
    @Test
    fun aRetryThatFailsGoesBackToo() {
        loaded(followed = false)
        toggle.follow()
        scope.runCurrent()
        source.follows.single().complete(false)
        scope.runCurrent()
        toggle.retry()
        scope.runCurrent()
        source.follows.last().complete(false)
        scope.runCurrent()
        assertEquals(shown(followed = false, phase = FollowPhase.Failed), toggle.state.value)
        scope.advanceTimeBy(5_000)
        scope.runCurrent()
        assertEquals(shown(followed = false), toggle.state.value)
    }

    /** Ignored while Twitch answers, so a quick second press never asks to unfollow; else retry, ask, or follow. */
    @Test
    fun whatAPressDoes() {
        assertEquals(FollowPress.Ignore, shown(followed = true, phase = FollowPhase.Working).pressed())
        assertEquals(FollowPress.Ignore, shown(followed = false, phase = FollowPhase.Working).pressed())
        assertEquals(FollowPress.Retry, shown(followed = true, phase = FollowPhase.Failed).pressed())
        assertEquals(FollowPress.Retry, shown(followed = false, phase = FollowPhase.Failed).pressed())
        assertEquals(FollowPress.Ask, shown(followed = true).pressed())
        assertEquals(FollowPress.Follow, shown(followed = false).pressed())
    }

    /** A press does what [pressed] says, the same on a channel page, a category's and in the player: one callback, or none. */
    @Test
    fun pressCallsTheRightCallback() {
        fun called(state: FollowState.Shown): List<String> = buildList {
            state.press(onFollow = { add("follow") }, onAsk = { add("ask") }, onRetry = { add("retry") })
        }
        assertEquals(listOf("follow"), called(shown(followed = false)))
        assertEquals(listOf("ask"), called(shown(followed = true)))
        assertEquals(listOf("retry"), called(shown(followed = true, phase = FollowPhase.Failed)))
        assertEquals(emptyList<String>(), called(shown(followed = true, phase = FollowPhase.Working)))
    }

    /** The next status question waits for an answer of its own. */
    private fun nextStatus() = CompletableDeferred<FollowStatus?>().also { source.status = it }

    /** Back on the page after a follow elsewhere: the button never hides while Twitch is asked, and a blip keeps it. */
    @Test
    fun aRefreshKeepsTheButtonShown() {
        loaded(followed = false)
        nextStatus()
        toggle.refresh("login")
        scope.runCurrent()
        assertEquals(shown(followed = false), toggle.state.value)
        source.status.complete(FollowStatus("1", own = false, followed = true))
        scope.runCurrent()
        assertEquals(shown(followed = true), toggle.state.value)

        nextStatus().completeExceptionally(IOException("down"))
        toggle.refresh("login")
        scope.runCurrent()
        nextStatus().complete(null)
        toggle.refresh("login")
        scope.runCurrent()
        nextStatus().complete(FollowStatus("1", own = true, followed = false))
        toggle.refresh("login")
        scope.runCurrent()
        assertEquals(5, source.statuses)
        assertEquals(shown(followed = true), toggle.state.value)
    }

    /** The status did not load when the page opened: asked again, Follow shows when Twitch allows it. */
    @Test
    fun aRefreshShowsAHiddenButton() {
        toggle.load("login")
        source.status.completeExceptionally(IOException("down"))
        scope.runCurrent()
        assertEquals(FollowState.Hidden, toggle.state.value)

        nextStatus().complete(FollowStatus("1", own = true, followed = false))
        toggle.refresh("login")
        scope.runCurrent()
        assertEquals(FollowState.Hidden, toggle.state.value)

        nextStatus()
        toggle.refresh("login")
        scope.runCurrent()
        assertEquals(FollowState.Hidden, toggle.state.value)
        source.status.complete(FollowStatus("1", own = false, followed = true))
        scope.runCurrent()
        assertEquals(shown(followed = true), toggle.state.value)
    }

    /** A press in flight, a failure on show or a question already asked: a refresh asks nothing and changes nothing. */
    @Test
    fun aRefreshWhileWorkingDoesNothing() {
        toggle.load("login")
        toggle.refresh("login")
        scope.runCurrent()
        assertEquals(1, source.statuses)
        source.status.complete(FollowStatus("1", own = false, followed = false))
        scope.runCurrent()

        toggle.follow()
        scope.runCurrent()
        toggle.refresh("login")
        scope.runCurrent()
        assertEquals(1, source.statuses)
        assertEquals(shown(followed = true, phase = FollowPhase.Working), toggle.state.value)

        source.follows.single().complete(false)
        scope.runCurrent()
        toggle.refresh("login")
        scope.runCurrent()
        assertEquals(1, source.statuses)
        assertEquals(shown(followed = false, phase = FollowPhase.Failed), toggle.state.value)
    }

    /** A press while Twitch is asked again wins: the answer that comes after it changes nothing. */
    @Test
    fun aPressDuringARefreshWins() {
        loaded(followed = false)
        nextStatus()
        toggle.refresh("login")
        scope.runCurrent()
        toggle.follow()
        source.status.complete(FollowStatus("1", own = false, followed = false))
        scope.runCurrent()
        assertEquals(shown(followed = true, phase = FollowPhase.Working), toggle.state.value)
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
        assertEquals(shown(followed = true, phase = FollowPhase.Working), toggle.state.value)
    }

    /** The unfollow is told to [PendingFollows] by the name asked, until Twitch answers, and never for a follow. */
    @Test
    fun anUnfollowIsPendingUntilTwitchAnswers() {
        val pending = PendingFollows()
        val withPending = FollowToggle(source, scope, scope, pending = pending)
        withPending.load("Chess")
        scope.runCurrent()
        source.status.complete(FollowStatus("1", own = false, followed = true))
        scope.runCurrent()

        withPending.unfollow()
        scope.runCurrent()
        assertEquals(setOf("Chess"), pending.names())
        assertEquals(0, pending.settled.value)

        source.unfollows.single().complete(true)
        scope.runCurrent()
        assertEquals(emptySet<String>(), pending.names())
        assertEquals(1, pending.settled.value)

        withPending.follow()
        scope.runCurrent()
        assertEquals(emptySet<String>(), pending.names())
    }

    /** A follow is not pending, but a list that loaded while it was on its way asks again when it ends: Back may have raced it. */
    @Test
    fun aFinishedFollowSettlesPendingFollowsToo() {
        val pending = PendingFollows()
        val withPending = FollowToggle(source, scope, scope, pending = pending)
        withPending.load("Chess")
        scope.runCurrent()
        source.status.complete(FollowStatus("1", own = false, followed = false))
        scope.runCurrent()

        withPending.follow()
        scope.runCurrent()
        assertEquals(emptySet<String>(), pending.names())
        assertEquals(0, pending.settled.value)

        source.follows.single().complete(true)
        scope.runCurrent()
        assertEquals(1, pending.settled.value)
    }

    /** The screen goes (its scope is cancelled) with the request on its way: Twitch still gets it. */
    @Test
    fun aFollowFinishesWhenTheScreenGoes() {
        val job = kotlinx.coroutines.Job()
        val screen = TestScope(StandardTestDispatcher(scope.testScheduler) + job)
        val app = TestScope(StandardTestDispatcher(scope.testScheduler))
        val gone = FollowToggle(source, screen, app)
        gone.load("login")
        screen.runCurrent()
        source.status.complete(FollowStatus("1", own = false, followed = false))
        screen.runCurrent()
        gone.follow()
        screen.runCurrent()
        assertEquals(1, source.follows.size)

        job.cancel()
        screen.runCurrent()
        source.follows.single().complete(true)
        app.runCurrent()
        assertEquals(1, source.answered)
    }

    /** An unfollow is pending until Twitch answers, whatever the answer: not for the 5 s the failure shows. */
    @Test
    fun aRefusedUnfollowEndsWhenTwitchAnswersNotWhenTheFailureStopsShowing() {
        val pending = PendingFollows()
        val withPending = FollowToggle(source, scope, scope, pending = pending)
        withPending.load("Chess")
        scope.runCurrent()
        source.status.complete(FollowStatus("1", own = false, followed = true))
        scope.runCurrent()
        withPending.unfollow()
        scope.runCurrent()
        assertEquals(setOf("Chess"), pending.names())

        source.unfollows.single().complete(false)
        scope.runCurrent()
        assertEquals(FollowState.Shown("1", followed = true, phase = FollowPhase.Failed), withPending.state.value)
        assertEquals(emptySet<String>(), pending.names())
        assertEquals(1, pending.settled.value)
    }

    /** The application's scope ends with the request in it: nothing stays pending for ever. */
    @Test
    fun anUnfollowDroppedWithTheApplicationIsNotPendingForEver() {
        val pending = PendingFollows()
        val job = kotlinx.coroutines.Job()
        val app = TestScope(StandardTestDispatcher(scope.testScheduler) + job)
        val withPending = FollowToggle(source, scope, app, pending = pending)
        withPending.load("Chess")
        scope.runCurrent()
        source.status.complete(FollowStatus("1", own = false, followed = true))
        scope.runCurrent()
        withPending.unfollow()
        scope.runCurrent()
        assertEquals(setOf("Chess"), pending.names())

        job.cancel()
        app.runCurrent()
        assertEquals(emptySet<String>(), pending.names())
    }
}
