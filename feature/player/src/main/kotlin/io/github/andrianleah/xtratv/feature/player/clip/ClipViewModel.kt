package io.github.andrianleah.xtratv.feature.player.clip

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.twitch.ClipPlayback
import io.github.andrianleah.xtratv.core.twitch.ClipPlaybackSource
import io.github.andrianleah.xtratv.feature.player.shared.OnDemandPlayback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ClipState {
    data object Opening : ClipState
    data object Playing : ClipState
    data object Ended : ClipState

    /** The clip is gone (deleted, or its channel banned). */
    data object Missing : ClipState
    data object Failed : ClipState
}

/** A clip: its best quality, played once through, with Replay at the end. No chat. */
@HiltViewModel
class ClipViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val clips: ClipPlaybackSource,
    private val player: LiveStreamPlayer,
) : ViewModel() {
    val slug: String = checkNotNull(saved["slug"]) { "ClipRoute without a slug" }
    val login: String = checkNotNull(saved["login"]) { "ClipRoute without a login" }

    private val _state = MutableStateFlow<ClipState>(ClipState.Opening)
    val state: StateFlow<ClipState> = _state.asStateFlow()
    private val _playback = MutableStateFlow<ClipPlayback?>(null)
    val playback: StateFlow<ClipPlayback?> = _playback.asStateFlow()
    val paused: StateFlow<Boolean> get() = player.paused
    /** The video moves: neither paused nor waiting for data; the bar is a wave only then. */
    val moving: StateFlow<Boolean> get() = player.moving
    val speed: StateFlow<Float> get() = player.speed
    val mediaPlayer get() = player.mediaPlayer
    private var job: Job? = null
    /** The clip's signed address: it expires, so [stop] forgets it. */
    private var url: String? = null
    private val video = OnDemandPlayback(player, END_SLACK_MS) { (_playback.value?.clip?.durationSeconds ?: 0) * 1_000L }

    init {
        viewModelScope.launch {
            video.ends.collect { finished ->
                if (_state.value != ClipState.Playing) return@collect
                _state.value = if (finished) ClipState.Ended else ClipState.Failed
                // Left empty, or the remote's play key would start the clip again behind that screen, heard and not seen.
                player.stop()
            }
        }
        open()
    }

    /** Looks the clip up and plays it. */
    fun open() {
        video.open()
        job?.cancel()
        _state.value = ClipState.Opening
        job = viewModelScope.launch {
            val found = try {
                clips.clip(slug)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@launch run { _state.value = ClipState.Failed }
            }
            if (found == null) return@launch run { _state.value = ClipState.Missing }
            _playback.value = found
            url = found.url
            play()
        }
    }

    /** Try again after a failure: looks the clip up again. */
    fun retry() = open()

    /** From the end screen: at once, or looked up again if the screen has gone and come back since. */
    fun replay() = if (url != null) play() else open()

    fun positionMs(): Long = player.positionMs()

    fun durationMs(): Long = video.lengthMs()

    fun seekTo(ms: Long) = player.seekTo(ms)

    fun togglePause() = player.togglePause()

    fun setSpeed(speed: Float) = player.setSpeed(speed)

    /** The screen is back: looks the clip up again if [stop] ran since the last [open], unless it had ended. */
    fun resume() = video.comeBack(ended = _state.value == ClipState.Ended, reopen = ::open)

    fun stop() = video.leave {
        job?.cancel()
        url = null
    }

    private fun play() {
        val url = url ?: return
        // Clips are single files at their best quality: no Auto cap from the last stream must apply.
        player.selectQuality(null)
        player.playClip(url)
        _state.value = ClipState.Playing
    }

    private companion object {
        const val END_SLACK_MS = 1_000L
    }
}
