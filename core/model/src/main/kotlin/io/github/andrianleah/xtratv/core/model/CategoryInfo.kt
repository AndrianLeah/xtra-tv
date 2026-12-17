package io.github.andrianleah.xtratv.core.model

/** A category's header; [channels] is null when Twitch does not say. */
data class CategoryInfo(val name: String, val displayName: String, val boxArtUrl: String?, val viewers: Int, val channels: Int?)
