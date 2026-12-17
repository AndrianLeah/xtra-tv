package io.github.andrianleah.xtratv.core.model

/** Whether the signed-in person follows [channelId]; [own] when it is their own channel. */
data class FollowStatus(val channelId: String, val own: Boolean, val followed: Boolean)
