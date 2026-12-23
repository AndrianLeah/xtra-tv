package io.github.andrianleah.xtratv.core.player

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.quietly
import kotlinx.coroutines.flow.first

/** Where a past broadcast was left, and when that was saved (ms since the epoch; 0 when the store kept no time). */
data class SavedPosition(val ms: Long, val savedAtMs: Long)

/** Where each past broadcast was left, to offer to resume it. */
interface ResumePositions {
    suspend fun get(videoId: String): Long?

    /** The position of each of [videoIds] that has one: a store reads them all at once. */
    suspend fun all(videoIds: Collection<String>): Map<String, Long> =
        videoIds.mapNotNull { id -> get(id)?.let { id to it } }.toMap()

    /** [get]'s position with the time it was saved, to weigh it against Twitch's; a store that keeps no time says 0. */
    suspend fun entry(videoId: String): SavedPosition? = get(videoId)?.let { SavedPosition(it, savedAtMs = 0) }

    /**
     * Saves [ms] of a [durationMs] video; a position not worth resuming ([shouldResume]) forgets the video instead, unless
     * the length is unknown (0): then nothing says that it was watched, and what was saved stays.
     */
    suspend fun set(videoId: String, ms: Long, durationMs: Long)
}

/** How much of a [lengthSeconds] video was watched, 0 to 1, when it was left at [ms]; null when the length is unknown. */
internal fun watchedShare(ms: Long, lengthSeconds: Int): Float? =
    if (lengthSeconds <= 0) null else (ms / (lengthSeconds * 1_000f)).coerceIn(0f, 1f)

/** Each of [videos]' watched share by id, skipping the videos with none; empty if the positions cannot be read. */
suspend fun ResumePositions.shares(videos: List<Video>): Map<String, Float> = quietly {
    val saved = all(videos.map { it.id })
    videos.mapNotNull { video -> saved[video.id]?.let { watchedShare(it, video.lengthSeconds) }?.let { video.id to it } }.toMap()
}.orEmpty()

/** Worth offering to resume: past the first minute, and before the last 5 % (the credits, the raid) when the length is known (not 0). */
fun shouldResume(savedMs: Long?, durationMs: Long): Boolean =
    savedMs != null && savedMs >= 60_000 && (durationMs <= 0 || savedMs * 100 < durationMs * 95)

/**
 * Positions in their own DataStore file: the [LIMIT] most recently watched videos, the oldest forgotten first. Each keeps
 * the time it was saved ([nowMs]), forgotten with it; a position saved before the time was kept has none.
 */
class DataStoreResumePositions(
    private val store: DataStore<Preferences>,
    private val nowMs: () -> Long = System::currentTimeMillis,
) : ResumePositions {
    override suspend fun get(videoId: String): Long? = store.data.first()[key(videoId)]

    override suspend fun all(videoIds: Collection<String>): Map<String, Long> {
        val prefs = store.data.first()
        return videoIds.mapNotNull { id -> prefs[key(id)]?.let { id to it } }.toMap()
    }

    override suspend fun entry(videoId: String): SavedPosition? {
        val prefs = store.data.first()
        val ms = prefs[key(videoId)] ?: return null
        return SavedPosition(ms, prefs[savedAt(videoId)] ?: 0)
    }

    override suspend fun set(videoId: String, ms: Long, durationMs: Long) {
        if (durationMs <= 0 && !shouldResume(ms, durationMs)) return
        store.edit { prefs ->
            val others = prefs[ORDER]?.split(',')?.filter { it.isNotEmpty() && it != videoId }.orEmpty()
            val order = if (shouldResume(ms, durationMs)) listOf(videoId) + others else others
            if (order.firstOrNull() == videoId) {
                prefs[key(videoId)] = ms
                prefs[savedAt(videoId)] = nowMs()
            } else {
                forget(prefs, videoId)
            }
            order.drop(LIMIT).forEach { forget(prefs, it) }
            prefs[ORDER] = order.take(LIMIT).joinToString(",")
        }
    }

    private fun forget(prefs: MutablePreferences, videoId: String) {
        prefs.remove(key(videoId))
        prefs.remove(savedAt(videoId))
    }

    private fun key(videoId: String) = longPreferencesKey("v_$videoId")

    private fun savedAt(videoId: String) = longPreferencesKey("t_$videoId")

    companion object {
        const val LIMIT = 100

        /** Video ids, most recently watched first. */
        private val ORDER = stringPreferencesKey("order")
    }
}
