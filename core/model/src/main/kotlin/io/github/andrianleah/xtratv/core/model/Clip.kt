package io.github.andrianleah.xtratv.core.model

/** A clip of [channelLogin], cut by [clipper]. */
data class Clip(
    val slug: String,
    val title: String,
    val durationSeconds: Int,
    val views: Int,
    val clipper: String?,
    val thumbnailUrl: String?,
    val createdAt: String?,
    val channelLogin: String,
    val channelName: String,
)

/** Which clips a channel page lists: the most viewed of the last week, month, or ever. */
enum class ClipPeriod { LastWeek, LastMonth, AllTime }
