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

        val ranges = TwitchVaftDetector.adRanges(raw)

        assertEquals(1, ranges.size)
        assertEquals(listOf(false, false, true, true, false), TwitchVaftDetector.marked(playlist, ranges))
    }

    @Test
    fun triggerRangeWithoutAdAttributesIsNotAd() {
        val raw = media(
            0..4,
            extraTags = "#EXT-X-DATERANGE:ID=\"source-1800000004\",CLASS=\"twitch-trigger\",START-DATE=\"${isoAt(2)}\",DURATION=4.000",
        )
        val playlist = parse(raw, uri) as HlsMediaPlaylist

        assertTrue(TwitchVaftDetector.adRanges(raw).isEmpty())
        assertEquals(List(5) { false }, TwitchVaftDetector.marked(playlist, TwitchVaftDetector.adRanges(raw)))
    }
}
