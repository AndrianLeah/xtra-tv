package io.github.andrianleah.xtratv.feature.channel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.navigation.enumOrNull
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.player.WatchedShares
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.ApplicationScope
import io.github.andrianleah.xtratv.core.twitch.ChannelFollows
import io.github.andrianleah.xtratv.core.twitch.ChannelSource
import io.github.andrianleah.xtratv.core.twitch.ClipsSource
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.FollowToggle
import io.github.andrianleah.xtratv.core.twitch.LoadOnShow
import io.github.andrianleah.xtratv.core.twitch.Pager
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.ScheduleSource
import io.github.andrianleah.xtratv.core.twitch.VideosSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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
 * time their tab opens. Each list loads again when its choices change ([LoadOnShow]). The header is asked again, quietly,
 * each time the page shows ([refreshHeader]).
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
    @ChannelFollows pending: PendingFollows,
    @ApplicationScope requests: CoroutineScope,
) : ViewModel() {
    private val login: String = checkNotNull(saved["login"])
    private val _state = MutableStateFlow(ChannelState(login, tab = saved.enumOrNull<ChannelTab>(TAB) ?: ChannelTab.Videos))
    val state: StateFlow<ChannelState> = _state.asStateFlow()
    private var headerJob: Job? = null
    private val watchedShares = WatchedShares(viewModelScope, positions)
    private val toggle = FollowToggle(follows, viewModelScope, requests, pending = pending)

    /** The pagers' keys are the grid's: a video's id, a clip's slug. Each asks in the choices shown. */
    private val videosPager = Pager<Video>(viewModelScope, { it.id }) { cursor ->
        val shown = _state.value
        videos.videos(login, shown.videoType, shown.videoOrder, cursor)
    }
    private val clipsPager = Pager<Clip>(viewModelScope, { it.slug }) { cursor -> clips.clips(login, _state.value.period, cursor) }

    /** The schedule is one page, keyed by the segment's id: a segment Twitch repeats shows once, as it came first. */
    private val schedulePager = Pager<ScheduleSegment>(viewModelScope, { it.id }) { Page(schedules.schedule(login), next = null) }

    private val videosList = LoadOnShow<Pair<VideoType, VideoOrder>>(videosPager)
    private val clipsList = LoadOnShow<ClipPeriod>(clipsPager)

    /** The schedule is asked in no choice. */
    private val scheduleList = LoadOnShow<Unit>(schedulePager).apply { ask(Unit) }

    /** Follow, beside Watch live: hidden until Twitch says whether this person follows the channel. */
    val follow: StateFlow<FollowState> = toggle.state

    /** The video or clip opened last, so focus goes back to its card. */
    val lastOpened: String? get() = saved[LAST_OPENED]

    init {
        viewModelScope.launch {
            videosPager.state.collect { list ->
                // A first or a next page brings videos whose bars are not known yet: they are asked for first, so a card's first frame has its bar.
                val watched = watchedShares.show(list, WatchedShares.LIST_WAIT_MS)
                _state.update { it.copy(videos = list, watched = watched) }
            }
        }
        viewModelScope.launch { clipsPager.state.collect { list -> _state.update { it.copy(clips = list) } } }
        viewModelScope.launch { schedulePager.state.collect { list -> _state.update { it.copy(schedule = list) } } }
        viewModelScope.launch { watchedShares.shares.collect { shares -> _state.update { it.copy(watched = shares) } } }
        viewModelScope.launch {
            combine(
                settings.flow(ChannelVideoTypeSetting),
                settings.flow(ChannelVideoOrderSetting),
                settings.flow(ChannelClipPeriodSetting),
                ::Choices,
            ).distinctUntilChanged().collect(::chosen)
        }
        loadHeader(quiet = false)
        toggle.load(login)
        videosList.show() // the first tab's list loads with the page, whichever tab was left open
        list(_state.value.tab).show()
    }

    fun follow() = toggle.follow()

    fun unfollow() = toggle.unfollow()

    fun retryFollow() = toggle.retry()

    /** Back on the page: the follow may have changed in the player meanwhile, so Twitch is asked again. */
    fun refreshFollow() = toggle.refresh(login)

    fun select(tab: ChannelTab) {
        saved[TAB] = tab.name
        _state.update { it.copy(tab = tab) }
        list(tab).show()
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

    /** The shown tab's next page, when a card of its last row has the focus; the schedule is one page, so it has none. */
    fun more() = pager(_state.value.tab).more()

    /** Try again under a list that failed to load its next page: only that list asks again. */
    fun retryMore() = pager(_state.value.tab).retry()

    fun retry() {
        val now = _state.value
        if (now.header == HeaderState.Unreachable) loadHeader(quiet = false)
        if (now.videos == Paged.Unreachable) videosPager.retry()
        if (now.clips == Paged.Unreachable) clipsPager.retry()
        if (now.schedule == Paged.Unreachable) schedulePager.retry()
        // Follow did not show if its state failed to load with the page.
        toggle.refresh(login)
    }

    fun opened(key: String) {
        saved[LAST_OPENED] = key
    }

    /** Back from a video: the bars show where each one was left now. */
    fun refreshWatched() {
        watchedShares.refreshAgain()
    }

    /** Back on the page: the stream may have ended or started meanwhile. What shows stays until the answer, and when there is none. */
    fun refreshHeader() {
        if (headerJob?.isActive != true) loadHeader(quiet = true)
    }

    /** [quiet]: only a page takes the place of what shows, never a wait or a failure. */
    private fun loadHeader(quiet: Boolean) {
        if (!quiet) _state.update { it.copy(header = HeaderState.Loading) }
        headerJob = viewModelScope.launch {
            val header = try {
                channels.channel(login)?.let { HeaderState.Ready(it) } ?: HeaderState.Unknown
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                HeaderState.Unreachable
            }
            if (!quiet || header is HeaderState.Ready) _state.update { it.copy(header = header) }
        }
    }

    /** Shows [now], then asks each list again whose choices changed. */
    private fun chosen(now: Choices) {
        _state.update { it.copy(videoType = now.videoType, videoOrder = now.videoOrder, period = now.period) }
        videosList.ask(now.videoType to now.videoOrder)
        clipsList.ask(now.period)
    }

    private fun list(tab: ChannelTab): LoadOnShow<*> = when (tab) {
        ChannelTab.Videos -> videosList
        ChannelTab.Clips -> clipsList
        ChannelTab.Schedule -> scheduleList
    }

    private fun pager(tab: ChannelTab): Pager<*> = when (tab) {
        ChannelTab.Videos -> videosPager
        ChannelTab.Clips -> clipsPager
        ChannelTab.Schedule -> schedulePager
    }

    private companion object {
        const val TAB = "tab"
        const val LAST_OPENED = "last_opened"
    }
}
