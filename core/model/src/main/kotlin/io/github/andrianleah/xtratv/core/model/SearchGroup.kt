package io.github.andrianleah.xtratv.core.model

/** One of Search's three groups; [twitch] is Twitch's `SearchIndex`. */
enum class SearchGroup(val twitch: String) { Channels("CHANNEL"), Categories("GAME"), Videos("VOD") }
