package io.github.andrianleah.xtratv.core.model

/** The kind of a past video: a past broadcast, a highlight or an upload. */
enum class VideoType(val twitch: String) { Archive("ARCHIVE"), Highlight("HIGHLIGHT"), Upload("UPLOAD") }

/** A past broadcast of [channelLogin]. */
data class Video(
    val id: String,
    val title: String,
    val lengthSeconds: Int,
    val createdAt: String?,
    val views: Int,
    val previewUrl: String?,
    val channelLogin: String,
    val channelName: String,
    val type: VideoType = VideoType.Archive,
)
