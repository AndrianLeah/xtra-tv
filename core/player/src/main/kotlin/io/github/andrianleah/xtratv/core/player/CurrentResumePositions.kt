package io.github.andrianleah.xtratv.core.player

import kotlinx.coroutines.flow.StateFlow

/** The resume points of the person watching now (Plan 8); with nobody, nothing is offered or kept. */
class CurrentResumePositions(private val current: StateFlow<ResumePositions?>) : ResumePositions {
    override suspend fun get(videoId: String): Long? = current.value?.get(videoId)

    /** The person's own answer: the default would read the store once for each video. */
    override suspend fun all(videoIds: Collection<String>): Map<String, Long> = current.value?.all(videoIds).orEmpty()

    /** The person's own entry, with its time: the default would drop it. */
    override suspend fun entry(videoId: String): SavedPosition? = current.value?.entry(videoId)

    override suspend fun set(videoId: String, ms: Long, durationMs: Long) {
        current.value?.set(videoId, ms, durationMs)
    }
}
