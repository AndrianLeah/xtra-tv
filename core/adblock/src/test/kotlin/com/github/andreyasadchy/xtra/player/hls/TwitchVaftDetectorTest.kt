package com.github.andreyasadchy.xtra.player.hls

import android.net.Uri
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TwitchVaftDetectorTest {
    private val uri = Uri.parse("https://primary.test/chunked/index.m3u8")

    @Test
    fun liveTitleIsNotAd() {
        assertFalse(TwitchVaftDetector.isVaftTitle("live"))
        assertFalse(TwitchVaftDetector.isVaftTitle(" LIVE "))
        assertFalse(TwitchVaftDetector.isVaftTitle(""))
    }

    @Test
    fun amazonTitleIsAd() = assertTrue(TwitchVaftDetector.isVaftTitle("Amazon|1234567"))

    @Test
    fun anyNonLiveTitleIsAd() = assertTrue(TwitchVaftDetector.isVaftTitle("midroll-break"))

    @Test
    fun stitchedDateRangeMarksOverlappingSegments() {
        val raw = media(
            0..4,
            extraTags = "#EXT-X-DATERANGE:ID=\"stitched-ad-1800000004-4\",CLASS=\"twitch-stitched-ad\"," +
                "START-DATE=\"${isoAt(2)}\",DURATION=4.000,X-TV-TWITCH-AD-POD-LENGTH=\"1\"",
        )
        val playlist = parse(raw, uri) as HlsMediaPlaylist

        val ranges = TwitchVaftDetector.dateRanges(raw)

        assertEquals(1, ranges.size)
        assertEquals(listOf(false, false, true, true, false), TwitchVaftDetector.marked(playlist, ranges))
    }

    /** thiscallnet's #703 (4cbc70a71) splits the date ranges from the title rule, so they are read once per playlist. */
    @Test
    fun dateRangesAreTheDateRangeBoundariesOnly() {
        val raw = media(
            0..4,
            ads = setOf(1),
            extraTags = "#EXT-X-DATERANGE:ID=\"stitched-ad-3\",CLASS=\"twitch-stitched-ad\",START-DATE=\"${isoAt(3)}\",DURATION=2.000",
        )
        val playlist = parse(raw, uri) as HlsMediaPlaylist

        val ranges = TwitchVaftDetector.dateRanges(raw)

        // Segment 1 is an ad by its title only: it is no date range, though both rules mark their segment.
        assertEquals(listOf(TwitchVaftDetector.AdRange("stitched-ad-3", EPOCH_US + 6_000_000, EPOCH_US + 8_000_000)), ranges)
        assertEquals(listOf(false, true, false, true, false), TwitchVaftDetector.marked(playlist, ranges))
        assertTrue(TwitchVaftDetector.dateRanges(media(0..4, ads = setOf(1))).isEmpty())
    }

    @Test
    fun triggerRangeWithoutAdAttributesIsNotAd() {
        val raw = media(
            0..4,
            extraTags = "#EXT-X-DATERANGE:ID=\"source-1800000004\",CLASS=\"twitch-trigger\",START-DATE=\"${isoAt(2)}\",DURATION=4.000",
        )
        val playlist = parse(raw, uri) as HlsMediaPlaylist

        assertTrue(TwitchVaftDetector.dateRanges(raw).isEmpty())
        assertEquals(List(5) { false }, TwitchVaftDetector.marked(playlist, TwitchVaftDetector.dateRanges(raw)))
    }
}
