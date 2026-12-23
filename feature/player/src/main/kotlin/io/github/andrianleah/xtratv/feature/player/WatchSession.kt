package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.quietly
import io.github.andrianleah.xtratv.core.twitch.PointsSource
import io.github.andrianleah.xtratv.core.twitch.TokenProvider
import io.github.andrianleah.xtratv.core.watch.HermesEvent
import io.github.andrianleah.xtratv.core.watch.HermesEvents
import io.github.andrianleah.xtratv.core.watch.HermesTopic
import io.github.andrianleah.xtratv.core.watch.MinuteReporter
import io.github.andrianleah.xtratv.core.watch.MinuteWatched
import io.github.andrianleah.xtratv.core.watch.Poll
import io.github.andrianleah.xtratv.core.watch.PollStatus
import io.github.andrianleah.xtratv.core.watch.Prediction
import io.github.andrianleah.xtratv.core.watch.PredictionSource
import io.github.andrianleah.xtratv.core.watch.PredictionStatus
import io.github.andrianleah.xtratv.core.watch.Raid
import io.github.andrianleah.xtratv.core.watch.RaidState
import io.github.andrianleah.xtratv.core.watch.RaidWatch
import io.github.andrianleah.xtratv.core.watch.WatchClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Makes the watch session of the live stream a player screen shows. */
fun interface WatchSessions {
    fun create(stream: LiveStream, playing: () -> Boolean, scope: CoroutineScope): WatchSession
}

/**
 * What happens on Twitch's side while a person watches [stream] (Plan 9): minutes watched reported while it actually
 * plays ([playing]), the channel points bonus claimed when Hermes offers it (and checked every minute in case the
 * socket missed it), the channel's raid, and, with the chat shown, its poll and prediction. Signed out (or a person who must sign
 * in again): only the raid, poll and prediction. Everything runs in [scope] between [start] and [stop].
 */
