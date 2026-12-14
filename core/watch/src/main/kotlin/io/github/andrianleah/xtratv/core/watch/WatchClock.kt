package io.github.andrianleah.xtratv.core.watch

import kotlin.random.Random

/**
 * When to report a minute watched, ported from the original Xtra's `WatchCreditClock`: only time actually playing
 * counts (not paused, not buffering); the first minute after a random 0–59 s offset per session, then one per
 * [intervalMs] of playing.
 */
class WatchClock(private val nextOffset: () -> Int = { Random.nextInt(60) }, private val intervalMs: Long = 60_000) {
    /** The session's offset in seconds, or null when no session runs. */
    var secondsOffset: Int? = null
        private set

    private var playedMs = 0L
    private var minutes = 0
    private var playing = false
    private var lastMs: Long? = null

    fun start() {
        secondsOffset = nextOffset()
        playedMs = 0
        minutes = 0
        playing = false
        lastMs = null
    }

    /** Called when playing starts or stops (pausing, buffering): time counts only while [playing]. */
    fun update(playing: Boolean, nowMs: Long) {
        lastMs?.let { if (this.playing) playedMs += (nowMs - it).coerceAtLeast(0) }
        this.playing = playing
        lastMs = nowMs
    }

    /** The minute to report now (1, 2, …), or null when none is due. */
    fun takeMinuteIfDue(nowMs: Long): Int? {
        val offset = secondsOffset ?: return null
        update(playing, nowMs)
        if (playedMs < offset * 1_000L + minutes * intervalMs) return null
        minutes++
        return minutes
    }

    fun reset() {
        secondsOffset = null
        playing = false
        lastMs = null
    }
}
