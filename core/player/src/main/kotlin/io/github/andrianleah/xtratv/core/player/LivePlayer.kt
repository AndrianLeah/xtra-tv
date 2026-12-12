package io.github.andrianleah.xtratv.core.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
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

/** One ExoPlayer for live Twitch streams, with every playlist passed through the ad splicer. */
@UnstableApi
class LivePlayer(
    context: Context,
    private val http: OkHttpClient,
    private val candidates: CandidateMasterSource,
    private val log: AdLog = AdLog.Logcat,
) {
    val player: ExoPlayer = ExoPlayer.Builder(context).build()

    private val _adState = MutableStateFlow<AdState>(AdState.Clean)
    val adState: StateFlow<AdState> = _adState.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var splicer: ControlledVaftPlaylist? = null

    internal var lastParserFactory: HlsPlaylistParserFactory? = null
        private set
    internal var lastLoadErrorPolicy: LoadErrorHandlingPolicy? = null
        private set

    init {
        scope.launch {
            while (isActive) {
                _adState.value = sample()
                delay(1_000)
            }
        }
    }

    fun play(channel: String, masterUrl: String) {
        splicer?.close()
        val network = OkHttpDataSource.Factory(http)
        val splicer = ControlledVaftPlaylist(network, candidates, channel, ConcurrentHashMap(), log).also { splicer = it }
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

    fun release() {
        scope.cancel()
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
            AdState.AlternateSource(playerType, splicer.formatAt(epochUs)?.height)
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
