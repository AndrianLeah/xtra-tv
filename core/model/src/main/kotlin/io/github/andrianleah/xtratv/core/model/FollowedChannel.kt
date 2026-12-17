package io.github.andrianleah.xtratv.core.model

/**
 * A channel the signed-in person follows. [lastLiveAt] is when its last broadcast started (null: it never streamed);
 * [viewers] is set only while it is live.
 */
data class FollowedChannel(
    val id: String,
    val login: String,
    val displayName: String,
    val avatarUrl: String?,
    val colorHex: String?,
    val followedAt: String?,
    val lastLiveAt: String?,
    val viewers: Int?,
)
