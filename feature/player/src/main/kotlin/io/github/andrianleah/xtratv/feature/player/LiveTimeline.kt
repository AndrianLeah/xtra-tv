package io.github.andrianleah.xtratv.feature.player

import com.github.andreyasadchy.xtra.player.hls.AdLog
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.Recording
import io.github.andrianleah.xtratv.core.twitch.RecordingLookup
import io.github.andrianleah.xtratv.feature.player.shared.untilAnswered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Live or behind on the broadcast's in-progress recording, for one live playback (Plan 7). During an ad break with no
 * clean copy anywhere, the picture moves to the recording after [SWITCH_AFTER_WAITING_MS] and stays there; the viewer
 * rewinds into it, and comes back with Back to live. A channel with no readable recording lets the splicer try the
 * playlist proxies instead. The chat is not touched: only the picture is behind.
 *
 * The live stream itself is played by the view model ([PlayerViewModel.open], [PlayerViewModel.backToLive]), which
 * calls [reset], [started], [lookUp] and [wentLive] around it.
 */
internal class LiveTimeline(
    private val login: String,
    private val player: LiveStreamPlayer,
    private val recordings: RecordingLookup,
    private val quality: () -> Quality?,
    /** A live stream is on screen (not opening, offline or failed). */
    private val playing: () -> Boolean,
    private val scope: CoroutineScope,
    private val log: AdLog,
    /** Debug builds: this long after the stream starts, act as if no clean copy were found (`--ei forceBreak`). */
    private val forcedBreakAfterMs: Long? = null,
) {
    private val _position = MutableStateFlow<LivePosition>(LivePosition.Live)
    val position: StateFlow<LivePosition> = _position.asStateFlow()

    private val _canRewind = MutableStateFlow(false)
    /** A readable recording is known: the live bar can move into it. */
    val canRewind: StateFlow<Boolean> = _canRewind.asStateFlow()

    private val _adSkippedBehindS = MutableStateFlow<Int?>(null)
    /** The "Ad break skipped · 18 s behind" chip's seconds, for [CHIP_MS] after a switch because of an ad. */
    val adSkippedBehindS: StateFlow<Int?> = _adSkippedBehindS.asStateFlow()

    private val _backToLiveFailed = MutableStateFlow(false)
    /** The "Can't go back to live right now" notice, for [CHIP_MS] after a Back to live that could not open the live stream. */
    val backToLiveFailed: StateFlow<Boolean> = _backToLiveFailed.asStateFlow()
    private var notice: Job? = null

    /**
     * The screen shows this playback: between [stop] and [reset] (the channel's page or a past broadcast on top, sleep,
     * Home) nothing here acts on the shared player, which another screen may be using.
     */
    private var active = false

    /** The last lookup's answer; null while none has answered for this broadcast. */
    private var recording: Recording? = null
    /** A recording that ended or failed to play in this playback ([leftRecording]): not tried again. */
    private var failedVideo: String? = null
    private var lookup: Deferred<Recording>? = null
    /** Asks until a lookup is answered: one that fails says nothing about the recording. */
    private var asking: Job? = null
    /** The recording on screen has played for [WORKS_AFTER_MS]: it works, whatever stops it later. */
    private var works = false
    private var worksTimer: Job? = null
    private var chip: Job? = null

    private val forced = MutableStateFlow(false)
    private var forceTimer: Job? = null

    /** Counts a pause while live with a readable recording; [pausedMs] is how long it has lasted. */
    private var pauseClock: Job? = null
    private var pausedMs = 0L

    init {
        // A wait for a clean copy that lasts 2 s moves the picture to the recording.
        scope.launch {
            combine(player.adState, _position, forced) { ad, at, force -> (ad is AdState.Waiting || force) && at == LivePosition.Live }
                .distinctUntilChanged()
                .collectLatest { waiting ->
                    if (!waiting) return@collectLatest
                    delay(SWITCH_AFTER_WAITING_MS)
                    if (active && playing()) skipBreak()
                }
        }
        scope.launch { player.paused.collect { paused -> if (paused) paused() else resumed() } }
    }

    /** How far behind live the picture is; 0 while live. Read by the screen while its controls show, as the VOD's position. */
    fun behindMs(): Long = if (_position.value is LivePosition.Behind) player.behindLiveMs() else 0L

    /** The screen stops: a pause in progress is no longer counted, and a lookup in flight no longer answers. */
    fun stop() {
        active = false
        stopPauseClock()
        forgetLookup()
        worksTimer?.cancel()
        forceTimer?.cancel()
    }

    private fun forgetLookup() {
        asking?.cancel()
        lookup?.cancel()
        lookup = null
    }

    /** A new live playback: live, no recording known, proxies off until this channel's lookup answers. */
    fun reset() {
        stop()
        forced.value = false
        recording = null
        failedVideo = null
        _canRewind.value = false
        chip?.cancel()
        _adSkippedBehindS.value = null
        dropNotice()
        _position.value = LivePosition.Live
        player.useProxies(false)
        active = true
    }

    /**
     * The recording ended or failed to play, and the live stream is resolved again ([PlayerViewModel.recover]): unless it
     * had played for a while (the network dropped), it is not tried again in this playback, so a recording that cannot
     * play never loops into the error screen.
     */
    fun leftRecording() {
        worksTimer?.cancel()
        if (works) return
        failedVideo = (recording as? Recording.Readable)?.videoId ?: failedVideo
        recording = Recording.None
        _canRewind.value = false
        log.event("recording_failed", mapOf("channel" to login))
    }

    /** The stream has just been opened: its recording is looked up, and a debug build's forced break counts from here. */
    fun started() {
        lookUp()
        forcedBreakAfterMs?.let { after ->
            forceTimer = scope.launch {
                delay(after)
                log.event("forced_break", mapOf("channel" to login))
                forced.value = true
            }
        }
    }

    /**
     * Looks the recording up in the background; the stream does not wait for it. What was known is forgotten: a broadcast
     * that ended and restarted has another one.
     */
    fun lookUp() {
        forgetLookup()
        recording = null
        _canRewind.value = false
        asking = scope.launch { val _ = untilAnswered { ask().await().takeUnless { it == Recording.Unknown } } }
    }

    private fun ask(): Deferred<Recording> = scope.async { learn(recordings.find(login)) }.also { lookup = it }

    /** The live stream plays again ([why]: the viewer's Back to live, or a recovery): proxies as the last lookup said. */
    fun wentLive(why: String) {
        val wasBehind = _position.value != LivePosition.Live
        chip?.cancel()
        _adSkippedBehindS.value = null
        dropNotice()
        _position.value = LivePosition.Live
        player.useProxies(recording == Recording.None)
        if (wasBehind) log.event("back_to_live", mapOf("channel" to login, "why" to why))
    }

    /** Back to live could not open the live stream: the recording plays on, and the notice says so for [CHIP_MS]. */
    fun liveUnavailable() {
        log.event("back_to_live_failed", mapOf("channel" to login))
        notice?.cancel()
        notice = scope.launch {
            _backToLiveFailed.value = true
            delay(CHIP_MS)
            _backToLiveFailed.value = false
        }
    }

    private fun dropNotice() {
        notice?.cancel()
        _backToLiveFailed.value = false
    }

    /** Live: into the recording, [stepMs] behind its edge (when one is readable). Behind: back by [stepMs]. */
    fun rewind(stepMs: Long) {
        when (_position.value) {
            LivePosition.Live -> (recording as? Recording.Readable)?.let { switchTo(it, stepMs, BehindReason.Rewind) }
            is LivePosition.Behind -> player.seekBy(-stepMs)
        }
    }

    /** Behind: forward by [stepMs], staying on the recording even at its end. Live: nothing. */
    fun forward(stepMs: Long) {
        if (_position.value is LivePosition.Behind) player.seekBy(stepMs)
    }

    private suspend fun skipBreak() {
        var found = (recording as? Recording.Readable) ?: lookAgain()
        while (found == Recording.Unknown) {
            delay(ASK_IN_BREAK_MS)
            found = lookAgain()
        }
        // Nothing readable: the splicer (proxies included) keeps looking, under today's "Skipping an ad" wait.
        if (found !is Recording.Readable) return
        if (_position.value != LivePosition.Live || (player.adState.value !is AdState.Waiting && !forced.value)) return
        forced.value = false
        switchTo(found, 0, BehindReason.AdBreak)
        showChip()
    }

    /** A stream that has just started may not have had its recording at the first lookup. */
    private suspend fun lookAgain(): Recording = (lookup?.takeIf { it.isActive } ?: ask()).await()

    /** Keeps the lookup's [answer] (a recording that failed here counts as none) and returns what was kept. */
    private fun learn(answer: Recording): Recording {
        val found = if (answer is Recording.Readable && answer.videoId == failedVideo) Recording.None else answer
        recording = found
        _canRewind.value = found is Recording.Readable
        when (found) {
            is Recording.Readable -> {
                log.event("recording_found", mapOf("channel" to login, "video" to found.videoId))
                // Proxies never play a channel whose recording is readable.
                player.useProxies(false)
            }
            Recording.None -> {
                log.event("recording_none", mapOf("channel" to login))
                player.useProxies(true)
                log.event("proxies_on", mapOf("channel" to login))
            }
            // Not a "no": the proxies stay off, and it is asked again.
            Recording.Unknown -> log.event("recording_unknown", mapOf("channel" to login))
        }
        return found
    }

    private fun switchTo(found: Recording.Readable, behindLiveMs: Long, reason: BehindReason) {
        // The app has one player: the chosen quality carries over (Auto stays Auto).
        player.selectQuality(quality())
        player.playRecording(found.url, behindLiveMs)
        _position.value = LivePosition.Behind(reason)
        works = false
        worksTimer?.cancel()
        worksTimer = scope.launch {
            player.moving.collectLatest { moving ->
                if (!moving) return@collectLatest
                delay(WORKS_AFTER_MS)
                works = true
            }
        }
        log.event("recording_switch", mapOf("channel" to login, "reason" to reason, "behindMs" to behindLiveMs))
    }

    /** The chip waits for the recording's length (how far behind it is), then shows for [CHIP_MS]. */
    private fun showChip() {
        chip?.cancel()
        chip = scope.launch {
            var waited = 0L
            var behind = player.behindLiveMs()
            while (behind <= 0 && waited < CHIP_WAIT_MS) {
                delay(250)
                waited += 250
                behind = player.behindLiveMs()
            }
            if (behind <= 0) return@launch
            _adSkippedBehindS.value = ((behind + 500) / 1_000).toInt()
            delay(CHIP_MS)
            _adSkippedBehindS.value = null
        }
    }

    /**
     * A pause while live, on a channel with a readable recording, is counted in [PAUSE_TICK_MS] steps (a few hundred
     * milliseconds of error are fine): one longer than [PAUSE_TO_RECORDING_MS] resumes on the recording ([resumed]).
     */
    private fun paused() {
        stopPauseClock()
        if (!active || _position.value != LivePosition.Live || recording !is Recording.Readable) return
        pauseClock = scope.launch {
            while (true) {
                delay(PAUSE_TICK_MS)
                pausedMs += PAUSE_TICK_MS
            }
        }
    }

    /** Back from a long pause, the picture continues from the paused moment on the recording instead of jumping to live. */
    private fun resumed() {
        val counted = pauseClock != null
        val longMs = pausedMs
        stopPauseClock()
        val found = recording as? Recording.Readable ?: return
        if (counted && longMs > PAUSE_TO_RECORDING_MS && _position.value == LivePosition.Live && playing()) {
            switchTo(found, longMs, BehindReason.Pause)
        }
    }

    private fun stopPauseClock() {
        pauseClock?.cancel()
        pauseClock = null
        pausedMs = 0
    }

    companion object {
        const val SWITCH_AFTER_WAITING_MS = 2_000L
        const val PAUSE_TO_RECORDING_MS = 10_000L
        const val CHIP_MS = 5_000L
        const val WORKS_AFTER_MS = 10_000L
        const val ASK_IN_BREAK_MS = 3_000L
        private const val CHIP_WAIT_MS = 10_000L
        private const val PAUSE_TICK_MS = 500L
    }
}
