package io.github.andrianleah.xtratv.feature.player.clip

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.twitch.ClipPlayback
import io.github.andrianleah.xtratv.core.twitch.ClipPlaybackSource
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
    /** The screen shows this clip (from [open] to [stop]); left in the back stack it ignores the shared player. */
    private var active = false

    init {
        viewModelScope.launch { player.ended.collect { onEnded() } }
        open()
    }

    /** Looks the clip up (its signed URL expires, so again after each return to the screen) and plays it. */
    fun open() {
        active = true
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
            play()
        }
    }

    /** Try again after a failure: looks the clip up again. */
    fun retry() = open()

    fun replay() = play()

    fun positionMs(): Long = player.positionMs()

    fun durationMs(): Long = player.durationMs().takeIf { it > 0 } ?: ((_playback.value?.clip?.durationSeconds ?: 0) * 1_000L)

    fun seekTo(ms: Long) = player.seekBy(ms - player.positionMs())

    fun togglePause() = player.togglePause()

    fun setSpeed(speed: Float) = player.setSpeed(speed)

    /** The screen is back: looks the clip up again if [stop] ran since the last [open]. */
    fun resume() {
        if (!active) open()
    }

    fun stop() {
        if (!active) return
        active = false
        job?.cancel()
        player.stop()
    }

    private fun play() {
        val url = _playback.value?.url ?: return
        // Clips are single files at their best quality: no Auto cap from the last stream must apply.
        player.selectQuality(null)
        player.playClip(url)
        _state.value = ClipState.Playing
    }

    private fun onEnded() {
        if (!active || _state.value != ClipState.Playing) return
        val length = durationMs()
        _state.value = if (length > 0 && player.positionMs() >= length - END_SLACK_MS) ClipState.Ended else ClipState.Failed
    }

    private companion object {
        const val END_SLACK_MS = 1_000L
    }
}
