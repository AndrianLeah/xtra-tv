package io.github.andrianleah.xtratv.core.twitch

/** The signed token usher needs to hand out a stream's playlist. */
data class PlaybackToken(val value: String, val signature: String) {
    /** Twitch refused this account for the stream (for example a region or a sub-only restriction tied to the user). */
    val forbidden: Boolean get() = value.contains("\"forbidden\":true")
}
