package io.github.andrianleah.xtratv.feature.following

import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Paged
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class RefreshingListTest {
    private var asked = 0

    /** A list that is given [answers] in turn, the last one again once they run out. */
    private fun TestScope.list(vararg answers: suspend () -> List<String>, everyMs: Long? = null) =
        RefreshingList(backgroundScope, everyMs) { answers[asked++.coerceAtMost(answers.lastIndex)]() }

    private fun ready(vararg items: String) = Paged.Ready(items.toList(), More.End)

    @Test
    fun itAsksWhenStartedAndOnlyOnce() = runTest {
        val list = list({ listOf("a", "b") })
        runCurrent()
        assertEquals("not before it is started", 0, asked)
        assertEquals(Paged.Loading, list.state.value)

        list.start()
        advanceTimeBy(600_000)

        assertEquals(ready("a", "b"), list.state.value)
        assertEquals(1, asked)
    }

    @Test
    fun noItemsIsEmpty() = runTest {
        val list = list({ emptyList() })
        list.start()
        runCurrent()
        assertEquals(Paged.Empty, list.state.value)
    }

    @Test
    fun aFailureIsTriedAgainAfterTenSeconds() = runTest {
        val list = list({ throw IOException("down") }, { listOf("a") })
        list.start()
        advanceTimeBy(9_999)
        assertEquals(Paged.Unreachable, list.state.value)

        advanceTimeBy(2)

        assertEquals(ready("a"), list.state.value)
    }

    @Test
    fun aListThatRefreshesAsksAgainEachTime() = runTest {
        val list = list({ listOf("a") }, { listOf("b") }, { throw IOException("down") }, { listOf("c") }, everyMs = 60_000)
        list.start()
        runCurrent()
        assertEquals(ready("a"), list.state.value)
        advanceTimeBy(60_001)
        assertEquals(ready("b"), list.state.value)
        advanceTimeBy(60_000)
        assertEquals("the third one failed", 3, asked)
        advanceTimeBy(10_000)
        assertEquals("sooner after a failure", ready("c"), list.state.value)
    }

    @Test
    fun whatShowsStaysWhileTwitchIsAsked() = runTest {
        val second = CompletableDeferred<List<String>>()
        val list = list({ listOf("a") }, { second.await() })
        list.start()
        runCurrent()

        list.start()
        runCurrent()
        assertEquals(2, asked)
        assertEquals(ready("a"), list.state.value)

        second.complete(listOf("b"))
        runCurrent()
        assertEquals(ready("b"), list.state.value)
    }

    @Test
    fun aFailureGivesWayToLoadingOnlyWhenStartingOver() = runTest {
        val list = list({ throw IOException("down") }, { CompletableDeferred<List<String>>().await() })
        list.start()
        runCurrent()

        list.stop()
        list.start()
        runCurrent()
        assertEquals(Paged.Unreachable, list.state.value)

        list.stop()
        list.start(startOver = true)
        runCurrent()
        assertEquals(Paged.Loading, list.state.value)
    }

    @Test
    fun startedTwiceItAsksOnce() = runTest {
        val list = list({ CompletableDeferred<List<String>>().await() })
        list.start()
        list.start()
        runCurrent()
        assertEquals(1, asked)
    }

    @Test
    fun aStoppedListAsksNoMore() = runTest {
        val list = list({ listOf("a") }, everyMs = 60_000)
        list.start()
        runCurrent()
        list.stop()
        advanceTimeBy(600_000)
        assertEquals(1, asked)
        assertEquals(ready("a"), list.state.value)
    }

    /** The Videos tab asks for the channels itself: they show in their own tab too. */
    @Test
    fun refreshShowsTheAnswerAndGivesItBack() = runTest {
        val list = list({ listOf("a") })
        assertEquals(listOf("a"), list.refresh())
        assertEquals(ready("a"), list.state.value)
    }

    /** Twitch not answering is not a reason to empty the page. */
    @Test
    fun aFailedRefreshKeepsWhatShows() = runTest {
        val some = list({ listOf("a") }, { throw IOException("down") })
        some.start()
        runCurrent()
        some.start()
        runCurrent()
        assertEquals(2, asked)
        assertEquals(ready("a"), some.state.value)

        asked = 0
        val none = list({ emptyList() }, { throw IOException("down") })
        none.start()
        runCurrent()
        none.start()
        runCurrent()
        assertEquals(2, asked)
        assertEquals(Paged.Empty, none.state.value)
    }

    /** A blocking call that was cancelled may still answer, or fail, late. */
    @Test
    fun aLateFailureOfACancelledLoadIsDropped() = runTest {
        val late = CompletableDeferred<List<String>>()
        val list = list({ withContext(NonCancellable) { late.await() } }, { CompletableDeferred<List<String>>().await() })
        list.start()
        runCurrent()
        list.stop()
        list.start()
        runCurrent()

        late.completeExceptionally(IOException("late"))
        runCurrent()

        assertEquals("the new one is still asked", Paged.Loading, list.state.value)
    }

    @Test
    fun aLateAnswerOfACancelledLoadIsDropped() = runTest {
        val late = CompletableDeferred<List<String>>()
        val list = list({ withContext(NonCancellable) { late.await() } }, { listOf("new") })
        list.start()
        runCurrent()
        list.stop()
        list.start()
        runCurrent()

        late.complete(listOf("old"))
        runCurrent()

        assertEquals(ready("new"), list.state.value)
    }
}
