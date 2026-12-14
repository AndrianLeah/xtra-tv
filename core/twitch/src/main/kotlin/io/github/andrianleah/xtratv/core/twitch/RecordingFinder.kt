package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.CancellationException

/** A live channel's in-progress recording, as far as this account can play it. */
sealed interface Recording {
    data class Readable(val videoId: String, val url: String) : Recording
    data object None : Recording
}

/** Finds the recording a live playback can fall back on during an ad break, or rewind into. */
fun interface RecordingLookup {
    suspend fun find(login: String): Recording
}

/**
 * The channel's in-progress recording and its playlist, with the account's token (a subscriber's own subscriber-only
 * recordings are readable). Anything that goes wrong is [Recording.None]: the live stream never depends on it.
 */
class RecordingFinder(private val source: RecordingSource, private val vods: VodResolver) : RecordingLookup {
    override suspend fun find(login: String): Recording = try {
        val id = source.recording(login)
        when (val vod = id?.let { vods.resolve(it) }) {
            is VodResult.Ready -> Recording.Readable(id, vod.url)
            else -> Recording.None
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Recording.None
    }
}
