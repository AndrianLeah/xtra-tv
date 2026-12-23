package io.github.andrianleah.xtratv.core.player

import java.util.concurrent.TimeUnit
import org.robolectric.Shadows.shadowOf
import org.junit.Assert.assertThrows
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParserFactory
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.common.Tracks
import androidx.media3.common.TrackGroup
import androidx.media3.common.MimeTypes
import androidx.media3.common.Format
import android.os.Looper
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
import org.junit.Assert.assertNotNull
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
            assertNotNull(player.lastParserFactory)
            player.playVod("https://usher.test/vod/1.m3u8", startMs = 0)
            assertNull(player.lastParserFactory)
            player.play("lunaplays", "https://usher.test/api/v2/channel/hls/lunaplays.m3u8")
            player.playClip("https://clips.test/a.mp4")
            assertNull(player.lastParserFactory)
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
            assertNull(player.lastParserFactory)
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

    private fun withPlayer(test: (LivePlayer) -> Unit) {
        val player = LivePlayer(ApplicationProvider.getApplicationContext(), OkHttpClient(), CandidateMasterSource { _, _, _ -> null })
        try {
            test(player)
        } finally {
            player.release()
        }
    }

    /** The media session outlives the screens: a play key on a list must find nothing to start, or the old stream is heard and not seen. */
    @Test
    fun stopLeavesNothingForThePlayKeyToStart() = withPlayer { player ->
        val ends = mutableListOf<Unit>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch { player.ended.collect { ends += it } }
        for (start in listOf({ player.play("lunaplays", "https://usher.test/luna.m3u8") }, { player.playVod("https://usher.test/vod/1.m3u8", startMs = 0) })) {
            start()
            player.stop()
            assertEquals(0, player.player.mediaItemCount)
            assertFalse(player.player.playWhenReady)
            assertFalse("stopped is not paused", player.paused.value)
            assertNull(player.lastParserFactory)

            player.player.prepare()
            player.player.play()
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(player.player.isPlaying)
            assertEquals("the end of nothing is no stream's end", emptyList<Unit>(), ends)
            player.stop()
        }
        scope.cancel()
    }

    /** Whichever comes first, the choice or the stream: the splicer looks for copies of the chosen quality. */
    @Test
    fun aQualityChosenBeforeTheStreamReachesItsSplicer() = withPlayer { player ->
        player.selectQuality(Quality(720, 60f))
        player.play("lunaplays", "https://usher.test/luna.m3u8")
        assertEquals(720 to 60f, player.splicerLimit())

        player.play("mia", "https://usher.test/mia.m3u8")
        assertEquals("the next stream too", 720 to 60f, player.splicerLimit())

        player.selectQuality(null)
        assertNull(player.splicerLimit())
    }

    /** The port keeps its limit to itself, and is left as upstream has it. */
    private fun LivePlayer.splicerLimit(): Any? =
        ControlledVaftPlaylist::class.java.getDeclaredField("alternateQualityLimit").apply { isAccessible = true }.get(splicer)

    @Test
    fun adStateFollowsTheSplicer() {
        val first = ControlledVaftPlaylist.PLAYER_TYPES.first()
        assertEquals(AdState.Waiting, adStateOf(waiting = true, stalled = false, buffering = true, playerType = "embed", height = 720, frameRate = 60f))
        assertEquals(AdState.Clean, adStateOf(waiting = false, stalled = false, buffering = true, playerType = null, height = null, frameRate = null))
        assertEquals(AdState.Clean, adStateOf(waiting = false, stalled = false, buffering = true, playerType = first, height = null, frameRate = null))
        assertEquals(AdState.AlternateSource("embed", 720, 60f), adStateOf(waiting = false, stalled = false, buffering = true, playerType = "embed", height = 720, frameRate = 60f))
        assertEquals("a copy without a frame rate", AdState.AlternateSource("embed", 720, null), adStateOf(waiting = false, stalled = false, buffering = true, playerType = "embed", height = 720, frameRate = -1f))
    }

    private fun video(height: Int, frameRate: Float) = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).setHeight(height).setFrameRate(frameRate).build()

    private fun group(vararg formats: Format) = Tracks.Group(TrackGroup(*formats), true, IntArray(formats.size), BooleanArray(formats.size))

    @Test
    fun theQualitiesAreTheVideoTracksHighestFirst() {
        val audio = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).build()
        val tracks = Tracks(listOf(group(video(480, Format.NO_VALUE.toFloat()), video(1080, 60f), video(720, 30f)), group(audio), group(video(720, 60f), video(1080, 60f))))
        assertEquals(listOf(Quality(1080, 60f), Quality(720, 60f), Quality(720, 30f), Quality(480, 30f)), qualitiesOf(tracks))
        assertEquals("a new source, before its tracks", emptyList<Quality>(), qualitiesOf(Tracks.EMPTY))
    }

    private fun master(vararg heights: Int) = heights.joinToString("\n", prefix = "#EXTM3U\n") {
        "#EXT-X-STREAM-INF:BANDWIDTH=${it * 1_000},RESOLUTION=${it * 16 / 9}x$it,FRAME-RATE=60.000,CODECS=\"avc1.64002A\"\nhttps://edge.test/$it.m3u8"
    }

    private fun media(title: String) = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:2\n#EXT-X-MEDIA-SEQUENCE:10\n" +
        "#EXT-X-PROGRAM-DATE-TIME:2026-12-23T12:00:00.000Z\n" + (10..14).joinToString("\n") { "#EXTINF:2.000,$title\n$it.ts" }

    private fun PlaylistReader.media(height: Int, title: String) {
        factory.createPlaylistParser(master, null).parse(Uri.parse("https://edge.test/$height.m3u8"), this@LivePlayerTest.media(title).byteInputStream())
    }

    private class PlaylistReader(val factory: HlsPlaylistParserFactory, raw: String) {
        val master = factory.createPlaylistParser().parse(Uri.parse("https://usher.test/luna.m3u8"), raw.byteInputStream()) as HlsMultivariantPlaylist
    }

    /** Media3 loads the master's first rendition, then refreshes only the one it plays: the wait of the first is not the picture's. */
    @Test
    fun theAdStateIsTheOneOfTheRenditionThatPlays() = withPlayer { player ->
        player.play("lunaplays", "https://usher.test/luna.m3u8")
        val reader = PlaylistReader(checkNotNull(player.lastParserFactory), master(1080, 720))
        assertThrows(ControlledVaftPlaylist.WaitingForVerifiedMediaException::class.java) { reader.media(1080, "Amazon|1") }
        reader.media(720, "live")
        shadowOf(Looper.getMainLooper()).idleFor(1_100, TimeUnit.MILLISECONDS)
        assertEquals(AdState.Waiting, player.adState.value)

        val played = MediaLoadData(C.DATA_TYPE_MEDIA, C.TRACK_TYPE_DEFAULT, reader.master.variants.first { it.format.height == 720 }.format, C.SELECTION_REASON_ADAPTIVE, null, 0, 0)
        player.player.analyticsCollector.onDownstreamFormatChanged(0, null, played)
        shadowOf(Looper.getMainLooper()).idleFor(1_100, TimeUnit.MILLISECONDS)
        assertEquals(AdState.Clean, player.adState.value)
    }

    @Test
    fun theQualityOnScreenIsTheRenditionsAndGoesWithTheStream() = withPlayer { player ->
        player.play("lunaplays", "https://usher.test/luna.m3u8")
        assertNull(player.playingQuality.value)
        player.player.analyticsCollector.onVideoInputFormatChanged(video(720, 60f), null)
        assertEquals(Quality(720, 60f), player.playingQuality.value)
        player.stop()
        assertNull(player.playingQuality.value)
    }

    /** A break in mid-stream with no clean copy anywhere: what is buffered plays, then it is a wait like the one at the start. */
    @Test
    fun aStallIsAWaitOnceTheBufferIsEmpty() {
        assertEquals(AdState.Clean, adStateOf(waiting = false, stalled = true, buffering = false, playerType = null, height = null, frameRate = null))
        assertEquals(AdState.Waiting, adStateOf(waiting = false, stalled = true, buffering = true, playerType = null, height = null, frameRate = null))
        assertEquals("rebuffering without an ad", AdState.Clean, adStateOf(waiting = false, stalled = false, buffering = true, playerType = null, height = null, frameRate = null))
    }
}
