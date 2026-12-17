package io.github.andrianleah.xtratv.feature.channel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.player.share
import io.github.andrianleah.xtratv.core.twitch.ChannelSource
import io.github.andrianleah.xtratv.core.twitch.ClipsSource
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.FollowToggle
import io.github.andrianleah.xtratv.core.twitch.Paged
import io.github.andrianleah.xtratv.core.twitch.Pager
import io.github.andrianleah.xtratv.core.twitch.VideosSource
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ChannelTab { Videos, Clips }

sealed interface HeaderState {
    data object Loading : HeaderState
    data class Ready(val page: ChannelPage) : HeaderState
    data object Unknown : HeaderState
    data object Unreachable : HeaderState
}

/** [watched] is each video's watched share, 0 to 1, from where it was left. */
data class ChannelState(
    val login: String,
    val header: HeaderState = HeaderState.Loading,
    val tab: ChannelTab = ChannelTab.Videos,
    val videos: Paged<Video> = Paged.Loading,
    val period: ClipPeriod = ClipPeriod.LastWeek,
    val clips: Paged<Clip> = Paged.Loading,
    val watched: Map<String, Float> = emptyMap(),
)

/** The page and its videos load at once; clips load the first time their tab opens, and again for each period. */
@HiltViewModel
class ChannelViewModel @Inject constructor(
    private val channels: ChannelSource,
    private val videos: VideosSource,
    private val clips: ClipsSource,
    follows: FollowSource,
    private val positions: ResumePositions,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val login: String = checkNotNull(saved["login"])
    private val _state = MutableStateFlow(ChannelState(login))
    val state: StateFlow<ChannelState> = _state.asStateFlow()
    private var clipsShown = false
    private var watchedFor: List<Video>? = null
    private var watchedJob: Job? = null
    private val toggle = FollowToggle(follows, viewModelScope)

    /** The pagers' keys are the grid's: a video's id, a clip's slug. Clips ask in the period shown. */
    private val videosPager = Pager<Video>(viewModelScope, { it.id }) { cursor -> videos.videos(login, VideoType.Archive, VideoOrder.Newest, cursor) }
    private val clipsPager = Pager<Clip>(viewModelScope, { it.slug }) { cursor -> clips.clips(login, _state.value.period, cursor) }

    /** Follow, beside Watch live: hidden until Twitch says whether this person follows the channel. */
    val follow: StateFlow<FollowState> = toggle.state

    /** The video or clip opened last, so focus goes back to its card. */
    val lastOpened: String? get() = saved[LAST_OPENED]

    init {
        viewModelScope.launch {
            videosPager.state.collect { list ->
                _state.update { it.copy(videos = list) }
                // A first or a next page brings videos whose bars are not known yet.
                if (list is Paged.Ready && list.items !== watchedFor) refreshWatched()
            }
        }
        viewModelScope.launch { clipsPager.state.collect { list -> _state.update { it.copy(clips = list) } } }
        loadHeader()
        videosPager.load()
        toggle.load(login)
    }

    fun follow() = toggle.follow()

    fun unfollow() = toggle.unfollow()

    fun retryFollow() = toggle.retry()

    /** Back on the page: the follow may have changed in the player meanwhile, so Twitch is asked again. */
    fun refreshFollow() = toggle.refresh(login)

    fun select(tab: ChannelTab) {
        _state.update { it.copy(tab = tab) }
        if (tab == ChannelTab.Clips) showClips()
    }

    fun selectPeriod(period: ClipPeriod) {
        if (period == _state.value.period && clipsShown) return
        _state.update { it.copy(period = period) }
        clipsShown = true
        clipsPager.load()
    }

    /** The shown tab's next page, when a card of its last row has the focus. */
    fun more() = if (_state.value.tab == ChannelTab.Videos) videosPager.more() else clipsPager.more()

    /** Try again under a list that failed to load its next page: only that list asks again. */
    fun retryMore() = if (_state.value.tab == ChannelTab.Videos) videosPager.retry() else clipsPager.retry()

    fun retry() {
        val now = _state.value
        if (now.header == HeaderState.Unreachable) loadHeader()
        if (now.videos == Paged.Unreachable) videosPager.retry()
        if (now.clips == Paged.Unreachable) clipsPager.retry()
        // Follow did not show if its state failed to load with the page.
        toggle.refresh(login)
    }

    fun opened(key: String) {
        saved[LAST_OPENED] = key
    }

    /** Back from a video: the bars show where each one was left now. */
    fun refreshWatched() {
        val shown = (_state.value.videos as? Paged.Ready)?.items ?: return
        watchedFor = shown
        watchedJob?.cancel()
        watchedJob = viewModelScope.launch { watched(shown).let { result -> _state.update { it.copy(watched = result) } } }
    }

    private fun loadHeader() {
        _state.update { it.copy(header = HeaderState.Loading) }
        viewModelScope.launch {
            val header = try {
                channels.channel(login)?.let { HeaderState.Ready(it) } ?: HeaderState.Unknown
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HeaderState.Unreachable
            }
            _state.update { it.copy(header = header) }
        }
    }

    private fun showClips() {
        if (clipsShown) return
        clipsShown = true
        clipsPager.load()
    }

    private suspend fun watched(shown: List<Video>): Map<String, Float> = try {
        shown.mapNotNull { video -> positions.share(video.id, video.lengthSeconds)?.let { video.id to it } }.toMap()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyMap()
    }

    private companion object {
        const val LAST_OPENED = "last_opened"
    }
}
