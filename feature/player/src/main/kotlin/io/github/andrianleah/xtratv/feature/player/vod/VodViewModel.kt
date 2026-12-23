package io.github.andrianleah.xtratv.feature.player.vod

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.chat.ChatLine
import io.github.andrianleah.xtratv.core.chat.ChatSession
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.chat.ReplayChatSource
import io.github.andrianleah.xtratv.core.model.Storyboard
import io.github.andrianleah.xtratv.core.model.quietly
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.shouldResume
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.ApplicationScope
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.Chapter
import io.github.andrianleah.xtratv.core.twitch.ChapterSource
import io.github.andrianleah.xtratv.core.twitch.StoryboardSource
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.core.twitch.VideoDetailsSource
import io.github.andrianleah.xtratv.core.twitch.VodCommentsSource
import io.github.andrianleah.xtratv.core.twitch.VodResolver
import io.github.andrianleah.xtratv.core.twitch.VodResult
import io.github.andrianleah.xtratv.feature.player.chat.ChatOptions
import io.github.andrianleah.xtratv.feature.player.chat.ChatStyle
import io.github.andrianleah.xtratv.feature.player.shared.OnDemandPlayback
import io.github.andrianleah.xtratv.feature.player.shared.untilAnswered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** The chapter at [positionMs]: the last one started, or the first before any has. */
internal fun chapterPlaying(chapters: List<Chapter>, positionMs: Long): Chapter? =
    chapters.lastOrNull { it.startMs <= positionMs } ?: chapters.firstOrNull()

sealed interface VodState {
    data object Opening : VodState

    /** Left at [savedMs] last time: asking whether to go on from there. */
    data class Resume(val savedMs: Long) : VodState
    data object Playing : VodState
    data object Ended : VodState
    data object SubscribersOnly : VodState
    data object Failed : VodState
}

/**
 * A past broadcast: offers to resume where it was left (on this TV or on Twitch, the newer), plays it, replays its chat
 * in step with the video, and saves the position every minute, when the screen goes and at the end. Uses the app's one
 * player, as live streams do.
 */
