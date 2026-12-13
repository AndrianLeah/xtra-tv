package io.github.andrianleah.xtratv.core.model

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
)
