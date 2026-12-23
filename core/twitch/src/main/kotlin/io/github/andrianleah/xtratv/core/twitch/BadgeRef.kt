package io.github.andrianleah.xtratv.core.twitch

/** A badge as a chat message carries it: which set, and which version of it. Its picture is the [BadgeSource]'s with the same two. */
data class BadgeRef(val setId: String, val version: String)
