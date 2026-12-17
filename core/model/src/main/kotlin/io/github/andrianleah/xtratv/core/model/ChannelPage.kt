package io.github.andrianleah.xtratv.core.model

/** A channel's page: who it is, its stream when [live], and when it last was ([lastLiveAt], an ISO instant, when known). */
data class ChannelPage(
    val id: String,
    val login: String,
    val displayName: String,
    val avatarUrl: String?,
    val colorHex: String?,
    val followers: Int,
    val description: String?,
    val live: LiveStream?,
    val lastLiveAt: String? = null,
)
