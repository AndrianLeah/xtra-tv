package io.github.andrianleah.xtratv.core.watch

import io.github.andrianleah.xtratv.core.twitch.PredictionEventSource
import kotlinx.coroutines.flow.Flow
import java.io.IOException

/** Hermes's events for a channel ([HermesClient]). */
fun interface HermesEvents {
    fun events(channelId: String, userId: String?, token: String?, topics: Set<HermesTopic>): Flow<HermesEvent>
}

/** Where minutes watched go ([SpadeReporter]); one per playback session. */
interface MinuteReporter {
    suspend fun report(minute: MinuteWatched): Boolean

    /** The playback session ended: anything kept for it is dropped. */
    fun forget()
}

/** The prediction running on a channel now, open or locked; null when none runs, and a failure when Twitch's answer cannot be read. */
fun interface PredictionSource {
    suspend fun current(login: String): Prediction?
}

/** [PredictionSource] from Twitch's own answer ([events]). */
class TwitchPredictions(private val events: PredictionEventSource) : PredictionSource {
    override suspend fun current(login: String): Prediction? = events.current(login)?.let {
        PredictionParser.fromGql(it) ?: throw IOException("a prediction that cannot be read: $it")
    }
}
