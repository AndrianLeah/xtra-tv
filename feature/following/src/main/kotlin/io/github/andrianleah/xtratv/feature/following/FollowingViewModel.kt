package io.github.andrianleah.xtratv.feature.following

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.twitch.FollowedLiveSource
import io.github.andrianleah.xtratv.core.twitch.PopularLiveSource
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface FollowingState {
    data object Loading : FollowingState
    data class Live(val streams: List<LiveStream>) : FollowingState
    /** [popular]: who is watched most right now, to watch instead; empty when Twitch did not say. */
    data class NobodyLive(val popular: List<LiveStream>) : FollowingState
    data class Unreachable(val retryInSec: Int) : FollowingState
    data object SignedOut : FollowingState
}

@HiltViewModel
class FollowingViewModel @Inject constructor(
    private val source: FollowedLiveSource,
    private val popularLive: PopularLiveSource,
    private val tokens: TokenStore,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val _state = MutableStateFlow<FollowingState>(FollowingState.Loading)
    val state: StateFlow<FollowingState> = _state.asStateFlow()
    private var job: Job? = null

    /** Asked once each time the screen finds nobody live: a list that changed every minute would move under the focus. */
    private var popular: List<LiveStream> = emptyList()

    /** The channel opened last, so focus goes back to its card when the stream is closed. */
    val lastOpened: String? get() = saved[LAST_OPENED]

    init {
        start()
    }

    /** Loads now, then every minute (every 10 seconds while Twitch is unreachable). The screen stops it when hidden. */
    fun start() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            while (true) {
                val next = load()
                _state.value = next
                if (next == FollowingState.SignedOut) return@launch
                delay(if (next is FollowingState.Unreachable) next.retryInSec * 1_000L else REFRESH_MS)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        popular = emptyList()
    }

    fun retry() {
        stop()
        start()
    }

    fun opened(login: String) {
        saved[LAST_OPENED] = login
    }

    private suspend fun load(): FollowingState = try {
        source.followedLive().let { if (it.isEmpty()) FollowingState.NobodyLive(popular()) else FollowingState.Live(it) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // A refused refresh empties the token store; Twitch then answers without a user, whatever the code.
        if (!tokens.signedIn()) FollowingState.SignedOut else FollowingState.Unreachable(RETRY_SEC)
    }

    private suspend fun popular(): List<LiveStream> {
        if (popular.isEmpty()) {
            popular = try {
                popularLive.popularLive()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
        return popular
    }

    private companion object {
        const val LAST_OPENED = "last_opened"
        const val REFRESH_MS = 60_000L
        const val RETRY_SEC = 10
    }
}
