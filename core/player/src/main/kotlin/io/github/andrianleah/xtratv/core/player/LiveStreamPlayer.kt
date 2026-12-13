package io.github.andrianleah.xtratv.core.player

import androidx.media3.common.Player
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** What the player screen needs from the app's one live player; [LivePlayer] is the real one. */
interface LiveStreamPlayer {
    val adState: StateFlow<AdState>

    /** The video renditions of the current stream, highest first. */
    val qualities: StateFlow<List<Quality>>

    /** The stream ended, or its playlist stopped loading: time to check whether it is still live. */
    val ended: Flow<Unit>

    /** The Media3 player to show in a `PlayerView`; null in tests. */
    val mediaPlayer: Player?

    fun play(channel: String, masterUrl: String)

    fun stop()

    /** Caps the video at [quality]; null lets the player adapt (Auto). */
    fun selectQuality(quality: Quality?)
}
