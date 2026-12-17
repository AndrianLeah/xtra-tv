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

/** Which clips a list shows: the most viewed of the last day, week, month, or ever; [twitch] is Twitch's `ClipsPeriod`. */
enum class ClipPeriod(val twitch: String) { LastDay("LAST_DAY"), LastWeek("LAST_WEEK"), LastMonth("LAST_MONTH"), AllTime("ALL_TIME") }
