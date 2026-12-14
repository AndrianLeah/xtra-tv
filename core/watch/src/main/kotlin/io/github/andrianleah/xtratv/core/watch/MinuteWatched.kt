package io.github.andrianleah.xtratv.core.watch

/** One `minute-watched` event, as Twitch's web player sends it while a person watches a live stream. */
data class MinuteWatched(
    val broadcastId: String,
    val channelId: String,
    val login: String,
    val game: String?,
    val gameId: String?,
    val userId: String,
    val minutesLogged: Int,
    val secondsOffset: Int,
    val clientTimeMs: Long,
)