@HiltViewModel
class VodViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val vods: VodResolver,
    private val videoDetails: VideoDetailsSource,
    private val storyboards: StoryboardSource,
    private val positions: PositionSync,
    private val player: LiveStreamPlayer,
    private val settings: SettingsStore,
    comments: VodCommentsSource,
    emoteCatalog: EmoteCatalog,
    badges: BadgeSource,
    private val chapterSource: ChapterSource,
    @ApplicationScope private val requests: CoroutineScope,
) : ViewModel() {
    val videoId: String = checkNotNull(saved["videoId"]) { "VodRoute without a video id" }
    val login: String = checkNotNull(saved["login"]) { "VodRoute without a login" }

    // The replay reads the player, which lives on the main thread: the session runs in viewModelScope (main).
    private val chat = ChatSession(ReplayChatSource(videoId, comments, { player.positionMs() }), emoteCatalog, badges, viewModelScope)
    private val options = ChatOptions(settings, viewModelScope)
    val chatLines: StateFlow<List<ChatLine>> get() = chat.lines
    val chatShown: StateFlow<Boolean> get() = options.shown
    val chatStyle: StateFlow<ChatStyle> get() = options.style
    val settingsStore: SettingsStore get() = settings

    val qualities: StateFlow<List<Quality>> get() = player.qualities
    val playingQuality: StateFlow<Quality?> get() = player.playingQuality
    val paused: StateFlow<Boolean> get() = player.paused
    /** The video moves: neither paused nor waiting for data; the bar is a wave only then. */
    val moving: StateFlow<Boolean> get() = player.moving
    val speed: StateFlow<Float> get() = player.speed
    val mediaPlayer get() = player.mediaPlayer
    private val _selected = MutableStateFlow<Quality?>(null)
    val selectedQuality: StateFlow<Quality?> = _selected.asStateFlow()

    private val _state = MutableStateFlow<VodState>(VodState.Opening)
    val state: StateFlow<VodState> = _state.asStateFlow()
    private val _details = MutableStateFlow<VideoDetails?>(null)
    val details: StateFlow<VideoDetails?> = _details.asStateFlow()
    private val _storyboard = MutableStateFlow<Storyboard?>(null)
    val storyboard: StateFlow<Storyboard?> = _storyboard.asStateFlow()

    private val _chapters = MutableStateFlow<List<Chapter>>(emptyList())

    /** The categories the broadcast went through, when there were two or more; none otherwise, and when Twitch failed. */
    val chapters: StateFlow<List<Chapter>> = _chapters.asStateFlow()

    /** The playlist's signed address: it expires, so [stop] forgets it. */
    private var url: String? = null
    private var job: Job? = null
    private var beside: Job? = null
    private var saver: Job? = null
    private var stoppedAtMs: Long? = null
    private val video = OnDemandPlayback(player, END_SLACK_MS, ::listedLengthMs)

    init {
        viewModelScope.launch { options.emoteSources.collect { chat.setEmoteSources(it) } }
        viewModelScope.launch { options.shown.collect { openChat() } }
        viewModelScope.launch { video.ends.collect { finished -> if (_state.value == VodState.Playing) onEnded(finished) } }
        open(askToResume = true, startAtMs = null)
    }

    fun resume() {
        (_state.value as? VodState.Resume)?.let { play(it.savedMs) }
    }

    /** Try again after a failure: loads the video again, asking where to start as when the screen opened. */
    fun retry() = open(askToResume = true, startAtMs = null)

    fun startOver() = play(0)

    /** From the end screen: at once, or loaded again if the screen has gone and come back since. */
    fun replay() = if (url != null) play(0) else open(askToResume = false, startAtMs = 0)

    /**
     * The screen is back after [stop] (Home, or the TV sleeping; [resume] is the saved position's question): on from where
     * it stopped, without asking again. A video that had ended stays on its end screen.
     */
    fun resumeAfterStop() = video.comeBack(ended = _state.value == VodState.Ended) {
        open(askToResume = stoppedAtMs == null, startAtMs = stoppedAtMs)
    }

    fun positionMs(): Long = player.positionMs()

    fun durationMs(): Long = video.lengthMs()

    fun seekTo(ms: Long) = player.seekTo(ms)

    /** To where [chapter] starts; the first one starts at 0, which the player takes for "not started": 1 ms. */
    fun seekToChapter(chapter: Chapter) = seekTo(chapter.startMs.coerceAtLeast(1))

    fun togglePause() = player.togglePause()

    fun setSpeed(speed: Float) = player.setSpeed(speed)

    fun selectQuality(quality: Quality?) {
        _selected.value = quality
        player.selectQuality(quality)
    }

    /** The screen is going: remember where the video was, then stop it and its chat. */
    fun stop() = video.leave {
        job?.cancel()
        beside?.cancel()
        saver?.cancel()
        if (_state.value == VodState.Playing) {
            val at = player.positionMs()
            stoppedAtMs = at
            save(at)
        }
        url = null
        chat.close()
    }

    private fun open(askToResume: Boolean, startAtMs: Long?) {
        video.open()
        job?.cancel()
        saver?.cancel()
        _state.value = VodState.Opening
        loadBeside()
        job = viewModelScope.launch {
            // Asked beside the playlist, so Twitch's answer adds no wait before the first frame.
            val saved = if (startAtMs == null) async { positions.open(videoId) } else null
            when (val result = vods.resolve(videoId)) {
                VodResult.SubscribersOnly -> return@launch run { saved?.cancel(); _state.value = VodState.SubscribersOnly }
                is VodResult.Failed -> return@launch run { saved?.cancel(); _state.value = VodState.Failed }
                is VodResult.Ready -> url = result.url
            }
            if (startAtMs != null) return@launch play(startAtMs)
            val savedMs = saved?.await()
            // The length tells a video watched to its end from one to go on with: worth a moment, not a failure.
            if (savedMs != null) withTimeoutOrNull(LENGTH_WAIT_MS) { val _ = _details.filterNotNull().first() }
            if (askToResume && savedMs != null && shouldResume(savedMs, listedLengthMs())) _state.value = VodState.Resume(savedMs) else play(0)
        }
    }

    /**
     * What shows beside the video: what of it Twitch has not given yet. The title, the length and the chat's channel are
     * asked for until they come; the seek pictures and the chapters, which many videos have not, once each time it opens.
     */
    private fun loadBeside() {
        beside?.cancel()
        beside = viewModelScope.launch {
            if (_chapters.value.isEmpty()) launch { _chapters.value = quietly { chapterSource.chapters(videoId) }.orEmpty().takeIf { it.size >= 2 }.orEmpty() }
            val details = _details.value ?: untilAnswered { videoDetails.video(videoId) }.also {
                _details.value = it
                openChat()
            }
            if (_storyboard.value == null) _storyboard.value = details.seekPreviewsUrl?.let { quietly { storyboards.storyboard(it) } }
        }
    }

    private fun play(startMs: Long) {
        val playlist = url ?: return
        // The app has one player: apply this screen's choice (Auto at first), never the last video's.
        player.selectQuality(_selected.value)
        player.playVod(playlist, startMs)
        stoppedAtMs = null
        _state.value = VodState.Playing
        openChat()
        keepSaving()
    }

    /** Every minute while it plays, the position is saved (and goes to Twitch), as it is when the screen goes. */
    private fun keepSaving() {
        saver?.cancel()
        saver = viewModelScope.launch {
            while (true) {
                delay(SAVE_EVERY_MS)
                if (video.active && _state.value == VodState.Playing) save(player.positionMs())
            }
        }
    }

    /**
     * Once it is shown while the video plays on this screen, as in a live stream. The emote services and badges know the
     * channel by id, which the video's details carry.
     */
    private fun openChat() {
        if (!video.active || chat.isOpen || !options.shown.value || _state.value != VodState.Playing) return
        val channelId = _details.value?.channelId?.takeIf { it.isNotBlank() } ?: return
        chat.open(login, channelId)
    }

    /**
     * At the end: the end screen, and the position forgotten (nothing to resume). Earlier: it failed. Either way the player
     * is left empty, or the remote's play key would start the video again behind that screen, heard and not seen.
     */
    private fun onEnded(finished: Boolean) {
        saver?.cancel()
        chat.close()
        if (finished) {
            _state.value = VodState.Ended
            save(video.lengthMs())
        } else {
            _state.value = VodState.Failed
            // As [stop] does: Try again offers where it stopped, not up to a minute before.
            save(player.positionMs())
        }
        // After the saves, which read the position and the length from it.
        player.stop()
    }

    private fun listedLengthMs(): Long = _details.value?.video?.lengthSeconds?.times(1_000L) ?: 0L

    /** Saved even as the screen closes and this view model's scope goes: in the application's scope, not in that one. */
    private fun save(ms: Long) {
        val length = video.lengthMs()
        // On the main thread, as the saves of the screen were: [PositionSync] keeps plain fields that one thread must touch.
        requests.launch(Dispatchers.Main.immediate) { positions.save(videoId, ms, length) }
    }

    private companion object {
        const val END_SLACK_MS = 5_000L
        const val SAVE_EVERY_MS = 60_000L
        const val LENGTH_WAIT_MS = 2_000L
    }
}
