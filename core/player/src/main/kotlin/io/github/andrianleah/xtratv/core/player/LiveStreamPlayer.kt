package io.github.andrianleah.xtratv.core.player

import androidx.media3.common.Player
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** What the player screens need from the app's one player (live streams, past broadcasts, clips); [LivePlayer] is the real one. */
interface LiveStreamPlayer {
    val adState: StateFlow<AdState>

    /** The video renditions of the current stream, highest first. */
    val qualities: StateFlow<List<Quality>>

    /** The rendition on screen now; null until there is one, and while nothing plays. */
    val playingQuality: StateFlow<Quality?>

    /** The stream ended, or its playlist stopped loading: time to check whether it is still live. */
    val ended: Flow<Unit>

    /** The Media3 player to show in a `PlayerView`; null in tests. */
    val mediaPlayer: Player?

    /** True while paused, by [togglePause] or the remote's play/pause key. */
    val paused: StateFlow<Boolean>

    /**
     * True while the video moves: it plays, neither paused nor waiting for data (Media3's `isPlaying`). A bar is a wave
     * only then (docs, "Material 3 Expressive", rule 2).
     */
    val moving: StateFlow<Boolean>

    /** The playback speed, one of [PlaybackSpeeds]; 1 whenever something starts. */
    val speed: StateFlow<Float>

    fun play(channel: String, masterUrl: String)

    /** Lets the splicer also try the playlist proxies, for a channel with no readable recording; off until asked. */
    fun useProxies(on: Boolean) {}

    /** A past broadcast from [startMs]. No ad splicing: VOD playlists carry no ads. */
    fun playVod(url: String, startMs: Long)

    /**
     * The in-progress recording of the live stream being watched (Plan 7): no splicer, since recordings carry no ads;
     * near its live edge, or [behindLiveMs] further back.
     */
    fun playRecording(url: String, behindLiveMs: Long)

    /** How far a playing recording is behind its live edge; 0 unless a recording plays. */
    fun behindLiveMs(): Long

    /** A clip's video file. */
    fun playClip(url: String)

    fun positionMs(): Long

    /** The video's length; 0 until it is known. */
    fun durationMs(): Long

    /** Moves by [deltaMs], kept between the start and the end of the video. */
    fun seekBy(deltaMs: Long)

    /** Moves to [ms], kept as [seekBy] is. */
    fun seekTo(ms: Long)

    fun togglePause()

    /** Plays at [speed] (pitch stays natural); the next [play], [playVod], [playRecording] or [playClip] goes back to 1. */
    fun setSpeed(speed: Float)

    /** Stops and forgets what played: no key of the remote starts it again. Read [positionMs] before. */
    fun stop()

    /** Caps the video at [quality]; null lets the player adapt (Auto). */
    fun selectQuality(quality: Quality?)
}
