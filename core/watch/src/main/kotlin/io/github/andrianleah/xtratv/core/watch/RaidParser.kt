package io.github.andrianleah.xtratv.core.watch

/** Raids from Hermes (`raid.<channel>`), with the field paths the original Xtra reads (`PubSubUtils.onRaidUpdate`). */
object RaidParser {
    fun fromHermes(pubsub: String): HermesEvent? {
        val root = parseObject(pubsub) ?: return null
        val type = root.text("type") ?: return null
        if (type !in TYPES) return null
        val raid = root.obj("raid") ?: return null
        val id = raid.text("id") ?: return null
        val targetId = raid.text("target_id") ?: return null
        val login = raid.text("target_login") ?: return null
        return when (type) {
            "raid_cancel_v2" -> HermesEvent.RaidCancel(id)
            else -> {
                val parsed = Raid(
                    id = id,
                    targetId = targetId,
                    targetLogin = login,
                    targetName = raid.text("target_display_name") ?: login,
                    targetPicture = raid.text("target_profile_image")?.replace("profile_image-70x70", "profile_image-300x300"),
                    targetCategory = raid.text("target_stream_category"),
                    targetViewers = raid.long("target_viewer_count")?.toInt(),
                    createdAtSec = raid.long("raid_created_at") ?: 0,
                    forceSeconds = raid.long("force_raid_now_seconds")?.toInt() ?: 0,
                    jitterSeconds = raid.long("transition_jitter_seconds")?.toInt() ?: 0,
                )
                if (type == "raid_go_v2") HermesEvent.RaidGo(parsed) else HermesEvent.RaidUpdate(parsed)
            }
        }
    }

    private val TYPES = setOf("raid_update_v2", "raid_go_v2", "raid_cancel_v2")
}
