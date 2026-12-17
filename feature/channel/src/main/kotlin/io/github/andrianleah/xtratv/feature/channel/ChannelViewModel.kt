package io.github.andrianleah.xtratv.feature.channel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.player.share
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.ChannelSource
import io.github.andrianleah.xtratv.core.twitch.ClipsSource
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.FollowToggle
import io.github.andrianleah.xtratv.core.twitch.Paged
import io.github.andrianleah.xtratv.core.twitch.Pager
import io.github.andrianleah.xtratv.core.twitch.ScheduleSource
import io.github.andrianleah.xtratv.core.twitch.VideosSource
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ChannelTab { Videos, Clips, Schedule }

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
    val videoType: VideoType = ChannelVideoTypeSetting.default,
    val videoOrder: VideoOrder = ChannelVideoOrderSetting.default,
    val period: ClipPeriod = ChannelClipPeriodSetting.default,
    val clips: Paged<Clip> = Paged.Loading,
    val schedule: Paged<ScheduleSegment> = Paged.Loading,
    val watched: Map<String, Float> = emptyMap(),
)

/** The choices the lists are asked in, as the settings hold them. */
private data class Choices(val videoType: VideoType, val videoOrder: VideoOrder, val period: ClipPeriod)

/**
 * The page loads at once, its videos as soon as the choices remembered are known; clips and the schedule load the first
 * time their tab opens. Each list loads again when its choices change.
 */
@HiltViewModel
class ChannelViewModel @Inject constructor(
    private val channels: ChannelSource,
    private val videos: VideosSource,
    private val clips: ClipsSource,
    private val schedules: ScheduleSource,
    follows: FollowSource,
    private val settings: SettingsStore,
    private val positions: ResumePositions,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val login: String = checkNotNull(saved["login"])
    private val _state = MutableStateFlow(ChannelState(login))
    val state: StateFlow<ChannelState> = _state.asStateFlow()
    private var clipsShown = false
    private var scheduleShown = false

    /** The choices the lists were last asked in; null until the settings are known. */
    private var asked: Choices? = null
    private var watchedFor: List<Video>? = null
    private var watchedJob: Job? = null
    private val toggle = FollowToggle(follows, viewModelScope)

    /** The pagers' keys are the grid's: a video's id, a clip's slug. Each asks in the choices shown. */
    private val videosPager = Pager<Video>(viewModelScope, { it.id }) { cursor ->
        val shown = _state.value
        videos.videos(login, shown.videoType, shown.videoOrder, cursor)
    }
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
        viewModelScope.launch {
            combine(
                settings.flow(ChannelVideoTypeSetting),
                settings.flow(ChannelVideoOrderSetting),
                settings.flow(ChannelClipPeriodSetting),
                ::Choices,
            ).distinctUntilChanged().collect(::chosen)
        }
        loadHeader()
        toggle.load(login)
    }

    fun follow() = toggle.follow()

    fun unfollow() = toggle.unfollow()

    fun retryFollow() = toggle.retry()

    /** Back on the page: the follow may have changed in the player meanwhile, so Twitch is asked again. */
    fun refreshFollow() = toggle.refresh(login)

    fun select(tab: ChannelTab) {
        _state.update { it.copy(tab = tab) }
        when (tab) {
            ChannelTab.Videos -> Unit
            ChannelTab.Clips -> showClips()
            ChannelTab.Schedule -> showSchedule()
        }
    }

    /** Remember the choices for the person watching, for every channel; the lists follow the settings. */
    fun chooseVideoType(type: VideoType) {
        viewModelScope.launch { settings.set(ChannelVideoTypeSetting, type) }
    }

    fun chooseVideoOrder(order: VideoOrder) {
        viewModelScope.launch { settings.set(ChannelVideoOrderSetting, order) }
    }

    fun choosePeriod(period: ClipPeriod) {
        viewModelScope.launch { settings.set(ChannelClipPeriodSetting, period) }
    }

    /** The shown tab's next page, when a card of its last row has the focus; the schedule is one page. */
    fun more() = when (_state.value.tab) {
        ChannelTab.Videos -> videosPager.more()
        ChannelTab.Clips -> clipsPager.more()
        ChannelTab.Schedule -> Unit
    }

    /** Try again under a list that failed to load its next page: only that list asks again. */
    fun retryMore() = when (_state.value.tab) {
        ChannelTab.Videos -> videosPager.retry()
        ChannelTab.Clips -> clipsPager.retry()
        ChannelTab.Schedule -> Unit
    }

    fun retry() {
        val now = _state.value
        if (now.header == HeaderState.Unreachable) loadHeader()
        if (now.videos == Paged.Unreachable) videosPager.retry()
        if (now.clips == Paged.Unreachable) clipsPager.retry()
        if (now.schedule == Paged.Unreachable) loadSchedule()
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

    /** Shows [now] and asks again each list whose choices changed; clips only once their tab has shown. */
    private fun chosen(now: Choices) {
        val before = asked
        asked = now
        _state.update { it.copy(videoType = now.videoType, videoOrder = now.videoOrder, period = now.period) }
        if (before == null || before.videoType != now.videoType || before.videoOrder != now.videoOrder) videosPager.load()
        if (clipsShown && (before == null || before.period != now.period)) clipsPager.load()
    }

    /** The first time Clips shows, they load: at once if the choices are known, else as soon as they are. */
    private fun showClips() {
        if (clipsShown) return
        clipsShown = true
        if (asked != null) clipsPager.load()
    }

    /** The first time Schedule shows, the channel's next streams load; they are one list, with no next page. */
    private fun showSchedule() {
        if (scheduleShown) return
        scheduleShown = true
        loadSchedule()
    }

    private fun loadSchedule() {
        _state.update { it.copy(schedule = Paged.Loading) }
        viewModelScope.launch {
            val schedule: Paged<ScheduleSegment> = try {
                schedules.schedule(login).let { if (it.isEmpty()) Paged.Empty else Paged.Ready(it, More.End) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Paged.Unreachable
            }
            _state.update { it.copy(schedule = schedule) }
        }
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
