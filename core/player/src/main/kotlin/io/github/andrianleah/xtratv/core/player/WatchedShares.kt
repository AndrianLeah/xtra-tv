package io.github.andrianleah.xtratv.core.player

import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.Video
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * How much of each video shown was watched, 0 to 1, from where it was left ([shares], by video id): the list as it lands
 * goes to [show], which asks [positions] for each new list that is Ready, and [refreshAgain] asks again for the last
 * one while the list shown is still Ready. A view model collects [shares] into its state. Call from one thread (the main one).
 */
class WatchedShares(private val scope: CoroutineScope, private val positions: ResumePositions) {
    private val mutableShares = MutableStateFlow<Map<String, Float>>(emptyMap())
    val shares: StateFlow<Map<String, Float>> = mutableShares

    private var last: List<Video>? = null
    private var ready = false
    private var job: Job? = null

    /** The list as it lands: a Ready one is asked for, unless this very list was asked last; a refresh still running is dropped. */
    fun show(videos: Paged<Video>) {
        ready = videos is Paged.Ready
        if (videos is Paged.Ready) refresh(videos.items)
    }

    /**
     * [show], then waits for the answer for at most [waitMs]: the caller publishes the list with the shares known by then, so a
     * card's first frame has its bar. Shares that are slow (or fail: none) never hold the list back past [waitMs]; a late
     * answer still lands in [shares] when it comes.
     */
    suspend fun showWithin(videos: Paged<Video>, waitMs: Long = WAIT_MS): Map<String, Float> {
        show(videos)
        if (videos is Paged.Ready) withTimeoutOrNull(waitMs) { job?.join() }
        return mutableShares.value
    }

    /** Back from a video, where each was left may have changed: the last list is asked again, while the list shown is Ready. */
    fun refreshAgain() {
        if (ready) last?.let(::ask)
    }

    private fun refresh(videos: List<Video>) {
        if (videos === last) return
        ask(videos)
    }

    private fun ask(videos: List<Video>) {
        last = videos
        job?.cancel()
        job = scope.launch { mutableShares.value = positions.shares(videos) }
    }

    private companion object {
        /** A DataStore read of a few keys takes milliseconds; a list never waits for it longer than a quarter of a second. */
        const val WAIT_MS = 250L
    }
}
