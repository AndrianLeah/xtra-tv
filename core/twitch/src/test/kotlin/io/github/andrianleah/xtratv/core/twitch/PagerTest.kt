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
        return Pager(backgroundScope, { it }, fake::fetch) to fake
    }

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
}
