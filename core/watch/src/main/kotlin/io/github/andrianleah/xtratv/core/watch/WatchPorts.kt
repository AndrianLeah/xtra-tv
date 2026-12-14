package io.github.andrianleah.xtratv.core.watch

import kotlinx.coroutines.flow.Flow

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
