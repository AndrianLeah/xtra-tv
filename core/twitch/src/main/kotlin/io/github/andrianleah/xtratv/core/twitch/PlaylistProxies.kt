package io.github.andrianleah.xtratv.core.twitch

/**
 * Public playlist proxies, the splicer's last candidates on channels with no readable recording (Plan 7). Each is a
 * player type `proxy:<host>`; its master playlist URL carries the channel name and playlist options, nothing else:
 * never the account's token, a playback token or a device id.
 *
 * The hosts are the ones of XtraPlus's list that answered on 2026-12-14 (63 of 67 probes, always clean), in order.
 */
class PlaylistProxies(
    private val hosts: List<String> = DEFAULT_HOSTS,
    private val scheme: String = "https",
    private val codecs: String = "h264",
) {
    val types: List<String> = hosts.map { PREFIX + it }

    /** The proxy's master playlist for [login]; null for a type that is not one of these proxies. */
    fun masterUrl(type: String, login: String): String? {
        val host = type.removePrefix(PREFIX).takeIf { type.startsWith(PREFIX) && it in hosts } ?: return null
        return "$scheme://$host/live/${login.lowercase()}?allow_source=true&allow_audio_only=true&fast_bread=true&supported_codecs=$codecs"
    }

    companion object {
        private const val PREFIX = "proxy:"
        val DEFAULT_HOSTS = listOf("eu.luminous.dev", "eu2.luminous.dev", "twitch-al.nadeko.net", "as.luminous.dev")
    }
}
