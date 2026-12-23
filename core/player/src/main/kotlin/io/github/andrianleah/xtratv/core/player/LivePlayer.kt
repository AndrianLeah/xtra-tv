package io.github.andrianleah.xtratv.core.player

import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import android.content.Context
import androidx.media3.common.C
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.common.Format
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
import kotlinx.coroutines.Job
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

/**
 * What the viewer watches while the splicer publishes from [playerType] (null: nothing it knows at this position).
 * [waiting]: it has published nothing yet. [stalled]: it has nothing to publish in place of an ad; that is a wait only once
 * the player is [buffering] too, what it had left having played.
 */
internal fun adStateOf(waiting: Boolean, stalled: Boolean, buffering: Boolean, playerType: String?, height: Int?, frameRate: Float?): AdState = when {
    waiting || (stalled && buffering) -> AdState.Waiting
    playerType == null || playerType == ControlledVaftPlaylist.PLAYER_TYPES.first() -> AdState.Clean
    else -> AdState.AlternateSource(playerType, height, frameRate?.takeIf { it > 0f })
}

/** The rendition [format] is; null for a track without a picture. A playlist that gives no frame rate means 30. */
@UnstableApi
internal fun qualityOf(format: Format): Quality? =
    if (format.height > 0) Quality(format.height, if (format.frameRate > 0f) format.frameRate else 30f) else null

/** The video renditions of [tracks], highest first, each once. */
@UnstableApi
internal fun qualitiesOf(tracks: Tracks): List<Quality> = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
    .flatMap { group -> (0 until group.length).mapNotNull { qualityOf(group.getTrackFormat(it)) } }
    .distinct()
    .sortedWith(compareByDescending<Quality> { it.height }.thenByDescending { it.frameRate })

/** What the player was last asked to play: it says who handles the ads, where a pause resumes and how far behind live the picture is. */
private sealed interface Playback {
    /** Nothing: before the first play, and after a stop. */
    data object None : Playback

    /** A live stream, its playlists passed through [splicer]. */
    @UnstableApi
    class Live(val splicer: ControlledVaftPlaylist, val parserFactory: HlsPlaylistParserFactory, val loadErrorPolicy: LoadErrorHandlingPolicy) : Playback

    /** The recording of a live stream; [pendingBehindMs] is how far back from its end it starts, applied once its first timeline is known, 0 when done. */
    class Recording(var pendingBehindMs: Long) : Playback

