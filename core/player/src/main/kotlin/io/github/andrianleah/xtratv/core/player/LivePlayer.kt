package io.github.andrianleah.xtratv.core.player

import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.session.MediaSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParserFactory
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.github.andreyasadchy.xtra.player.hls.AdLog
import com.github.andreyasadchy.xtra.player.hls.CandidateMasterSource
import com.github.andreyasadchy.xtra.player.hls.ControlledVaftPlaylist
import com.github.andreyasadchy.xtra.player.hls.TwitchPlaylistParserFactory
import com.github.andreyasadchy.xtra.player.hls.VaftLoadErrorHandlingPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

/** Where a seek by [deltaMs] lands: never before the start, nor past the end once the length is known. */
internal fun seekTarget(positionMs: Long, deltaMs: Long, durationMs: Long): Long {
    val target = (positionMs + deltaMs).coerceAtLeast(0)
    return if (durationMs > 0) target.coerceAtMost(durationMs) else target
}

private const val LIVE_EDGE_SLACK_MS = 10_000L

/** A recording is played this far from its end: its segments are 10 s long, and its end is about 3 s behind real time. */
private const val RECORDING_TARGET_OFFSET_MS = 15_000L

/** Where a recording [durationMs] long starts to be [behindLiveMs] behind its end; never before its start. */
internal fun recordingStartMs(durationMs: Long, behindLiveMs: Long): Long = (durationMs - behindLiveMs).coerceIn(0, durationMs)

/** How far [positionMs] is from the end of a recording [durationMs] long. */
internal fun behindMs(durationMs: Long, positionMs: Long): Long = (durationMs - positionMs).coerceAtLeast(0)

/**
 * Whether playing again goes to the live edge: only for a live stream more than 10 s behind it. A past broadcast still
 * being recorded is live to the player as well, and must stay where it is.
 */
internal fun jumpsToLiveEdge(liveStream: Boolean, itemLive: Boolean, liveOffsetMs: Long): Boolean =
    liveStream && itemLive && liveOffsetMs > LIVE_EDGE_SLACK_MS

