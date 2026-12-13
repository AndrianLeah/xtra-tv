package io.github.andrianleah.xtratv.core.model

/** A Twitch category (game); [name] is what the category's streams are looked up by. */
data class Category(val name: String, val displayName: String, val boxArtUrl: String?, val viewers: Int)
