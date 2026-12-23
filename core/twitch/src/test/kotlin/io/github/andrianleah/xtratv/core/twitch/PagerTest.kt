package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Paged
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import org.junit.Assert.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class PagerTest {
    private class Fake(private val answers: MutableList<suspend () -> Page<String>>) {
        val cursors = mutableListOf<String?>()
        suspend fun fetch(cursor: String?): Page<String> {
            cursors += cursor
            return answers.removeAt(0)()
        }
    }

    private fun TestScope.pager(vararg answers: suspend () -> Page<String>): Pair<Pager<String>, Fake> {
        val fake = Fake(answers.toMutableList())
        return Pager(backgroundScope, { it }, { now }, fake::fetch) to fake
    }

    /** The time the pagers read. */
    private var now = 0L

    private fun page(vararg items: String, next: String? = null): suspend () -> Page<String> = { Page(items.toList(), next) }

    @Test
    fun theFirstPageIsReady() = runTest {
        val (pager, _) = pager(page("a", "b", next = "c1"))
        assertEquals(Paged.Loading, pager.state.value)
        pager.load()
        runCurrent()
        assertEquals(Paged.Ready(listOf("a", "b"), More.Idle), pager.state.value)
    }

    @Test
    fun anEmptyFirstPageIsEmpty() = runTest {
        val (pager, _) = pager(page())
        pager.load()
        runCurrent()
        assertEquals(Paged.Empty, pager.state.value)
    }

    @Test
    fun aFailedFirstPageIsUnreachable() = runTest {
        val (pager, _) = pager({ error("down") })
        pager.load()
        runCurrent()
        assertEquals(Paged.Unreachable, pager.state.value)
    }

    @Test
    fun moreAppendsTheNextPage() = runTest {
        val (pager, fake) = pager(page("a", next = "c1"), page("b", next = "c2"))
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()
        assertEquals(listOf(null, "c1"), fake.cursors)
        assertEquals(Paged.Ready(listOf("a", "b"), More.Idle), pager.state.value)
    }

    @Test
    fun repeatsAreDropped() = runTest {
        val (pager, _) = pager(page("a", "b", next = "c1"), page("b", "c", next = "c2"))
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()
        assertEquals(Paged.Ready(listOf("a", "b", "c"), More.Idle), pager.state.value)
    }

    @Test
    fun theLastPageEnds() = runTest {
        val (pager, fake) = pager(page("a", next = null))
        pager.load()
        runCurrent()
        assertEquals(Paged.Ready(listOf("a"), More.End), pager.state.value)
        pager.more()
        runCurrent()
        assertEquals(listOf<String?>(null), fake.cursors)
    }

    @Test
    fun aBlankCursorEnds() = runTest {
        val (pager, _) = pager(page("a", next = " "))
        pager.load()
        runCurrent()
        assertEquals(Paged.Ready(listOf("a"), More.End), pager.state.value)
    }

    @Test
    fun anEmptyPageEnds() = runTest {
        val (pager, _) = pager(page("a", next = "c1"), page(next = "c2"))
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()
        assertEquals(Paged.Ready(listOf("a"), More.End), pager.state.value)
    }

    @Test
    fun theSameCursorEnds() = runTest {
        val (pager, _) = pager(page("a", next = "c1"), page("b", next = "c1"))
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()
        assertEquals(Paged.Ready(listOf("a", "b"), More.End), pager.state.value)
    }

    @Test
    fun aFailedNextPageKeepsTheItems() = runTest {
        val (pager, _) = pager(page("a", next = "c1"), { error("down") })
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()
        assertEquals(Paged.Ready(listOf("a"), More.Failed), pager.state.value)
    }

    @Test
    fun retryAsksTheFailedPageAgain() = runTest {
        val (pager, fake) = pager(page("a", next = "c1"), { error("down") }, page("b"))
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()
        pager.retry()
        runCurrent()
        assertEquals(listOf(null, "c1", "c1"), fake.cursors)
        assertEquals(Paged.Ready(listOf("a", "b"), More.End), pager.state.value)
    }

    @Test
    fun retryAfterUnreachableLoadsAgain() = runTest {
        val (pager, _) = pager({ error("down") }, page("a"))
        pager.load()
        runCurrent()
        pager.retry()
        runCurrent()
        assertEquals(Paged.Ready(listOf("a"), More.End), pager.state.value)
    }

    @Test
    fun moreWhileLoadingAsksOnce() = runTest {
        val gate = CompletableDeferred<Page<String>>()
        val (pager, fake) = pager(page("a", next = "c1"), { gate.await() })
        pager.load()
        runCurrent()
        pager.more()
        pager.more()
        runCurrent()
        assertEquals(Paged.Ready(listOf("a"), More.Loading), pager.state.value)
        assertEquals(listOf(null, "c1"), fake.cursors)
        gate.complete(Page(listOf("b"), null))
        runCurrent()
        assertEquals(Paged.Ready(listOf("a", "b"), More.End), pager.state.value)
    }

    @Test
    fun aNewLoadDropsTheOldAnswer() = runTest {
        val slow = CompletableDeferred<Page<String>>()
        val (pager, _) = pager({ slow.await() }, page("new"))
        pager.load()
        runCurrent()
        pager.load()
        runCurrent()
        slow.complete(Page(listOf("old"), null))
        runCurrent()
        assertEquals(Paged.Ready(listOf("new"), More.End), pager.state.value)
    }

    @Test
    fun aLoadCancelsTheNextPage() = runTest {
        val slow = CompletableDeferred<Page<String>>()
        val (pager, _) = pager(page("a", next = "c1"), { slow.await() }, page("z"))
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()
        pager.load()
        runCurrent()
        slow.complete(Page(listOf("late"), null))
        runCurrent()
        assertEquals(Paged.Ready(listOf("z"), More.End), pager.state.value)
    }

    // Like GqlClient.post: the blocking call goes on after a cancel and its failure still comes back.
    private fun TestScope.stubborn(late: CompletableDeferred<Page<String>>): suspend () -> Page<String> = {
        withContext(StandardTestDispatcher(testScheduler)) { withContext(NonCancellable) { late.await() } }
    }

    @Test
    fun aLateFailureOfAnOldLoadIsDropped() = runTest {
        val late = CompletableDeferred<Page<String>>()
        val (pager, _) = pager(stubborn(late), page("new"))
        pager.load()
        runCurrent()
        pager.load()
        runCurrent()
        late.completeExceptionally(IOException("late"))
        runCurrent()
        assertEquals(Paged.Ready(listOf("new"), More.End), pager.state.value)
    }

    @Test
    fun aLateFailureOfAnOldNextPageIsDropped() = runTest {
        val late = CompletableDeferred<Page<String>>()
        val (pager, _) = pager(page("a", next = "c1"), stubborn(late), page("new"))
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()
        pager.load()
        runCurrent()
        late.completeExceptionally(IOException("late"))
        runCurrent()
        assertEquals(Paged.Ready(listOf("new"), More.End), pager.state.value)
    }

    /** An old list asked again: what shows stays until the answer, which then starts it over, its next page after the new cursor. */
    @Test
    fun aRefreshKeepsTheItemsUntilTheAnswer() = runTest {
        val answer = CompletableDeferred<Page<String>>()
        val (pager, fake) = pager(page("a", "b", next = "c1"), { answer.await() }, page("d"))
        pager.load()
        runCurrent()

        now = 1_001
        pager.refresh(ageMs = 1_000)
        runCurrent()
        assertEquals(listOf<String?>(null, null), fake.cursors)
        assertEquals(Paged.Ready(listOf("a", "b"), More.Idle), pager.state.value)

        answer.complete(Page(listOf("b", "c"), "n1"))
        runCurrent()
        assertEquals(Paged.Ready(listOf("b", "c"), More.Idle), pager.state.value)
        pager.more()
        runCurrent()
        assertEquals(listOf(null, null, "n1"), fake.cursors)
        assertEquals(Paged.Ready(listOf("b", "c", "d"), More.End), pager.state.value)
    }

    /** Two pages were loaded: both are asked again before the list changes, so the card opened on the second keeps its place. */
    @Test
    fun aRefreshGoesAsFarAsTheListWas() = runTest {
        val (pager, fake) = pager(page("a", "b", next = "c1"), page("c", "d", next = "c2"), page("a", "x", next = "n1"), page("c", "d", next = "n2"))
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()

        now = 1_001
        pager.refresh(ageMs = 1_000)
        runCurrent()
        assertEquals(listOf(null, "c1", null, "n1"), fake.cursors)
        assertEquals(Paged.Ready(listOf("a", "x", "c", "d"), More.Idle), pager.state.value)
    }

    @Test
    fun aYoungListIsNotAskedAgain() = runTest {
        val (pager, fake) = pager(page("a"), page("b"), page("c"))
        pager.refresh(ageMs = 0)
        runCurrent()
        assertEquals("a list never loaded has nothing to refresh", emptyList<String?>(), fake.cursors)

        now = 5_000
        pager.load()
        runCurrent()
        now = 6_000
        pager.refresh(ageMs = 1_000)
        runCurrent()
        assertEquals(1, fake.cursors.size)

        now = 6_001
        pager.refresh(ageMs = 1_000)
        runCurrent()
        assertEquals(Paged.Ready(listOf("b"), More.End), pager.state.value)

        pager.refresh(ageMs = 1_000)
        runCurrent()
        assertEquals("the new list is young", 2, fake.cursors.size)
    }

    @Test
    fun aFailedRefreshKeepsTheList() = runTest {
        val (pager, fake) = pager(page("a", next = "c1"), { error("down") }, page("b"))
        pager.load()
        runCurrent()
        now = 1_001
        pager.refresh(ageMs = 1_000)
        runCurrent()
        assertEquals(Paged.Ready(listOf("a"), More.Idle), pager.state.value)

        pager.more()
        runCurrent()
        assertEquals("the old cursor still leads on", listOf(null, null, "c1"), fake.cursors)
        assertEquals(Paged.Ready(listOf("a", "b"), More.End), pager.state.value)
    }

    /** Try again under the list may have the focus: a refresh would take it away, so the list waits for the press, however old. */
    @Test
    fun noRefreshWhileTryAgainIsOffered() = runTest {
        val (pager, fake) = pager(page("a", next = "c1"), { error("down") }, page("b", next = "c2"), page("z"))
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()
        now = 1_001
        pager.refresh(ageMs = 1_000)
        runCurrent()
        assertEquals(listOf(null, "c1"), fake.cursors)
        assertEquals(Paged.Ready(listOf("a"), More.Failed), pager.state.value)

        pager.retry()
        runCurrent()
        assertEquals(Paged.Ready(listOf("a", "b"), More.Idle), pager.state.value)
        pager.refresh(ageMs = 1_000)
        runCurrent()
        assertEquals("once the page is there the list is as old as it was", Paged.Ready(listOf("z"), More.End), pager.state.value)
    }

    /** The next page the person asks for comes first: the refresh on its way is dropped, and never lands over it. */
    @Test
    fun theNextPageComesBeforeARefresh() = runTest {
        val refresh = CompletableDeferred<Page<String>>()
        val (pager, _) = pager(page("a", next = "c1"), { refresh.await() }, page("b"))
        pager.load()
        runCurrent()
        now = 1_001
        pager.refresh(ageMs = 1_000)
        runCurrent()
        pager.more()
        runCurrent()
        refresh.complete(Page(listOf("z"), null))
        runCurrent()
        assertEquals(Paged.Ready(listOf("a", "b"), More.End), pager.state.value)
    }

    @Test
    fun noRefreshWhileAPageLoads() = runTest {
        val next = CompletableDeferred<Page<String>>()
        val (pager, fake) = pager(page("a", next = "c1"), { next.await() })
        pager.load()
        runCurrent()
        pager.more()
        runCurrent()
        now = 1_001
        pager.refresh(ageMs = 1_000)
        runCurrent()
        assertEquals(listOf(null, "c1"), fake.cursors)
        next.complete(Page(listOf("b"), null))
        runCurrent()
        assertEquals(Paged.Ready(listOf("a", "b"), More.End), pager.state.value)
    }
}
