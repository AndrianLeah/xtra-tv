package io.github.andrianleah.xtratv.core.player

import io.github.andrianleah.xtratv.core.model.Video
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * How much of each video shown was watched, 0 to 1, from where it was left ([shares], by video id): asked of [positions]
 * for each list [refresh] is given, and again for the last one on [refreshAgain]. Call from one thread (the main one).
 */
class WatchedShares(private val scope: CoroutineScope, private val positions: ResumePositions) {
    private val mutableShares = MutableStateFlow<Map<String, Float>>(emptyMap())
    val shares: StateFlow<Map<String, Float>> = mutableShares

    private var last: List<Video>? = null
    private var job: Job? = null

    /** Asks for [videos]' shares, unless this very list was asked last; a refresh still running is dropped. */
    fun refresh(videos: List<Video>) {
        if (videos === last) return
        ask(videos)
    }

    /** Asks for the last list's shares again: Back from a video, where each was left may have changed. */
    fun refreshAgain() {
        last?.let(::ask)
    }

    private fun ask(videos: List<Video>) {
        last = videos
        job?.cancel()
        job = scope.launch { mutableShares.value = positions.shares(videos) }
    }
}
