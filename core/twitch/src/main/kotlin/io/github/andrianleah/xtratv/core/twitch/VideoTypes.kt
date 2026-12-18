package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.VideoType

/** The kind of a video from Twitch's `broadcastType`; anything unknown is a past broadcast. */
internal fun videoType(broadcastType: String?): VideoType = when (broadcastType) {
    "HIGHLIGHT" -> VideoType.Highlight
    "UPLOAD", "PAST_PREMIERE" -> VideoType.Upload
    else -> VideoType.Archive
}
