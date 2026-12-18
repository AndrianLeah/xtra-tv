package io.github.andrianleah.xtratv.core.player

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.andrianleah.xtratv.core.model.Video
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** Where each past broadcast was left, to offer to resume it. */
interface ResumePositions {
    suspend fun get(videoId: String): Long?

    /** Saves [ms] of a [durationMs] video; a position not worth resuming ([shouldResume]) forgets the video instead. */
    suspend fun set(videoId: String, ms: Long, durationMs: Long)
}

/** How much of a [lengthSeconds] video was watched, 0 to 1, from where it was left; null when no position is saved or the length is unknown. */
suspend fun ResumePositions.share(videoId: String, lengthSeconds: Int): Float? {
    val ms = get(videoId) ?: return null
    return if (lengthSeconds <= 0) null else (ms / (lengthSeconds * 1_000f)).coerceIn(0f, 1f)
}

/** Each of [videos]' watched share by id, skipping the videos with none; empty if the positions cannot be read. */
suspend fun ResumePositions.shares(videos: List<Video>): Map<String, Float> = try {
    videos.mapNotNull { video -> share(video.id, video.lengthSeconds)?.let { video.id to it } }.toMap()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    emptyMap()
}

/** Worth offering to resume: past the first minute, and before the last 5 % (the credits, the raid). */
fun shouldResume(savedMs: Long?, durationMs: Long): Boolean =
    savedMs != null && durationMs > 0 && savedMs >= 60_000 && savedMs * 100 < durationMs * 95

/** Positions in their own DataStore file: the [LIMIT] most recently watched videos, the oldest forgotten first. */
class DataStoreResumePositions(private val store: DataStore<Preferences>) : ResumePositions {
    override suspend fun get(videoId: String): Long? = store.data.first()[key(videoId)]

    override suspend fun set(videoId: String, ms: Long, durationMs: Long) {
        store.edit { prefs ->
            val others = prefs[ORDER]?.split(',')?.filter { it.isNotEmpty() && it != videoId }.orEmpty()
            val order = if (shouldResume(ms, durationMs)) listOf(videoId) + others else others
            if (order.firstOrNull() == videoId) prefs[key(videoId)] = ms else prefs.remove(key(videoId))
            order.drop(LIMIT).forEach { prefs.remove(key(it)) }
            prefs[ORDER] = order.take(LIMIT).joinToString(",")
        }
    }

    private fun key(videoId: String) = longPreferencesKey("v_$videoId")

    companion object {
        const val LIMIT = 100

        /** Video ids, most recently watched first. */
        private val ORDER = stringPreferencesKey("order")
    }
}
