package io.github.andrianleah.xtratv.core.model

/** A chat badge image, as the `badges` IRC tag refers to it: `setId/version`. */
data class Badge(val setId: String, val version: String, val imageUrl: String, val title: String)
