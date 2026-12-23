package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.quietly

/** A live channel's in-progress recording, as far as this account can play it. */
sealed interface Recording {
    data class Readable(val videoId: String, val url: String) : Recording
    data object None : Recording

    /** The question failed: there may be one. */
    data object Unknown : Recording
}

/** Finds the recording a live playback can fall back on during an ad break, or rewind into. */
fun interface RecordingLookup {
    suspend fun find(login: String): Recording
}

/**
 * The channel's in-progress recording and its playlist, with the account's token (a subscriber's own subscriber-only
 * recordings are readable). Whatever goes wrong is [Recording.Unknown], to ask again: the live stream never depends on it.
 */
class RecordingFinder(private val source: RecordingSource, private val vods: VodResolver) : RecordingLookup {
    override suspend fun find(login: String): Recording = quietly {
        val id = source.recording(login) ?: return Recording.None
        when (val vod = vods.resolve(id)) {
            is VodResult.Ready -> Recording.Readable(id, vod.url)
            VodResult.SubscribersOnly -> Recording.None
            is VodResult.Failed -> Recording.Unknown
        }
    } ?: Recording.Unknown
}
