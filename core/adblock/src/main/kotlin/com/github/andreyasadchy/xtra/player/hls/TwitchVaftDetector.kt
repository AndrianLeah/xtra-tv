package com.github.andreyasadchy.xtra.player.hls

import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import java.time.OffsetDateTime

/**
 * Finds the ad ("VAFT") segments Twitch stitches into a live playlist.
 *
 * Trimmed from thiscallnet's `util/m3u8/TwitchVaftDetector.kt` (307b8db1e, see UPSTREAM.md): same title rule and the
 * same date-range signals (#515), but the date ranges are read from the raw playlist text, because Media3 drops
 * Twitch's ad ranges whose X-ASSET-URI is empty.
 */
@UnstableApi
object TwitchVaftDetector {

    data class AdRange(val id: String, val startEpochUs: Long, val endEpochUs: Long?) {
        /** Whether a segment starting at [startUs] and lasting [durationUs] overlaps this range (#692's `overlapsSegment`). */
        fun overlaps(startUs: Long, durationUs: Long): Boolean =
            startUs + durationUs > startEpochUs && (endEpochUs == null || startUs < endEpochUs)
    }

    private const val DATE_RANGE_TAG = "#EXT-X-DATERANGE:"
    private val vaftTitleMarkers = listOf("Amazon", "Adform", "DCM")
    private val attribute = Regex("""([A-Z0-9-]+)=("[^"]*"|[^,]*)""")

    /** Any segment title other than plain "live" marks an ad, as the upstream VAFT script does. */
    fun isVaftTitle(title: String): Boolean {
        val trimmed = title.trim()
        return trimmed.isNotEmpty() && (!trimmed.equals("live", ignoreCase = true) ||
            vaftTitleMarkers.any { trimmed.contains(it, ignoreCase = true) })
    }

    /** A title's category, for the log: never the title itself, which the server writes (#692). */
    internal fun titleEvidence(title: String): String = when {
        title.isBlank() -> "blank"
        title.trim().equals("live", ignoreCase = true) -> "live"
        title.contains("stitched", ignoreCase = true) -> "stitched"
        vaftTitleMarkers.any { title.contains(it, ignoreCase = true) } -> "known_marker"
        else -> "other_non_live"
    }

    /**
     * Ad date ranges in [rawPlaylist]: a "stitched" ID, the `twitch-stitched-ad` class, or an `X-TV-TWITCH-AD-*`
     * attribute. Only the date-range rule, so a playlist's ranges are read once and reused (#703).
     */
    fun dateRanges(rawPlaylist: String): List<AdRange> {
        if (!rawPlaylist.contains(DATE_RANGE_TAG)) return emptyList()
        return rawPlaylist.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith(DATE_RANGE_TAG) }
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
    }

    /** Whether one of [ranges] covers [segment] of [playlist]; only a playlist with program times can tell. */
    internal fun inDateRange(playlist: HlsMediaPlaylist, segment: HlsMediaPlaylist.Segment, ranges: List<AdRange>): Boolean =
        playlist.hasProgramDateTime && ranges.any { it.overlaps(playlist.startTimeUs + segment.relativeStartTimeUs, segment.durationUs) }

    /** Which segments of [playlist] are ads, by title or by overlap with one of [ranges]. */
    fun marked(playlist: HlsMediaPlaylist, ranges: List<AdRange>): List<Boolean> = playlist.segments.map { segment ->
        isVaftTitle(segment.title) || inDateRange(playlist, segment, ranges)
    }

    fun requiresVaft(playlist: HlsMediaPlaylist, ranges: List<AdRange>): Boolean = marked(playlist, ranges).lastOrNull() == true

    private fun epochUs(iso: String): Long? = runCatching {
        OffsetDateTime.parse(iso).toInstant().let { it.epochSecond * 1_000_000L + it.nano / 1_000L }
    }.getOrNull()
}
