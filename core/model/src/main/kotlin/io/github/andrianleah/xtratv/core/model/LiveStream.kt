package io.github.andrianleah.xtratv.core.model

/** A channel that is live now, as the lists show it. [previewUrl] keeps Twitch's `{width}x{height}` placeholders. */
data class LiveStream(
    val userId: String,
    val login: String,
    val displayName: String,
    val avatarUrl: String?,
    val title: String,
    val category: String?,
    val viewers: Int,
    val startedAt: String?,
    val previewUrl: String?,
)
