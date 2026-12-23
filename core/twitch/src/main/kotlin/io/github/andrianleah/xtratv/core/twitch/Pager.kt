package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.quietly
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** How old a list of live streams may be when its page shows again: older than this, it is asked again ([Pager.refresh]). */
const val LIVE_LIST_AGE_MS = 5 * 60_000L

/**
 * Holds a list's state and loads it page after page: appends the next page, drops the repeats Twitch sends, ends at
 * the last page, and never lets an old answer land in a list that started over. Call from one thread (the main one).
 */
class Pager<T>(
    private val scope: CoroutineScope,
    private val key: (T) -> String,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val fetch: suspend (cursor: String?) -> Page<T>,
) {
    private val mutableState = MutableStateFlow<Paged<T>>(Paged.Loading)
    val state: StateFlow<Paged<T>> = mutableState

    private var job: Job? = null
    private var items: List<T> = emptyList()
    private var cursor: String? = null

    /** When the list on screen was last whole and new: a next page makes it longer, not younger. */
    private var startedMs = 0L

    fun load() {
        job?.cancel()
        items = emptyList()
        cursor = null
        mutableState.value = Paged.Loading
        job = scope.launch {
            val page = try {
                fetch(null)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ensureActive() // a blocking call that was cancelled may still fail late
                mutableState.value = Paged.Unreachable
                return@launch
            }
            ensureActive()
            startedMs = nowMs()
            if (page.items.isEmpty()) {
                mutableState.value = Paged.Empty
            } else {
                append(page, asked = null)
            }
        }
    }

    /**
     * Asks again, quietly, a list that started more than [ageMs] ago, as far as it was loaded, so whoever was down in it
     * keeps their place. What shows stays until the whole answer is there, and for good when a page of it fails. Nothing
     * while a page loads; a next page asked for meanwhile ([more]) comes first, and the list stays as old as it was.
     * Nothing after a next page that failed, either: Try again may have the focus, and a new list would take it away, so
     * the list waits for [retry].
     */
    fun refresh(ageMs: Long) {
        val shown = mutableState.value
        val whole = shown == Paged.Empty || shown is Paged.Ready && shown.more != More.Failed
        if (job?.isActive == true || !whole || nowMs() - startedMs <= ageMs) return
        job = scope.launch {
            var fresh = emptyList<T>()
            var next: String? = null
            do {
                val page = quietly { fetch(next) } ?: return@launch
                ensureActive()
                fresh = fresh.plusNew(page.items, key)
                next = page.nextAfter(next)
            } while (next != null && fresh.size < items.size)
            startedMs = nowMs()
            items = fresh
            cursor = next
            mutableState.value = if (fresh.isEmpty()) Paged.Empty else ready()
        }
    }

    fun more() {
        val current = mutableState.value
        if (current is Paged.Ready && current.more == More.Idle) loadNext()
    }

    fun retry() {
        when (val current = mutableState.value) {
            Paged.Unreachable -> load()
            is Paged.Ready -> if (current.more == More.Failed) loadNext()
            else -> Unit
        }
    }

    private fun loadNext() {
        val asked = cursor ?: return
        job?.cancel()
        mutableState.value = Paged.Ready(items, More.Loading)
        job = scope.launch {
            val page = try {
                fetch(asked)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ensureActive()
                mutableState.value = Paged.Ready(items, More.Failed)
                return@launch
            }
            ensureActive()
            append(page, asked)
        }
    }

    private fun append(page: Page<T>, asked: String?) {
        items = items.plusNew(page.items, key)
        cursor = page.nextAfter(asked)
        mutableState.value = ready()
    }

    private fun ready() = Paged.Ready(items, if (cursor == null) More.End else More.Idle)

    /** Where the page after this one starts, or null when this one, [asked] for, is the last: no cursor, no items, or the same cursor again. */
    private fun Page<T>.nextAfter(asked: String?): String? = next?.takeUnless { it.isBlank() || items.isEmpty() || it == asked }
}

/**
 * This list, then those of [more] whose [key] no item before has: the first of each key stays, where it came. Twitch
 * sends an item twice when its list moves while it is read page by page (a channel changing places in a list sorted
 * by viewers) or when it answers a cursor with the same page, and the grids that show these lists allow no repeated key.
 */
internal fun <T> List<T>.plusNew(more: List<T>, key: (T) -> String): List<T> {
    val known = mapTo(HashSet(), key)
    return this + more.filter { known.add(key(it)) }
}
