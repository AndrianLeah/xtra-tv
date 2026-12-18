package io.github.andrianleah.xtratv.core.designsystem

/** A video's card in the grids: its key, which is also its test tag, by the video's [id]. */
fun videoKey(id: String): String = "video-$id"

/** A clip's card in the grids: its key, which is also its test tag, by the clip's [slug]. */
fun clipKey(slug: String): String = "clip-$slug"

/** A channel's tile or row in the grids: its key, which is also its test tag, by the channel's [login]. */
fun channelKey(login: String): String = "channel-$login"