    /** A past broadcast or a clip. */
    data object OnDemand : Playback
}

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

    private val _playingQuality = MutableStateFlow<Quality?>(null)
    override val playingQuality: StateFlow<Quality?> = _playingQuality.asStateFlow()

    private val _paused = MutableStateFlow(false)
    override val paused: StateFlow<Boolean> = _paused.asStateFlow()

    private val _moving = MutableStateFlow(false)
    override val moving: StateFlow<Boolean> = _moving.asStateFlow()

    private val _speed = MutableStateFlow(1f)
    override val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val ended: Flow<Unit> = _ended

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var playback: Playback = Playback.None
    private val live get() = playback as? Playback.Live

    /** Reads the splicer's state once a second, only while a live stream plays. */
    private var sampling: Job? = null

    /** The viewer's choice (null: Auto): every new splicer is told it, whichever comes first, the choice or the stream. */
    private var chosen: Quality? = null

    /** Read by the splicer on its own threads. */
    @Volatile private var proxiesOn = false

    internal val splicer: ControlledVaftPlaylist? get() = live?.splicer
    internal val lastParserFactory: HlsPlaylistParserFactory? get() = live?.parserFactory
    internal val lastLoadErrorPolicy: LoadErrorHandlingPolicy? get() = live?.loadErrorPolicy

    init {
        player.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                _qualities.value = qualitiesOf(tracks)
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                val recording = playback as? Playback.Recording ?: return
                if (recording.pendingBehindMs > 0 && durationMs() > 0) {
                    player.seekTo(recordingStartMs(durationMs(), recording.pendingBehindMs))
                    recording.pendingBehindMs = 0
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                // Preparing with nothing to play (a play key after a stop) also counts as an end to the player: not to a screen.
                if (state == Player.STATE_ENDED && playback != Playback.None) _ended.tryEmit(Unit)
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
                _paused.value = !playWhenReady && playback != Playback.None
                if (playWhenReady && jumpsToLiveEdge(live != null, player.isCurrentMediaItemLive, player.currentLiveOffset)) {
                    player.seekToDefaultPosition()
                }
            }
        })
        player.addAnalyticsListener(object : AnalyticsListener {
            // Auto changes rendition by itself: the splicer keeps a playlist per rendition, and its state is the one's that plays.
            override fun onDownstreamFormatChanged(eventTime: AnalyticsListener.EventTime, mediaLoadData: MediaLoadData) {
                mediaLoadData.trackFormat?.takeIf { it.height > 0 }?.let { live?.splicer?.selectFormat(it) }
            }

            override fun onVideoInputFormatChanged(eventTime: AnalyticsListener.EventTime, format: Format, decoderReuseEvaluation: DecoderReuseEvaluation?) {
                _playingQuality.value = qualityOf(format)
            }
        })
    }

    /** Everything that plays starts here: what played before is let go, at normal speed, from [startMs] or the source's own start. */
    private fun start(next: Playback, source: MediaSource, startMs: Long? = null) {
        reset()
        playback = next
        setSpeed(1f)
        if (startMs == null) player.setMediaSource(source) else player.setMediaSource(source, startMs)
        player.prepare()
        player.playWhenReady = true
    }

    /** What played is over: its splicer goes, and nothing of its state shows on what comes next. */
    private fun reset() {
        sampling?.cancel()
        live?.splicer?.close()
        playback = Playback.None
        _adState.value = AdState.Clean
        _playingQuality.value = null
    }

    override fun play(channel: String, masterUrl: String) {
        val network = OkHttpDataSource.Factory(http)
        val splicer = ControlledVaftPlaylist(network, candidates, channel, ConcurrentHashMap(), log, proxyTypes = ::splicerProxyTypes)
        splicer.setAlternateQualityLimit(chosen?.height, chosen?.frameRate)
        val live = Playback.Live(splicer, TwitchPlaylistParserFactory(splicer::transform), VaftLoadErrorHandlingPolicy())
        val source = HlsMediaSource.Factory(network)
            .setPlaylistParserFactory(live.parserFactory)
            .setLoadErrorHandlingPolicy(live.loadErrorPolicy)
            .createMediaSource(hls(masterUrl).build())
        start(live, source)
        sampling = scope.launch {
            while (isActive) {
                _adState.value = sample(splicer)
                delay(1_000)
            }
        }
    }

    private fun hls(url: String) = MediaItem.Builder().setUri(url).setMimeType(MimeTypes.APPLICATION_M3U8)

    override fun useProxies(on: Boolean) {
        proxiesOn = on
    }

    /** What the splicer is offered as proxy candidates right now. */
    internal fun splicerProxyTypes(): List<String> = if (proxiesOn) proxyTypes else emptyList()

    override fun playVod(url: String, startMs: Long) {
        val source = HlsMediaSource.Factory(OkHttpDataSource.Factory(http)).createMediaSource(hls(url).build())
        // ExoPlayer takes a start of exactly 0 as "the default position": the live edge of a broadcast still being
        // recorded. 1 ms is the start, and is honoured.
        start(Playback.OnDemand, source, maxOf(startMs, 1))
    }

    override fun playRecording(url: String, behindLiveMs: Long) {
        val item = hls(url)
            .setLiveConfiguration(MediaItem.LiveConfiguration.Builder().setTargetOffsetMs(RECORDING_TARGET_OFFSET_MS).build())
            .build()
        // The default position is the live edge, less the target offset; further back once the length is known.
        start(Playback.Recording(behindLiveMs.coerceAtLeast(0)), HlsMediaSource.Factory(OkHttpDataSource.Factory(http)).createMediaSource(item))
    }

    override fun behindLiveMs(): Long = if (playback is Playback.Recording && durationMs() > 0) behindMs(durationMs(), positionMs()) else 0L

    override fun playClip(url: String) =
        start(Playback.OnDemand, ProgressiveMediaSource.Factory(OkHttpDataSource.Factory(http)).createMediaSource(MediaItem.fromUri(url)))

    override fun positionMs(): Long = player.currentPosition

    override fun durationMs(): Long = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L

    override fun seekBy(deltaMs: Long) = player.seekTo(seekTarget(player.currentPosition, deltaMs, durationMs()))

    override fun seekTo(ms: Long) = player.seekTo(seekTarget(ms, deltaMs = 0, durationMs()))

    override fun togglePause() {
        player.playWhenReady = !player.playWhenReady
    }

    override fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        _speed.value = speed
    }

    /**
     * The media session lives as long as the app: with the video still in the player, a play key pressed on a list would
     * start it again, heard and not seen. So the player is left empty.
     */
    override fun stop() {
        reset()
        _paused.value = false
        player.playWhenReady = false
        player.stop()
        player.clearMediaItems()
    }

    override fun selectQuality(quality: Quality?) {
        chosen = quality
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().apply {
            if (quality == null) {
                setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE).setMinVideoSize(0, 0)
                setMaxVideoFrameRate(Int.MAX_VALUE).setMinVideoFrameRate(0)
            } else {
                setMaxVideoSize(Int.MAX_VALUE, quality.height).setMinVideoSize(0, quality.height)
                setMaxVideoFrameRate(kotlin.math.ceil(quality.frameRate).toInt())
            }
        }.build()
        live?.splicer?.setAlternateQualityLimit(quality?.height, quality?.frameRate)
    }

    fun release() {
        scope.cancel()
        session.release()
        live?.splicer?.close()
        player.release()
    }

    private fun sample(splicer: ControlledVaftPlaylist): AdState {
        val epochUs = programTimeUs()
        val format = epochUs?.let(splicer::formatAt)
        return adStateOf(splicer.isWaiting(), splicer.isStalled(), player.playbackState == Player.STATE_BUFFERING, epochUs?.let(splicer::playerTypeAt), format?.height, format?.frameRate)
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
