package io.github.andrianleah.xtratv.core.player

import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.test.core.app.ApplicationProvider
import com.github.andreyasadchy.xtra.player.hls.CandidateMasterSource
import com.github.andreyasadchy.xtra.player.hls.ControlledVaftPlaylist
import com.github.andreyasadchy.xtra.player.hls.TwitchPlaylistParserFactory
import com.github.andreyasadchy.xtra.player.hls.VaftLoadErrorHandlingPolicy
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LivePlayerTest {
    @Test
    fun playUsesSplicingParser() {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            player.play("lunaplays", "https://usher.test/api/v2/channel/hls/lunaplays.m3u8")

            assertTrue(player.lastParserFactory is TwitchPlaylistParserFactory)
            assertTrue(player.lastLoadErrorPolicy is VaftLoadErrorHandlingPolicy)
            assertEquals(AdState.Clean, player.adState.value)
        } finally {
            player.release()
        }
    }

    private fun errorInfo(exception: IOException, count: Int) = LoadErrorHandlingPolicy.LoadErrorInfo(
        LoadEventInfo.Builder(0, DataSpec(Uri.EMPTY), 0).build(),
        MediaLoadData(C.DATA_TYPE_MANIFEST),
        exception,
        count,
    )

    @Test
    fun waitingForCleanMediaRetriesFast() {
        val policy = VaftLoadErrorHandlingPolicy()

        assertEquals(200L, policy.getRetryDelayMsFor(errorInfo(ControlledVaftPlaylist.WaitingForVerifiedMediaException(), 50)))
        assertTrue(policy.getMinimumLoadableRetryCount(C.DATA_TYPE_MANIFEST) >= 100)
        assertEquals(C.TIME_UNSET, policy.getRetryDelayMsFor(errorInfo(IOException("offline"), 7)))
    }

    /**
     * Auto may climb to a 1440p that only comes in HEVC above an H.264 ladder (squeezie, 2026-12-13): it may mix
     * codecs, and is not held to the display size. Choosing a quality keeps both.
     */
    @Test
    fun autoMayMixCodecsUpToTheSource() {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            fun params() = (player.player.trackSelector as DefaultTrackSelector).parameters
            assertTrue(params().allowVideoMixedMimeTypeAdaptiveness)
            assertEquals(Int.MAX_VALUE, params().viewportHeight)

            player.selectQuality(Quality(720, 60f))
            player.selectQuality(null)
            assertTrue(params().allowVideoMixedMimeTypeAdaptiveness)
            assertEquals(Int.MAX_VALUE, params().viewportHeight)
        } finally {
            player.release()
        }
    }

    /** VOD playlists carry no ad markers (checked 2026-12-13): a past broadcast goes straight to the player. */
    @Test
    fun vodPlaysWithoutTheSplicer() {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            player.play("lunaplays", "https://usher.test/api/v2/channel/hls/lunaplays.m3u8")
            player.playVod("https://usher.test/vod/2955747194.m3u8", startMs = 90_000)

            assertNull(player.lastParserFactory)
            assertEquals("https://usher.test/vod/2955747194.m3u8", player.player.currentMediaItem?.localConfiguration?.uri.toString())
            assertEquals(90_000L, player.positionMs())
            assertEquals(AdState.Clean, player.adState.value)

            player.playClip("https://clips.test/a-1080.mp4")
            assertNull(player.lastParserFactory)
            assertEquals("https://clips.test/a-1080.mp4", player.player.currentMediaItem?.localConfiguration?.uri.toString())
        } finally {
            player.release()
        }
    }

    /**
     * Review Focus 6: a past broadcast still being recorded is "live" to the player too. Only a live stream goes back to
     * the live edge when it plays again; on the emulator the recording VOD opened at its end instead of its start.
     */
    @Test
    fun onlyALiveStreamJumpsToTheLiveEdge() {
        assertTrue(jumpsToLiveEdge(liveStream = true, itemLive = true, liveOffsetMs = 60_000))
        assertFalse(jumpsToLiveEdge(liveStream = false, itemLive = true, liveOffsetMs = 60_000))
        assertFalse(jumpsToLiveEdge(liveStream = true, itemLive = true, liveOffsetMs = 2_000))

        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            player.play("lunaplays", "https://usher.test/api/v2/channel/hls/lunaplays.m3u8")
            assertTrue(player.playingLiveStream)
            player.playVod("https://usher.test/vod/1.m3u8", startMs = 0)
            assertFalse(player.playingLiveStream)
            player.play("lunaplays", "https://usher.test/api/v2/channel/hls/lunaplays.m3u8")
            player.playClip("https://clips.test/a.mp4")
            assertFalse(player.playingLiveStream)
        } finally {
            player.release()
        }
    }

    /**
     * ExoPlayer takes a start of exactly 0 as "the default position", which for a broadcast still being recorded is its
     * live edge (seen on the emulator): from the start is asked as 1 ms.
     */
    @Test
    fun aVodFromTheStartIsNotLeftToTheDefaultPosition() {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            player.playVod("https://usher.test/vod/1.m3u8", startMs = 0)
            assertEquals(1L, player.player.currentPosition)
        } finally {
            player.release()
        }
    }

    @Test
    fun seekByStaysInsideTheVideo() {
        assertEquals(0L, seekTarget(positionMs = 4_000, deltaMs = -10_000, durationMs = 60_000))
        assertEquals(60_000L, seekTarget(positionMs = 55_000, deltaMs = 30_000, durationMs = 60_000))
        assertEquals(40_000L, seekTarget(positionMs = 30_000, deltaMs = 10_000, durationMs = 60_000))
        // Before the length is known, only the start bounds it.
        assertEquals(40_000L, seekTarget(positionMs = 30_000, deltaMs = 10_000, durationMs = 0))
    }

    @Test
    fun togglePausePausesAndResumes() {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            player.playVod("https://usher.test/vod/1.m3u8", startMs = 0)
            assertFalse(player.paused.value)
            player.togglePause()
            assertTrue(player.paused.value)
            player.togglePause()
            assertFalse(player.paused.value)
        } finally {
            player.release()
        }
    }

    /** Waiting for its first data, the video stands still, and its bar is a straight line (docs, "Material 3 Expressive", rule 2). */
    @Test
    fun aVideoWaitingForDataDoesNotMove() {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            player.playVod("https://usher.test/vod/1.m3u8", startMs = 0)
            assertFalse(player.paused.value)
            assertFalse(player.player.isPlaying)
            assertFalse(player.moving.value)
        } finally {
            player.release()
        }
    }

    @Test
    fun selectQualityCapsVideoHeight() {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            player.selectQuality(Quality(720, 60f))
            assertEquals(720, player.player.trackSelectionParameters.maxVideoHeight)
            assertEquals(720, player.player.trackSelectionParameters.minVideoHeight)

            player.selectQuality(null)
            assertEquals(Int.MAX_VALUE, player.player.trackSelectionParameters.maxVideoHeight)
            assertEquals(0, player.player.trackSelectionParameters.minVideoHeight)
        } finally {
            player.release()
        }
    }

    /** Proxies are switched on per playback, by the view model, once it knows the channel has no readable recording. */
    @Test
    fun proxiesReachTheSplicerOnlyWhenSwitchedOn() {
        val player = LivePlayer(
            ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null },
            proxyTypes = listOf("proxy:a"),
        )
        try {
            player.play("lunaplays", "https://usher.test/api/v2/channel/hls/lunaplays.m3u8")
            assertEquals(emptyList<String>(), player.splicerProxyTypes())

            player.useProxies(true)
            assertEquals(listOf("proxy:a"), player.splicerProxyTypes())

            player.useProxies(false)
            assertEquals(emptyList<String>(), player.splicerProxyTypes())
        } finally {
            player.release()
        }
    }

    @Test
    fun recordingStartsBehindTheEdge() {
        assertEquals(570_000L, recordingStartMs(durationMs = 600_000, behindLiveMs = 30_000))
        assertEquals(0L, recordingStartMs(durationMs = 600_000, behindLiveMs = 900_000))
    }

    @Test
    fun behindIsWhatIsLeftOfTheRecording() {
        assertEquals(18_000L, behindMs(durationMs = 600_000, positionMs = 582_000))
        assertEquals(0L, behindMs(durationMs = 600_000, positionMs = 600_500))
    }

    /** Plan 7: during an ad break the live stream's recording plays, and it has no ads: no splicer, no live-edge jump. */
    @Test
    fun aRecordingPlaysWithoutTheSplicer() {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            player.play("lunaplays", "https://usher.test/api/v2/channel/hls/lunaplays.m3u8")
            player.playRecording("https://usher.test/vod/2958400574.m3u8", behindLiveMs = 0)

            assertNull(player.lastParserFactory)
            assertFalse(player.playingLiveStream)
            val item = player.player.currentMediaItem
            assertEquals("https://usher.test/vod/2958400574.m3u8", item?.localConfiguration?.uri.toString())
            assertEquals(15_000L, item?.liveConfiguration?.targetOffsetMs)
            assertEquals(AdState.Clean, player.adState.value)
            assertEquals("nothing known yet is not behind", 0L, player.behindLiveMs())
        } finally {
            player.release()
        }
    }

    @Test
    fun setSpeedChangesThePlayer() {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            player.playVod("https://usher.test/vod/1.m3u8", startMs = 0)
            player.setSpeed(1.5f)

            assertEquals(1.5f, player.player.playbackParameters.speed, 0f)
            assertEquals(1.5f, player.speed.value, 0f)
        } finally {
            player.release()
        }
    }

    /** A live is never sped up: whatever starts, starts at 1×. */
    @Test
    fun everyPlayStartsAtNormalSpeed() {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            val starts = listOf<() -> Unit>(
                { player.play("lunaplays", "https://usher.test/api/v2/channel/hls/lunaplays.m3u8") },
                { player.playVod("https://usher.test/vod/1.m3u8", startMs = 0) },
                { player.playRecording("https://usher.test/vod/2.m3u8", behindLiveMs = 0) },
                { player.playClip("https://clips.test/1.mp4") },
            )
            for (start in starts) {
                player.setSpeed(2f)
                start()
                assertEquals(1f, player.player.playbackParameters.speed, 0f)
                assertEquals(1f, player.speed.value, 0f)
            }
        } finally {
            player.release()
        }
    }
}