/** One ExoPlayer for the app: live streams with every playlist passed through the ad splicer, past broadcasts and clips as they come. */
@UnstableApi
class LivePlayer(
    context: Context,
    private val http: OkHttpClient,
    private val candidates: CandidateMasterSource,
    private val log: AdLog = AdLog.Logcat,
    /** The playlist proxies' player types, tried by the splicer only while [useProxies] is on. */
    private val proxyTypes: List<String> = emptyList(),
) : LiveStreamPlayer {
    /**
     * Auto climbs as high as the network allows, the source included: a 1440p that only comes in HEVC above an H.264
     * ladder (Andrian: "Auto up to 1440p") needs codecs mixed while adapting, and no cap at the display's size.
     */
    private val trackSelector = DefaultTrackSelector(context).apply {
        setParameters(buildUponParameters().setAllowVideoMixedMimeTypeAdaptiveness(true).clearViewportSizeConstraints())
    }
    val player: ExoPlayer = ExoPlayer.Builder(context).setTrackSelector(trackSelector).build()
    override val mediaPlayer: Player get() = player

    /** Lets the remote's play/pause key reach the player. */
    private val session = MediaSession.Builder(context, player).build()

    private val _adState = MutableStateFlow<AdState>(AdState.Clean)
    override val adState: StateFlow<AdState> = _adState.asStateFlow()

    private val _qualities = MutableStateFlow<List<Quality>>(emptyList())
    override val qualities: StateFlow<List<Quality>> = _qualities.asStateFlow()

    private val _paused = MutableStateFlow(false)
    override val paused: StateFlow<Boolean> = _paused.asStateFlow()

    private val _moving = MutableStateFlow(false)
    override val moving: StateFlow<Boolean> = _moving.asStateFlow()

    private val _speed = MutableStateFlow(1f)
    override val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val ended: Flow<Unit> = _ended

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var splicer: ControlledVaftPlaylist? = null

    /** A live stream's recording is playing ([playRecording]). */
    private var playingRecording = false

    /** How far back from its end the recording starts, applied once its first timeline is known; 0 when done. */
    private var pendingBehindMs = 0L

    /** Read by the splicer on its own threads. */
    @Volatile private var proxiesOn = false

    /** A live stream is playing (not a past broadcast or a clip, even one the player sees as live). */
    internal var playingLiveStream = false
        private set

    internal var lastParserFactory: HlsPlaylistParserFactory? = null
        private set
    internal var lastLoadErrorPolicy: LoadErrorHandlingPolicy? = null
        private set

    init {
        player.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                _qualities.value = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
                    .flatMap { group -> (0 until group.length).map { group.getTrackFormat(it) } }
                    .filter { it.height > 0 }
                    .map { Quality(it.height, if (it.frameRate > 0f) it.frameRate else 30f) }
                    .distinct()
                    .sortedWith(compareByDescending<Quality> { it.height }.thenByDescending { it.frameRate })
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                if (pendingBehindMs > 0 && durationMs() > 0) {
                    player.seekTo(recordingStartMs(durationMs(), pendingBehindMs))
                    pendingBehindMs = 0
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) _ended.tryEmit(Unit)
            }

            // Moving only while it really plays: buffering, paused or ended, the video stands still.
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _moving.value = isPlaying
            }

            override fun onPlayerError(error: PlaybackException) {
                _ended.tryEmit(Unit)
            }

            // Back from a pause (play/pause key), a live stream resumes at the live edge.
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                _paused.value = !playWhenReady
                if (playWhenReady && jumpsToLiveEdge(playingLiveStream, player.isCurrentMediaItemLive, player.currentLiveOffset)) {
                    player.seekToDefaultPosition()
                }
            }
        })
        scope.launch {
            while (isActive) {
                _adState.value = sample()
                delay(1_000)
            }
        }
    }

    override fun play(channel: String, masterUrl: String) {
        setSpeed(1f)
        playingLiveStream = true
        playingRecording = false
        pendingBehindMs = 0
        splicer?.close()
        _adState.value = AdState.Clean
        val network = OkHttpDataSource.Factory(http)
        val splicer = ControlledVaftPlaylist(network, candidates, channel, ConcurrentHashMap(), log, proxyTypes = ::splicerProxyTypes)
            .also { splicer = it }
        val parserFactory = TwitchPlaylistParserFactory(splicer::transform).also { lastParserFactory = it }
        val loadErrorPolicy = VaftLoadErrorHandlingPolicy().also { lastLoadErrorPolicy = it }
        val source = HlsMediaSource.Factory(network)
            .setPlaylistParserFactory(parserFactory)
            .setLoadErrorHandlingPolicy(loadErrorPolicy)
            .createMediaSource(
                MediaItem.Builder().setUri(masterUrl).setMimeType(MimeTypes.APPLICATION_M3U8).build(),
            )
        player.setMediaSource(source)
        player.prepare()
        player.playWhenReady = true
    }

    override fun useProxies(on: Boolean) {
        proxiesOn = on
    }

    /** What the splicer is offered as proxy candidates right now. */
    internal fun splicerProxyTypes(): List<String> = if (proxiesOn) proxyTypes else emptyList()

    override fun playVod(url: String, startMs: Long) {
        setSpeed(1f)
        dropSplicer()
        val source = HlsMediaSource.Factory(OkHttpDataSource.Factory(http))
            .createMediaSource(MediaItem.Builder().setUri(url).setMimeType(MimeTypes.APPLICATION_M3U8).build())
        // ExoPlayer takes a start of exactly 0 as "the default position": the live edge of a broadcast still being
        // recorded. 1 ms is the start, and is honoured.
        playingRecording = false
        pendingBehindMs = 0
        player.setMediaSource(source, maxOf(startMs, 1))
        player.prepare()
        player.playWhenReady = true
    }

    override fun playRecording(url: String, behindLiveMs: Long) {
        setSpeed(1f)
        dropSplicer()
        playingRecording = true
        pendingBehindMs = behindLiveMs.coerceAtLeast(0)
        val item = MediaItem.Builder().setUri(url).setMimeType(MimeTypes.APPLICATION_M3U8)
            .setLiveConfiguration(MediaItem.LiveConfiguration.Builder().setTargetOffsetMs(RECORDING_TARGET_OFFSET_MS).build())
            .build()
        // The default position is the live edge, less the target offset; further back once the length is known.
        player.setMediaSource(HlsMediaSource.Factory(OkHttpDataSource.Factory(http)).createMediaSource(item))
        player.prepare()
        player.playWhenReady = true
    }

    override fun behindLiveMs(): Long = if (playingRecording && durationMs() > 0) behindMs(durationMs(), positionMs()) else 0L

    override fun playClip(url: String) {
        setSpeed(1f)
        dropSplicer()
        playingRecording = false
        pendingBehindMs = 0
        player.setMediaSource(ProgressiveMediaSource.Factory(OkHttpDataSource.Factory(http)).createMediaSource(MediaItem.fromUri(url)))
        player.prepare()
        player.playWhenReady = true
    }

    override fun positionMs(): Long = player.currentPosition

    override fun durationMs(): Long = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L

    override fun seekBy(deltaMs: Long) = player.seekTo(seekTarget(player.currentPosition, deltaMs, durationMs()))

    override fun togglePause() {
        player.playWhenReady = !player.playWhenReady
        _paused.value = !player.playWhenReady
    }

    override fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        _speed.value = speed
    }

    /** Past broadcasts and clips play as they come: the live splicer and its state go. */
    private fun dropSplicer() {
        playingLiveStream = false
        splicer?.close()
        splicer = null
        lastParserFactory = null
        lastLoadErrorPolicy = null
        _adState.value = AdState.Clean
    }

    override fun stop() = player.stop()

    override fun selectQuality(quality: Quality?) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().apply {
            if (quality == null) {
                setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE).setMinVideoSize(0, 0)
                setMaxVideoFrameRate(Int.MAX_VALUE).setMinVideoFrameRate(0)
            } else {
                setMaxVideoSize(Int.MAX_VALUE, quality.height).setMinVideoSize(0, quality.height)
                setMaxVideoFrameRate(kotlin.math.ceil(quality.frameRate).toInt())
            }
        }.build()
        splicer?.setAlternateQualityLimit(quality?.height, quality?.frameRate)
    }

    fun release() {
        scope.cancel()
        session.release()
        splicer?.close()
        splicer = null
        player.release()
    }

    private fun sample(): AdState {
        val splicer = splicer ?: return AdState.Clean
        if (splicer.isWaiting()) return AdState.Waiting
        val epochUs = programTimeUs() ?: return AdState.Clean
        val playerType = splicer.playerTypeAt(epochUs) ?: return AdState.Clean
        return if (playerType == ControlledVaftPlaylist.PLAYER_TYPES.first()) {
            AdState.Clean
        } else {
            val format = splicer.formatAt(epochUs)
            AdState.AlternateSource(playerType, format?.height, format?.frameRate?.takeIf { it > 0f })
        }
    }


    /** Program date-time of the playing position: the published playlist starts at its first segment's time. */
    private fun programTimeUs(): Long? {
        val timeline = player.currentTimeline
        if (timeline.isEmpty) return null
        val window = timeline.getWindow(player.currentMediaItemIndex, Timeline.Window())
        if (window.windowStartTimeMs == C.TIME_UNSET) return null
        return (window.windowStartTimeMs + player.currentPosition) * 1_000L
    }
}
