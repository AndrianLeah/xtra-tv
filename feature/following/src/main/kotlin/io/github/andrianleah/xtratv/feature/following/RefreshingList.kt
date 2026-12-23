package io.github.andrianleah.xtratv.feature.following

import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.quietly
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Holds a list that Twitch gives whole and loads it again and again: every [RETRY_SEC] seconds while Twitch cannot be
 * reached, then every [everyMs] (null: not until the next [start]). What shows stays while Twitch is asked and when it
 * fails, and an old answer never lands in it. Call from one thread (the main one).
 */
internal class RefreshingList<T>(
    private val scope: CoroutineScope,
    private val everyMs: Long? = null,
    private val fetch: suspend () -> List<T>,
) {
    private val mutableState = MutableStateFlow<Paged<T>>(Paged.Loading)
    val state: StateFlow<Paged<T>> = mutableState

    private var job: Job? = null

    /** Asks now, unless it is asking or waiting to ask already. [startOver]: a failure that shows gives way to Loading. */
    fun start(startOver: Boolean = false) {
        if (job?.isActive == true) return
        if (startOver && mutableState.value == Paged.Unreachable) mutableState.value = Paged.Loading
        job = scope.launch {
            while (true) {
                val answer = quietly { refresh() }
                delay(if (answer == null) RETRY_SEC * 1_000L else everyMs ?: return@launch)
            }
        }
    }

    /** Asks no more; what shows stays. */
    fun stop() {
        job?.cancel()
        job = null
    }

    /** Asks once, for whoever needs the list itself: it shows and is given back; a failure is thrown, and shows if no list does. */
    suspend fun refresh(): List<T> {
        val items = try {
            fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive() // a blocking call that was cancelled may still fail late
            if (mutableState.value == Paged.Loading) mutableState.value = Paged.Unreachable
            throw e
        }
        currentCoroutineContext().ensureActive()
        mutableState.value = if (items.isEmpty()) Paged.Empty else Paged.Ready(items, More.End)
        return items
    }

    companion object {
        /** How long after a failure Twitch is asked again. */
        const val RETRY_SEC = 10
    }
}
