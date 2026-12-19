package io.github.andrianleah.xtratv.core.watch

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

/** The raid card on screen: [going] once Twitch says the raid goes now. */
data class RaidState(val raid: Raid, val going: Boolean)

/**
 * What a raid does over time: its card, the one time it is followed, and the raid the person stayed away from.
 * Pure state fed by [on]; the player decides what following means.
 */
class RaidWatch(
    private val scope: CoroutineScope,
    private val nowMs: () -> Long,
    private val random: (until: Int) -> Int = Random::nextInt,
) {
    private val _card = MutableStateFlow<RaidState?>(null)
    val card: StateFlow<RaidState?> = _card.asStateFlow()

    private val _follow = MutableSharedFlow<Raid>(extraBufferCapacity = 1)

    /** Each raid at most once, when its jitter wait is over. */
    val follow: Flow<Raid> = _follow.asSharedFlow()

    private val _stayed = MutableStateFlow<Raid?>(null)

    /** The last raid the person stayed away from; null again if it is cancelled. */
    val stayed: StateFlow<Raid?> = _stayed.asStateFlow()

    /** Raids that are over for the card: stayed away from, followed or cancelled. */
    private val closed = mutableSetOf<String>()
    private var followWait: Job? = null
    private var silenceTimer: Job? = null

    fun on(event: HermesEvent) {
        when (event) {
            is HermesEvent.RaidUpdate -> update(event.raid)
            is HermesEvent.RaidGo -> go(event.raid)
            is HermesEvent.RaidCancel -> cancel(event.raidId)
            else -> Unit
        }
    }

    fun stayHere() {
        val shown = _card.value?.raid ?: return
        followWait?.cancel()
        silenceTimer?.cancel()
        closed += shown.id
        _stayed.value = shown
        _card.value = null
    }

    fun clear() {
        followWait?.cancel()
        silenceTimer?.cancel()
        followWait = null
        silenceTimer = null
        closed.clear()
        _stayed.value = null
        _card.value = null
    }

    private fun update(raid: Raid) {
        if (raid.id in closed) return
        val going = _card.value?.takeIf { it.raid.id == raid.id }?.going ?: false
        _card.value = RaidState(raid, going)
        if (going) return
        silenceTimer?.cancel()
        silenceTimer = scope.launch {
            delay(((raid.createdAtSec + raid.forceSeconds) * 1000 + SILENCE_GRACE_MS - nowMs()).coerceAtLeast(0))
            if (_card.value?.raid?.id == raid.id) _card.value = null
        }
    }

    private fun go(raid: Raid) {
        if (raid.id in closed) return
        closed += raid.id
        silenceTimer?.cancel()
        _card.value = RaidState(raid, going = true)
        followWait?.cancel()
        followWait = scope.launch {
            delay(random(raid.jitterSeconds * 1000 + 1).toLong())
            _follow.emit(raid)
            _card.value = null
        }
    }

    private fun cancel(raidId: String) {
        closed += raidId
        // A raid called off went nowhere: nothing was stayed away from.
        if (_stayed.value?.id == raidId) _stayed.value = null
        if (_card.value?.raid?.id != raidId) return
        followWait?.cancel()
        silenceTimer?.cancel()
        _card.value = null
    }

    private companion object {
        /** Past the raid's time: room for a raid seen leaving at 93 s. */
        const val SILENCE_GRACE_MS = 5_000L
    }
}
