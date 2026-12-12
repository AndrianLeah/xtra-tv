package com.github.andreyasadchy.xtra.player.hls

import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import java.time.OffsetDateTime

/**
 * Finds the ad ("VAFT") segments Twitch stitches into a live playlist.
 *
 * Trimmed from thiscallnet's `util/m3u8/TwitchVaftDetector.kt` (2da1fc4da): same title rule and the same
 * date-range signals (#515), but the date ranges are read from the raw playlist text, because Media3 drops
 * Twitch's ad ranges whose X-ASSET-URI is empty.
 */
@UnstableApi
object TwitchVaftDetector {

    data class AdRange(val id: String, val startEpochUs: Long, val endEpochUs: Long?)

    private val vaftTitleMarkers = listOf("Amazon", "Adform", "DCM")
    private val attribute = Regex("""([A-Z0-9-]+)=("[^"]*"|[^,]*)""")

    /** Any segment title other than plain "live" marks an ad, as the upstream VAFT script does. */
    fun isVaftTitle(title: String): Boolean {
        val trimmed = title.trim()
        return trimmed.isNotEmpty() && (!trimmed.equals("live", ignoreCase = true) ||
            vaftTitleMarkers.any { trimmed.contains(it, ignoreCase = true) })
    }

    /** Ad date ranges in [rawPlaylist]: a "stitched" ID, the `twitch-stitched-ad` class, or an `X-TV-TWITCH-AD-*` attribute. */
    fun adRanges(rawPlaylist: String): List<AdRange> = rawPlaylist.lineSequence()
        .map { it.trim() }
        .filter { it.startsWith("#EXT-X-DATERANGE:") }
        .mapNotNull { line ->
            val attributes = attribute.findAll(line.substringAfter(':'))
                .associate { it.groupValues[1] to it.groupValues[2].removeSurrounding("\"") }
            val id = attributes["ID"] ?: return@mapNotNull null
            val isAd = id.contains("stitched", ignoreCase = true) ||
                attributes["CLASS"] == "twitch-stitched-ad" ||
                attributes.keys.any { it.startsWith("X-TV-TWITCH-AD-") }
            if (!isAd) return@mapNotNull null
            val start = attributes["START-DATE"]?.let(::epochUs) ?: return@mapNotNull null
            val end = attributes["END-DATE"]?.let(::epochUs)
                ?: (attributes["DURATION"] ?: attributes["PLANNED-DURATION"])?.toDoubleOrNull()
                    ?.let { start + (it * 1_000_000).toLong() }
            AdRange(id, start, end)
        }
        .toList()

    /** Which segments of [playlist] are ads, by title or by overlap with one of [ranges]. */
    fun marked(playlist: HlsMediaPlaylist, ranges: List<AdRange>): List<Boolean> = playlist.segments.map { segment ->
        val start = playlist.startTimeUs + segment.relativeStartTimeUs
        isVaftTitle(segment.title) || (playlist.hasProgramDateTime && ranges.any {
            start + segment.durationUs > it.startEpochUs && (it.endEpochUs == null || start < it.endEpochUs)
        })
    }

    fun requiresVaft(playlist: HlsMediaPlaylist, ranges: List<AdRange>): Boolean = marked(playlist, ranges).lastOrNull() == true

    private fun epochUs(iso: String): Long? = runCatching {
        OffsetDateTime.parse(iso).toInstant().let { it.epochSecond * 1_000_000L + it.nano / 1_000L }
    }.getOrNull()
}