open class WatchSession(
    private val stream: LiveStream,
    private val people: People,
    private val tokens: TokenProvider,
    private val hermes: HermesEvents,
    private val reporter: MinuteReporter,
    private val points: PointsSource,
    private val predictions: PredictionSource,
    private val clock: WatchClock,
    private val playing: () -> Boolean,
    private val scope: CoroutineScope,
    /** The time of day, for what is sent. */
    private val now: () -> Long,
    /** Time passing, which setting the clock does not change: what was played is counted with it. */
    private val elapsed: () -> Long,
    private val log: (String) -> Unit = {},
    /** The channel's raids: it lives as long as the session, not as one Hermes subscription. */
    private val raids: RaidWatch = RaidWatch(scope, now),
) {
    private val _claimed = MutableStateFlow<Int?>(null)

    /** The points of a bonus just claimed, for the chip; null when it is not shown. */
    val claimed: StateFlow<Int?> = _claimed.asStateFlow()

    private val _poll = MutableStateFlow<Poll?>(null)
    val poll: StateFlow<Poll?> = _poll.asStateFlow()

    private val _prediction = MutableStateFlow<Prediction?>(null)
    val prediction: StateFlow<Prediction?> = _prediction.asStateFlow()

    /** The raid card; null when none is shown. */
    open val raid: StateFlow<RaidState?> get() = raids.card

    /** Each raid to follow, once, when its wait is over. Collect it for as long as the session lives. */
    open val raidFollow: Flow<Raid> get() = raids.follow

    /** The last raid the person stayed away from. */
    open val stayed: StateFlow<Raid?> get() = raids.stayed

    /** The person stays on this channel: the raid shown is not followed. */
    open fun stayHere() = raids.stayHere()

    /** A child of [scope] that lives from [start] to [stop]: everything the session launches runs in it. */
    private var session: CoroutineScope? = null
    private var listening: Job? = null
    private var chipTimer: Job? = null
    private var pollTimer: Job? = null
    private var predictionTimer: Job? = null
    private var chat = false
    private var ready = false
    private var userId: String? = null
    private var token: String? = null
    /** The broadcast the minutes are for: the stream's, until one restarts. */
    private val broadcast = MutableStateFlow(stream.streamId)
    private val pending = mutableSetOf<String>()
    private val recent = LinkedHashSet<String>()

    private val signedIn get() = userId != null && token != null

    open fun start(chatShown: Boolean) {
        stop()
        chat = chatShown
        val session = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
        this.session = session
        session.launch {
            val person = people.current.value?.takeUnless { it.needsSignIn }
            val id = person?.twitchId
            val accessToken = if (id != null) quietly { tokens.current()?.accessToken } else null
            if (id != null && accessToken != null) {
                userId = id
                token = accessToken
            }
            ready = true
            listen()
            if (chat) launch { snapshot() }
            if (signedIn) {
                launch { minutes() }
                launch {
                    while (true) {
                        fallback()
                        delay(CHECK_MS)
                    }
                }
            }
        }
    }

    /** The channel's broadcast restarted while watched: [id] is the new one, for the minutes from now on. */
    open fun broadcastRestarted(id: String) {
        broadcast.value = id
    }

    /** The chat was shown or hidden: polls and predictions follow it. */
    open fun chatShown(shown: Boolean) {
        if (shown == chat) return
        chat = shown
        if (!shown) {
            pollTimer?.cancel()
            predictionTimer?.cancel()
            _poll.value = null
            _prediction.value = null
        }
        val session = session ?: return
        if (!ready) return
        listen()
        if (shown) session.launch { snapshot() }
    }

    open fun stop() {
        session?.cancel()
        session = null
        listening = null
        ready = false
        userId = null
        token = null
        pending.clear()
        clock.reset()
        reporter.forget()
        _claimed.value = null
        _poll.value = null
        _prediction.value = null
        raids.clear()
    }

    private fun listen() {
        listening?.cancel()
        listening = null
        val session = session ?: return
        val topics = buildSet {
            add(HermesTopic.Raid)
            if (chat) addAll(listOf(HermesTopic.Polls, HermesTopic.Predictions))
            if (signedIn) add(HermesTopic.Points)
        }
        listening = session.launch { hermes.events(stream.userId, userId, token, topics).collect(::on) }
    }

    private suspend fun on(event: HermesEvent) {
        when (event) {
            is HermesEvent.ClaimAvailable -> {
                if ((event.channelId ?: stream.userId) != stream.userId) return
                if (event.userId != null && event.userId != userId) return
                // On its own: it holds no other event up, and goes on if the topics change meanwhile.
                val _ = session?.launch { claim(event.claimId) }
            }
            is HermesEvent.PollUpdate -> if (chat && (event.poll.channelId ?: stream.userId) == stream.userId) show(event.poll)
            is HermesEvent.PredictionUpdate ->
                if (chat && (event.prediction.channelId ?: stream.userId) == stream.userId) show(event.prediction)
            HermesEvent.Reconnected -> {
                session?.launch { fallback() }
                if (chat) session?.launch { snapshot() }
            }
            is HermesEvent.RaidUpdate, is HermesEvent.RaidGo, is HermesEvent.RaidCancel -> raids.on(event)
            is HermesEvent.PointsEarned -> Unit
        }
    }

    /** One tick a second: the clock counts only the seconds [playing] says were played. */
    private suspend fun minutes() {
        val user = userId ?: return
        // Unknown for a stream that has just started: the minutes wait for it.
        val _ = broadcast.filterNotNull().first()
        clock.start()
        clock.update(playing(), elapsed())
        while (true) {
            delay(TICK_MS)
            clock.update(playing(), elapsed())
            val minute = clock.takeMinuteIfDue(elapsed()) ?: continue
            val sent = quietly {
                reporter.report(
                    MinuteWatched(broadcast.value ?: continue, stream.userId, stream.login, stream.category, stream.categoryId, user, minute, clock.secondsOffset ?: 0, now()),
                )
            } ?: false
            log("minute $minute on ${stream.login} reported: $sent")
        }
    }

    private suspend fun fallback() {
        if (!signedIn) return
        val id = quietly { points.availableClaim(stream.login) } ?: return
        claim(id)
    }

    private suspend fun claim(claimId: String) {
        if (!signedIn || claimId in pending || claimId in recent) return
        pending += claimId
        val earned = try {
            quietly { points.claim(stream.userId, claimId) }
        } finally {
            pending -= claimId
        }
        log(if (earned != null) "bonus claimed on ${stream.login}: +$earned" else "bonus refused on ${stream.login}")
        earned ?: return
        recent += claimId
        if (recent.size > MAX_RECENT) recent.remove(recent.first())
        _claimed.value = earned
        chipTimer?.cancel()
        chipTimer = session?.launch { delay(CHIP_MS); _claimed.value = null }
    }

    /** The prediction as it is now: one whose end the socket missed goes. A failure says nothing, and leaves the card. */
    private suspend fun snapshot() {
        val before = _prediction.value
        val answer = quietly { listOfNotNull(predictions.current(stream.login)) } ?: return
        if (!chat) return
        val found = answer.firstOrNull()
        when {
            found != null -> show(found.copy(channelId = stream.userId))
            // Not one that Hermes brought while Twitch was asked; one decided goes by its own timer.
            before == _prediction.value && before?.status != PredictionStatus.Resolved -> _prediction.value = null
        }
    }

    private fun show(poll: Poll) {
        pollTimer?.cancel()
        when (poll.status) {
            PollStatus.Active -> {
                _poll.value = poll
                // Hermes says when it ends; if the socket was down then, nothing else would take the card away.
                val left = (poll.endsAtMs ?: return) - now()
                pollTimer = later(left.coerceAtLeast(0) + MISSED_END_MS) { if (_poll.value?.id == poll.id) _poll.value = null }
            }
            PollStatus.Completed, PollStatus.Terminated -> {
                _poll.value = poll
                pollTimer = later { if (_poll.value?.id == poll.id) _poll.value = null }
            }
            PollStatus.Archived -> if (_poll.value?.id == poll.id) _poll.value = null
        }
    }

    private fun show(prediction: Prediction) {
        predictionTimer?.cancel()
        when (prediction.status) {
            PredictionStatus.Active, PredictionStatus.Locked -> _prediction.value = prediction
            PredictionStatus.Resolved -> {
                _prediction.value = prediction
                predictionTimer = later { if (_prediction.value?.id == prediction.id) _prediction.value = null }
            }
            PredictionStatus.Canceled -> if (_prediction.value?.id == prediction.id) _prediction.value = null
        }
    }

    /** [block] once a finished card has stayed long enough, or after [ms]. */
    private fun later(ms: Long = FINISHED_CARD_MS, block: () -> Unit): Job? = session?.launch { delay(ms); block() }

    private companion object {
        const val TICK_MS = 1_000L
        const val CHECK_MS = 60_000L
        const val CHIP_MS = 5_000L
        const val FINISHED_CARD_MS = 10_000L
        const val MISSED_END_MS = 30_000L
        const val MAX_RECENT = 64
    }
}
