package com.github.andreyasadchy.xtra.player.hls

/**
 * Gives the multivariant playlist URL of [channel] for another Twitch player type, or null when there is none.
 * Request it anonymously as [deviceId]: the splicer passes one random id per playback, as thiscallnet does.
 */
fun interface CandidateMasterSource {
    suspend fun masterUrl(channel: String, playerType: String, deviceId: String): String?
}
