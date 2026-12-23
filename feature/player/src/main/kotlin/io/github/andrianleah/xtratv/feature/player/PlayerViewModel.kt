package io.github.andrianleah.xtratv.feature.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.andreyasadchy.xtra.player.hls.AdLog
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.chat.ChatEventSource
import io.github.andrianleah.xtratv.core.chat.ChatHistorySource
import io.github.andrianleah.xtratv.core.chat.ChatLine
import io.github.andrianleah.xtratv.core.chat.ChatSession
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.navigation.ZapList
import io.github.andrianleah.xtratv.core.navigation.enumOrNull
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.ApplicationScope
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.FollowToggle
import io.github.andrianleah.xtratv.core.twitch.MasterResolver
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.RecordingLookup
import io.github.andrianleah.xtratv.core.twitch.StreamInfoSource
import io.github.andrianleah.xtratv.core.watch.Poll
import io.github.andrianleah.xtratv.core.watch.Prediction
import io.github.andrianleah.xtratv.core.watch.Raid
import io.github.andrianleah.xtratv.core.watch.RaidState
import io.github.andrianleah.xtratv.feature.player.chat.ChatOptions
import io.github.andrianleah.xtratv.feature.player.chat.ChatStyle
import io.github.andrianleah.xtratv.feature.player.shared.untilAnswered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface PlayerState {
    data object Opening : PlayerState
    data class Playing(val info: LiveStream?) : PlayerState
    data class Offline(val login: String) : PlayerState
    data object Failed : PlayerState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val resolver: MasterResolver,
    private val streamInfo: StreamInfoSource,
    private val player: LiveStreamPlayer,
    private val settings: SettingsStore,
    chatSource: ChatEventSource,
    chatHistory: ChatHistorySource,
    emoteCatalog: EmoteCatalog,
    badges: BadgeSource,
    recordings: RecordingLookup,
    log: AdLog,
    private val sessions: WatchSessions,
    follows: FollowSource,
    @ApplicationScope requests: CoroutineScope,
) : ViewModel() {
    private val chat = ChatSession(chatSource, emoteCatalog, badges, viewModelScope, history = chatHistory)
    val chatLines: StateFlow<List<ChatLine>> get() = chat.lines
    private val options = ChatOptions(settings, viewModelScope)
    val chatShown: StateFlow<Boolean> get() = options.shown
    val chatStyle: StateFlow<ChatStyle> get() = options.style

    /** The emote services the chat draws: none with Emotes off, else Twitch's own plus each service switched on. */
    val emoteSources: StateFlow<Set<EmoteSource>> get() = options.emoteSources

    /** The chat options, which the player's Chat panel edits in place. */
    val settingsStore: SettingsStore get() = settings

    val login: String = checkNotNull(saved["login"]) { "PlayerRoute without a login" }
    private var debugMaster: String? = saved["master"]

    private val toggle = FollowToggle(follows, viewModelScope, requests)

    /** The heart at the end of the controls: hidden until Twitch says whether this person follows the channel. */
    val follow: StateFlow<FollowState> = toggle.state

    fun follow() = toggle.follow()

    fun unfollow() = toggle.unfollow()

    fun retryFollow() = toggle.retry()

    /** Back on the stream: the follow may have changed on the channel's page meanwhile, so Twitch is asked again. */
    fun refreshFollow() = toggle.refresh(login)

    /** The list this stream was opened from, as it was then; null from a channel page. */
    private val zapList: ZapList? = ZapList.decode(saved["zap"])

    /** The streams before and after this one in that list: what the arrows lead to. */
    val neighbours: Pair<ZapEntry?, ZapEntry?> = zapList?.previous() to zapList?.next()

    private val _autoZap = Channel<PlayerRoute>(Channel.BUFFERED)

    /** A stream to open by itself: the next one the same way when an arrow led to an offline one, or a raid's channel when it leaves. */
    val autoZap: Flow<PlayerRoute> = _autoZap.receiveAsFlow()

    private val _state = MutableStateFlow<PlayerState>(PlayerState.Opening)
    val state: StateFlow<PlayerState> = _state.asStateFlow()
    val adState: StateFlow<AdState> get() = player.adState
    val qualities: StateFlow<List<Quality>> get() = player.qualities
    val playingQuality: StateFlow<Quality?> get() = player.playingQuality
    val mediaPlayer get() = player.mediaPlayer

    private val _selected = MutableStateFlow<Quality?>(null)
    val selectedQuality: StateFlow<Quality?> = _selected.asStateFlow()

    /** What starts the stream: [open], [recover] or [backToLive]. One at a time, and none after [stop]. */
    private var starting: Job? = null
    private var details: Job? = null

    /** Recoveries since the stream last played for [PLAYED_WELL_MS]: each waits longer than the one before it. */
    private var recoveries = 0

    /** The screen shows this stream (from [open] to [stop]); a live screen left in the back stack ignores the shared player. */
    private var active = false

    private val timeline = LiveTimeline(
        login, player, recordings, quality = { _selected.value }, playing = { _state.value is PlayerState.Playing },
        scope = viewModelScope, log = log,
        forcedBreakAfterMs = saved.get<Int>("forceBreakAfterS")?.let { it * 1_000L },
    )

    /** Live, or behind on the broadcast's recording (after an ad break, a rewind or a long pause). */
    val position: StateFlow<LivePosition> get() = timeline.position

    /** How far behind live the picture is; 0 while live. */
    fun behindMs(): Long = timeline.behindMs()

    /** The playing video's position and length (the recording's, while behind), for the live bar. */
    fun positionMs(): Long = player.positionMs()
    fun durationMs(): Long = player.durationMs()

    /** The live bar can move into the recording. */
    val canRewind: StateFlow<Boolean> get() = timeline.canRewind

    /** The "Ad break skipped · N s behind" chip's seconds; null when it is not shown. */
    val adSkippedBehindS: StateFlow<Int?> get() = timeline.adSkippedBehindS

    /** The "Can't go back to live right now" notice shows. */
    val backToLiveFailed: StateFlow<Boolean> get() = timeline.backToLiveFailed

    /** Twitch's side of watching this stream (Plan 9): minutes, the points bonus, polls and predictions. */
    private val watch = MutableStateFlow<WatchSession?>(null)

    /** The "+N channel points" chip's points; null when it is not shown. */
    val claimedPoints: StateFlow<Int?> = watch.flatMapLatest { it?.claimed ?: flowOf(null) }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The polls and predictions closed by hand: they do not come back on this screen, not even for their result. */
    private val closedCards = MutableStateFlow(emptySet<String>())

    /** The channel's poll and prediction, only while the chat is shown. */
    val poll: StateFlow<Poll?> = watch.flatMapLatest { it?.poll ?: flowOf(null) }
        .combine(closedCards) { poll, closed -> poll?.takeUnless { it.id in closed } }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val prediction: StateFlow<Prediction?> = watch.flatMapLatest { it?.prediction ?: flowOf(null) }
        .combine(closedCards) { prediction, closed -> prediction?.takeUnless { it.id in closed } }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun closePoll() = poll.value?.let { closedCards.value += it.id } ?: Unit

    fun closePrediction() = prediction.value?.let { closedCards.value += it.id } ?: Unit

    /** The channel's raid card; null when none is shown. */
    val raid: StateFlow<RaidState?> = watch.flatMapLatest { it?.raid ?: flowOf(null) }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _raided = MutableStateFlow<ZapEntry?>(null)

    /**
     * The raid stayed away from, first on the end screen; null otherwise. Kept here: the session stops when the stream
     * ends, the end screen comes after. Forgotten when a broadcast plays again.
     */
    val raided: StateFlow<ZapEntry?> = _raided.asStateFlow()

    /** Stay here: the raid shown is not followed, and goes first on this stream's end screen unless it is cancelled. */
    fun stayHere() {
        val session = watch.value ?: return
        session.stayHere()
        session.stayed.value?.let { _raided.value = it.entry() }
    }

    /** The end screen's pick: the raided channel, as a raid that leaves opens it; null without one, or while leaving. */
    fun openRaided(): PlayerRoute? {
        if (!active) return null
        val target = _raided.value ?: return null
        stop()
        return raidRoute(target.login)
    }

    /** A raid that leaves: this screen stops, as for an arrow, and the raided channel opens. */
    private fun followRaid(raid: Raid) {
        if (!active) return
        stop()
        _autoZap.trySend(raidRoute(raid.targetLogin))
    }

    /**
     * The stream ended, read from its session before it stops: under a card going now the raid is followed at once, under
     * one still counting it goes first on the end screen; with no card, the raid stayed away from does, unless it was
     * cancelled since. Without a session (offline on opening again) the end screen stays as it was.
     */
    private fun endedDuringRaid() {
        val session = watch.value ?: return
        val card = session.raid.value
        when {
            card == null -> _raided.value = session.stayed.value?.entry()
            card.going -> followRaid(card.raid)
            else -> _raided.value = card.raid.entry()
        }
    }

    /**
     * As an arrow opens a neighbour: a raided channel that is in the list becomes its current, so the arrows lead on from
     * it; one that is not leaves the list unchanged, its arrows leading where they did from the first stream.
     */
    private fun raidRoute(login: String): PlayerRoute {
        val list = zapList?.let { list -> if (list.entries.any { it.login == login }) list.movedTo(login) else list }
        return PlayerRoute(login, zap = list?.encode())
    }

    private fun Raid.entry() = ZapEntry(targetLogin, targetName, targetPicture, targetCategory, targetViewers)

    init {
        viewModelScope.launch { emoteSources.collect { chat.setEmoteSources(it) } }
    }

    init {
        toggle.load(login)
        open()
        viewModelScope.launch { player.ended.collect { recover() } }
        viewModelScope.launch {
            player.moving.collectLatest { moving ->
                if (!moving) return@collectLatest
                delay(PLAYED_WELL_MS)
                recoveries = 0
            }
        }
        viewModelScope.launch { chatShown.collect { watch.value?.chatShown(it); openChat() } }
        viewModelScope.launch { watch.flatMapLatest { it?.raidFollow ?: emptyFlow() }.collect { followRaid(it) } }
        // Ended or failed: nothing plays, so nothing is reported. Ended under a raid card: the raid first, while the session knows it.
        viewModelScope.launch {
            state.collect {
                if (it is PlayerState.Offline) endedDuringRaid()
                if (it is PlayerState.Offline || it is PlayerState.Failed) {
                    details?.cancel()
                    stopWatching()
                    chat.close()
                }
            }
        }
    }

    /** The video moves: neither paused (with a media key: a live stream has no button for it) nor waiting for data; the bar is a wave only then. */
    val moving: StateFlow<Boolean> get() = player.moving

    /** Paused with the remote's media key. */
    val paused: StateFlow<Boolean> get() = player.paused

    /** Playing for real: the screen shows this stream, and it [moving] (live or behind on its recording). */
    private fun playing(): Boolean = active && _state.value is PlayerState.Playing && player.moving.value

    private fun startWatching(stream: LiveStream) {
        stopWatching()
        watch.value = sessions.create(stream, ::playing, viewModelScope).also { it.start(chatShown.value) }
    }

    /** Once it is shown, and the details say whose chat it is. Hidden later, it goes on, so showing it again shows it at once. */
    private fun openChat() {
        val channelId = (_state.value as? PlayerState.Playing)?.info?.userId ?: return
        if (!chat.isOpen && chatShown.value && channelId.isNotBlank()) chat.open(login, channelId)
    }

    private fun stopWatching() {
        watch.value?.stop()
        watch.value = null
    }

    private fun start(how: suspend () -> Unit) {
        starting?.cancel()
        starting = viewModelScope.launch { how() }
    }

    /** Opens the channel: a fresh token and the live edge. */
    fun open() {
        recoveries = 0
        active = true
        timeline.reset()
        _state.value = PlayerState.Opening
        loadDetails()
        start {
            // Debug builds can pass a playlist (ad tests); it is used once, then the channel resolves normally.
            val url = debugMaster?.also { debugMaster = null } ?: when (val result = resolver.resolve(login)) {
                is MasterResult.Ready -> result.url
                MasterResult.Offline -> return@start offlineOnOpening()
                is MasterResult.Failed -> return@start run { _state.value = PlayerState.Failed }
            }
            play(url)
            _state.value = PlayerState.Playing(null)
            // A broadcast plays: the last one's raid is over.
            _raided.value = null
            // Watched from here on: if it ends, it says so, and never moves on by itself.
            saved[ARRIVED_FROM] = null
            timeline.started()
        }
    }

    /** Try again, on the screen of a stream that could not be opened. */
    fun retry() {
        if (_state.value == PlayerState.Failed) open()
    }

    private fun play(url: String) {
        // The app has one player: apply this screen's choice (Auto at first), never the last channel's.
        player.selectQuality(_selected.value)
        player.play(login, url)
    }

    /**
     * What plays: for the screen, the chat (its emote services know channels by id) and the points. Asked for until Twitch
     * answers, or a request lost at the start would cost them all for as long as the stream is on; and again after a
     * recovery, as a broadcast that restarted has a new id, which the minutes must use.
     */
    private fun loadDetails() {
        details?.cancel()
        details = viewModelScope.launch {
            val info = untilAnswered { streamInfo.streamInfo(login) }
            val _ = _state.first { it is PlayerState.Playing }
            _state.value = PlayerState.Playing(info)
            val session = watch.value
            if (session != null) {
                info.streamId?.let(session::broadcastRestarted)
            } else {
                startWatching(info)
            }
            openChat()
        }
    }

    private fun offlineOnOpening() {
        val direction = saved.enumOrNull<ZapDirection>(ARRIVED_FROM)
        val further = direction?.let(::zap)
        if (further != null) _autoZap.trySend(further) else _state.value = PlayerState.Offline(login)
    }

    /**
     * The stream to open when the [direction] arrow is pressed; null when there is none, or this screen is already leaving
     * (a second press). This one stops now: its screen lives on while the next one's comes in, and the two share the
     * app's player.
     */
    fun zap(direction: ZapDirection): PlayerRoute? {
        if (!active) return null
        val list = zapList ?: return null
        val neighbour = list.neighbour(direction) ?: return null
        stop()
        return PlayerRoute(neighbour.login, zap = list.movedTo(neighbour.login).encode(), arrivedFrom = direction.name)
    }

    /** The screen is back (from Home, sleep, or another screen): reopens the stream if [stop] ran since the last [open]. */
    fun resume() {
        if (!active) open()
    }

    fun stop() {
        if (!active) return
        active = false
        // Leaving while it plays: the raid stayed away from is the session's to say, and one called off since is forgotten.
        watch.value?.let { _raided.value = it.stayed.value?.entry() }
        stopWatching()
        starting?.cancel()
        details?.cancel()
        timeline.stop()
        chat.close()
        player.stop()
    }

    fun selectQuality(quality: Quality?) {
        _selected.value = quality
        player.selectQuality(quality)
    }

    /** Behind: into the recording, or back by [stepMs]. */
    fun rewind(stepMs: Long) = timeline.rewind(stepMs)

    /** Behind: forward by [stepMs]. */
    fun forward(stepMs: Long) = timeline.forward(stepMs)

    /**
     * The live stream again, through the splicer; the chat was never behind. If it cannot be resolved, the recording plays
     * on and the screen says so. Nothing while a start is already on its way: it leads to the live stream too.
     */
    fun backToLive() {
        if (timeline.position.value == LivePosition.Live || _state.value !is PlayerState.Playing || starting?.isActive == true) return
        start {
            when (val result = resolver.resolve(login)) {
                is MasterResult.Ready -> {
                    play(result.url)
                    timeline.wentLive("viewer")
                }
                MasterResult.Offline -> {
                    // The recording still plays: not under the end screen.
                    player.stop()
                    _state.value = PlayerState.Offline(login)
                }
                is MasterResult.Failed -> timeline.liveUnavailable()
            }
        }
    }

    /**
     * The stream ended or stopped loading: still live means a fresh playlist, otherwise it is offline. Behind, this is
     * the recording's end or error: the same check, so a broadcast that ended shows as ended. A network that is gone for
     * a moment is waited for, longer each time, before the error screen.
     */
    private fun recover() {
        if (!active || _state.value !is PlayerState.Playing) return
        if (timeline.position.value is LivePosition.Behind) timeline.leftRecording()
        start {
            while (true) {
                val wait = RECOVERY_WAITS_MS.getOrNull(recoveries++) ?: return@start run { _state.value = PlayerState.Failed }
                delay(wait)
                when (val result = resolver.resolve(login)) {
                    is MasterResult.Ready -> {
                        play(result.url)
                        timeline.lookUp()
                        timeline.wentLive("recovery")
                        loadDetails()
                        return@start
                    }
                    MasterResult.Offline -> return@start run { _state.value = PlayerState.Offline(login) }
                    is MasterResult.Failed -> Unit
                }
            }
        }
    }

    internal companion object {
        /** Before each recovery in a row: half a minute in all. */
        val RECOVERY_WAITS_MS = listOf(0L, 2_000L, 4_000L, 8_000L, 16_000L)
        const val PLAYED_WELL_MS = 60_000L
        private const val ARRIVED_FROM = "arrivedFrom"
    }
}
