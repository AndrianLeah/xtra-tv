package io.github.andrianleah.xtratv.core.watch

/** A channel's raid, as Hermes tells it: [targetId]'s stream, joined when the countdown from [createdAtSec] ends. */
data class Raid(
    val id: String,
    val targetId: String,
    val targetLogin: String,
    val targetName: String,
    val targetPicture: String?,
    val targetCategory: String?,
    val targetViewers: Int?,
    val createdAtSec: Long,
    val forceSeconds: Int,
    val jitterSeconds: Int,
) {
    /** Whole seconds before the raid goes (`raid_created_at` + `force_raid_now_seconds` − now), never below 0. */
    fun leftSeconds(nowMs: Long): Long = (createdAtSec + forceSeconds - nowMs / 1000).coerceAtLeast(0)
}
