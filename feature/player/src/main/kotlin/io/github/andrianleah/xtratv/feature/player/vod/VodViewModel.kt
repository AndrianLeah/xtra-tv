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
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.ChatStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
    val chatPosition: StateFlow<ChatPosition> get() = options.position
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

    private val detailsJob = viewModelScope.async {
        quietly { videoDetails.video(videoId) }.also {
            _details.value = it
            openChat()
        }
    }
    private var url: String? = null
    private var job: Job? = null
    private var saver: Job? = null
    private var chatOpen = false
    private var stoppedAtMs: Long? = null
    /** The screen shows this video (from [open] to [stop]); left in the back stack it ignores the shared player. */
    private var active = false

    init {
        viewModelScope.launch { options.emoteSources.collect { chat.setEmoteSources(it) } }
        viewModelScope.launch { player.ended.collect { onEnded() } }
        viewModelScope.launch {
            val previews = detailsJob.await()?.seekPreviewsUrl ?: return@launch
            _storyboard.value = quietly { storyboards.storyboard(previews) }
        }
        viewModelScope.launch { _chapters.value = quietly { chapterSource.chapters(videoId) }.orEmpty().takeIf { it.size >= 2 }.orEmpty() }
        open(askToResume = true, startAtMs = null)
    }

    fun resume() {
        (_state.value as? VodState.Resume)?.let { play(it.savedMs) }
    }

    /** Try again after a failure: loads the video again, asking where to start as when the screen opened. */
    fun retry() = open(askToResume = true, startAtMs = null)

    fun startOver() = play(0)

    fun replay() = play(0)

    /** Back to the screen (after Home, or the TV sleeping): on from where it stopped, without asking again. */
    fun reopen() = open(askToResume = stoppedAtMs == null, startAtMs = stoppedAtMs)

    /** The screen is back (it has its own [resume], the saved position's question): reopens only if [stop] ran since. */
    fun resumeAfterStop() {
        if (!active) reopen()
    }

    fun positionMs(): Long = player.positionMs()

    fun durationMs(): Long = lengthMs()

    fun seekTo(ms: Long) = player.seekBy(ms - player.positionMs())

    /** To where [chapter] starts; the first one starts at 0, which the player takes for "not started": 1 ms. */
    fun seekToChapter(chapter: Chapter) = seekTo(chapter.startMs.coerceAtLeast(1))

    fun togglePause() = player.togglePause()

    fun setSpeed(speed: Float) = player.setSpeed(speed)

    fun selectQuality(quality: Quality?) {
        _selected.value = quality
        player.selectQuality(quality)
    }

    /** The screen is going: remember where the video was, then stop it and its chat. */
    fun stop() {
        if (!active) return
        active = false
        job?.cancel()
        saver?.cancel()
        if (_state.value == VodState.Playing) {
            val at = player.positionMs()
            val length = lengthMs()
            stoppedAtMs = at
            save(at, length)
        }
        closeChat()
        player.stop()
    }

    private fun open(askToResume: Boolean, startAtMs: Long?) {
        active = true
        job?.cancel()
        saver?.cancel()
        _state.value = VodState.Opening
        job = viewModelScope.launch {
            // Asked beside the playlist, so Twitch's answer adds no wait before the first frame.
            val saved = if (startAtMs == null) async { positions.open(videoId) } else null
            when (val result = vods.resolve(videoId)) {
                VodResult.SubscribersOnly -> return@launch run { saved?.cancel(); _state.value = VodState.SubscribersOnly }
                is VodResult.Failed -> return@launch run { saved?.cancel(); _state.value = VodState.Failed }
                is VodResult.Ready -> url = result.url
            }
            if (startAtMs != null) return@launch play(startAtMs)
            val length = detailsJob.await()?.video?.lengthSeconds?.times(1_000L) ?: 0L
            val savedMs = saved?.await()
            if (askToResume && savedMs != null && shouldResume(savedMs, length)) _state.value = VodState.Resume(savedMs) else play(0)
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
                if (active && _state.value == VodState.Playing) save(player.positionMs(), lengthMs())
            }
        }
    }

    /** The emote services and badges know the channel by id, which the video's details carry. */
    private fun openChat() {
        if (chatOpen || _state.value != VodState.Playing) return
        val channelId = _details.value?.channelId?.takeIf { it.isNotBlank() } ?: return
        chat.open(login, channelId)
        chatOpen = true
    }

    private fun closeChat() {
        chat.close()
        chatOpen = false
    }

    /** At the end: the end screen, and the position forgotten (nothing to resume). Earlier: it failed. */
    private fun onEnded() {
        if (!active || _state.value != VodState.Playing) return
        saver?.cancel()
        val length = lengthMs()
        if (length > 0 && player.positionMs() >= length - END_SLACK_MS) {
            _state.value = VodState.Ended
            save(length, length)
            closeChat()
        } else {
            _state.value = VodState.Failed
            // As [stop] does: Try again offers where it stopped, not up to a minute before.
            save(player.positionMs(), length)
        }
    }

    private fun lengthMs(): Long = player.durationMs().takeIf { it > 0 } ?: (_details.value?.video?.lengthSeconds?.times(1_000L) ?: 0L)

    /** Saved even as the screen closes and this view model's scope goes: in the application's scope, not in that one. */
    private fun save(ms: Long, length: Long) {
        // On the main thread, as the saves of the screen were: [PositionSync] keeps plain fields that one thread must touch.
        requests.launch(Dispatchers.Main.immediate) { positions.save(videoId, ms, length) }
    }

    private companion object {
        const val END_SLACK_MS = 5_000L
        const val SAVE_EVERY_MS = 60_000L
    }
}
