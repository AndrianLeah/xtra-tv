package io.github.andrianleah.xtratv.core.model

import java.time.Instant

/** One stream on a channel's schedule; [endAt] and [category] are null when the streamer gave none. */
data class ScheduleSegment(
    val id: String,
    val title: String,
    val startAt: Instant,
    val endAt: Instant?,
    val cancelled: Boolean,
    val category: String?,
    val boxArtUrl: String?,
)
