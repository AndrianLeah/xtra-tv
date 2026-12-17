package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** What a list that loads page after page shows. */
sealed interface Paged<out T> {
    data object Loading : Paged<Nothing>

    data class Ready<T>(val items: List<T>, val more: More) : Paged<T>

    data object Empty : Paged<Nothing>

    data object Unreachable : Paged<Nothing>
}

/**
 * Holds a list's state and loads it page after page: appends the next page, drops the repeats Twitch sends, ends at
 * the last page, and never lets an old answer land in a list that started over. Call from one thread (the main one).
 */
class Pager<T>(
    private val scope: CoroutineScope,
    private val key: (T) -> String,
    private val fetch: suspend (cursor: String?) -> Page<T>,
) {
    private val mutableState = MutableStateFlow<Paged<T>>(Paged.Loading)
    val state: StateFlow<Paged<T>> = mutableState

    private var job: Job? = null
    private var items: List<T> = emptyList()
    private var cursor: String? = null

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
            if (page.items.isEmpty()) {
                mutableState.value = Paged.Empty
            } else {
                append(page, asked = null)
            }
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
        val known = items.mapTo(HashSet(), key)
        items = items + page.items.filter { known.add(key(it)) }
        val next = page.next
        val ends = next.isNullOrBlank() || page.items.isEmpty() || next == asked
        cursor = if (ends) null else next
        mutableState.value = Paged.Ready(items, if (ends) More.End else More.Idle)
    }
}
