package com.github.andreyasadchy.xtra.player.hls

/** Gives the multivariant playlist URL of [channel] for another Twitch player type, or null when there is none. */
fun interface CandidateMasterSource {
    suspend fun masterUrl(channel: String, playerType: String): String?
}
