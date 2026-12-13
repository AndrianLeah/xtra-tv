package io.github.andrianleah.xtratv.core.model

/** A channel's page: who it is, and its stream when [live]. */
data class ChannelPage(
    val id: String,
    val login: String,
    val displayName: String,
    val avatarUrl: String?,
    val colorHex: String?,
    val followers: Int,
    val description: String?,
    val live: LiveStream?,
)
