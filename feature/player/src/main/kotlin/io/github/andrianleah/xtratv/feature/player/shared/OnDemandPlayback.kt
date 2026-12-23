package io.github.andrianleah.xtratv.feature.player.shared

import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/**
 * What a past broadcast and a clip do alike with the app's one [player]: they own it from [open] to [leave] only. Left in
 * the back stack, the player is another screen's: its end is not theirs, and they stop nothing.
 */
internal class OnDemandPlayback(
    private val player: LiveStreamPlayer,
    /** How close to its end a video that stopped has ended, rather than failed. */
    private val endSlackMs: Long,
    /** The length Twitch gives, for as long as the player knows none; 0 when unknown. */
    private val listedLengthMs: () -> Long,
) {
    /** The screen shows this video. */
    var active = false
        private set

    /** Each time the video stops by itself: true when it had ended, false when it failed. */
    val ends: Flow<Boolean> = player.ended.filter { active }.map {
        val length = lengthMs()
        length > 0 && player.positionMs() >= length - endSlackMs
    }

    fun open() {
        active = true
    }

    /** The screen goes: [before] (the position is still there to read), then the player stops. Nothing the second time. */
    fun leave(before: () -> Unit) {
        if (!active) return
        active = false
        before()
        player.stop()
    }

    /** The screen is back: if it had gone, [reopen], except on its end screen ([ended]), which waits as it was left. */
    fun comeBack(ended: Boolean, reopen: () -> Unit) {
        if (active) return
        if (ended) open() else reopen()
    }

    fun lengthMs(): Long = player.durationMs().takeIf { it > 0 } ?: listedLengthMs()
}
