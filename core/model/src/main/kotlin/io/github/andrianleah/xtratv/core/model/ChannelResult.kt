package io.github.andrianleah.xtratv.core.model

/** A channel found by Search. [viewers] is null when the channel is offline. */
data class ChannelResult(
    val login: String,
    val displayName: String,
    val avatarUrl: String?,
    val colorHex: String?,
    val viewers: Int?,
    val category: String?,
)
