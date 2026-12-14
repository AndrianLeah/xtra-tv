package io.github.andrianleah.xtratv.core.player

import kotlinx.coroutines.flow.StateFlow

/** The resume points of the person watching now (Plan 8); with nobody, nothing is offered or kept. */
class CurrentResumePositions(private val current: StateFlow<ResumePositions?>) : ResumePositions {
    override suspend fun get(videoId: String): Long? = current.value?.get(videoId)

    override suspend fun set(videoId: String, ms: Long, durationMs: Long) {
        current.value?.set(videoId, ms, durationMs)
    }
}
