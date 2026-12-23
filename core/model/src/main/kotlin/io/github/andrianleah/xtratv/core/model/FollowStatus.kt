package io.github.andrianleah.xtratv.core.model

/** Whether the signed-in person follows the channel, or the category, [id]; [own] when it is their own channel. */
data class FollowStatus(val id: String, val own: Boolean, val followed: Boolean)
