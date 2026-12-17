package io.github.andrianleah.xtratv.feature.category

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.CategoryInfo
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.player.share
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.settings.StreamLanguagesSetting
import io.github.andrianleah.xtratv.core.settings.picked
import io.github.andrianleah.xtratv.core.twitch.CategoryFollowSource
import io.github.andrianleah.xtratv.core.twitch.CategorySource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.FollowToggle
import io.github.andrianleah.xtratv.core.twitch.Paged
import io.github.andrianleah.xtratv.core.twitch.Pager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class CategoryTab { Live, Videos, Clips }

/**
 * What a category's page shows: the [tab]; the header's [info] (null until Twitch answers, and when it does not); the
 * [live] streams in [order], the [videos] of [videoType] in [videoOrder] and the [clips] of [period], each in pages and
 * in [languages] (Browse's: one setting for every list). [watched] is each loaded video's watched share, 0 to 1, from
 * where it was left (the bar under its preview, as on the channel page).
 */
data class CategoryState(
    val tab: CategoryTab = CategoryTab.Live,
    val info: CategoryInfo? = null,
    val live: Paged<LiveStream> = Paged.Loading,
    val videos: Paged<Video> = Paged.Loading,
    val clips: Paged<Clip> = Paged.Loading,
    val order: StreamOrder = CategoryOrderSetting.default,
    val videoType: VideoType = CategoryVideoTypeSetting.default,
    val videoOrder: VideoOrder = CategoryVideoOrderSetting.default,
    val period: ClipPeriod = CategoryClipPeriodSetting.default,
    val languages: Set<StreamLanguage> = emptySet(),
    val watched: Map<String, Float> = emptyMap(),
)

/** The choices the lists are asked in, as the settings hold them. */
private data class Choices(
    val order: StreamOrder,
    val videoType: VideoType,
    val videoOrder: VideoOrder,
    val period: ClipPeriod,
    val languages: Set<StreamLanguage>,
)

/**
 * A category's page (`CategoryRoute`'s `name` and `displayName`). The header and Live load when the page opens, Live as
 * soon as the choices remembered are known; Videos and Clips the first time their tab shows. Each list loads again when
 * its choices or the languages change. Follow is [FollowToggle]'s, asked by the category's name and done with the
 * game's id. How much of each video was watched comes from [positions], for every page that lands and again on return.
 */
@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val categories: CategorySource,
    follows: CategoryFollowSource,
    private val settings: SettingsStore,
    private val positions: ResumePositions,
) : ViewModel() {
    private val name: String = checkNotNull(saved["name"]) { "CategoryRoute without a name" }

    /** The route's name: the page's title until Twitch gives the header, and if it never does. */
    val title: String = saved["displayName"] ?: name

    private val _state = MutableStateFlow(CategoryState(tab = savedTab()))
    val state: StateFlow<CategoryState> = _state.asStateFlow()

    private val toggle = FollowToggle(follows, viewModelScope)

    /** Follow, in the header: hidden while nobody is signed in and until Twitch says whether this person follows the category. */
    val follow: StateFlow<FollowState> = toggle.state

    /** Each list asks in the choices shown: a new choice starts it over before its next page is asked. */
    private val livePager = Pager<LiveStream>(viewModelScope, { it.login }) { cursor ->
        val shown = _state.value
        categories.streams(name, shown.order, shown.languages, cursor)
    }
    private val videosPager = Pager<Video>(viewModelScope, { it.id }) { cursor ->
        val shown = _state.value
        categories.videos(name, shown.videoType, shown.videoOrder, shown.languages, cursor)
    }
    private val clipsPager = Pager<Clip>(viewModelScope, { it.slug }) { cursor ->
        val shown = _state.value
        categories.clips(name, shown.period, shown.languages, cursor)
    }

    /** The choices the lists were last asked in; null until the settings are known. */
    private var asked: Choices? = null

    /** Whether Videos and Clips have shown yet: each list loads the first time its tab does. */
    private var videosShown = false
    private var clipsShown = false

    /** The videos the bars were last asked for, and the job asking. */
    private var watchedFor: List<Video>? = null
    private var watchedJob: Job? = null

    /** The header did not load: Try again asks for it again. */
    private var infoFailed = false

    /** The card opened last (a stream's login, `video-<id>`, `clip-<slug>`), so the focus goes back to it. */
    val lastOpened: String? get() = saved[LAST_OPENED]

    init {
        viewModelScope.launch { livePager.state.collect { live -> _state.update { it.copy(live = live) } } }
        viewModelScope.launch {
            videosPager.state.collect { videos ->
                _state.update { it.copy(videos = videos) }
                // A first or a next page brings videos whose bars are not known yet.
                if (videos is Paged.Ready && videos.items !== watchedFor) refreshWatched()
            }
        }
        viewModelScope.launch { clipsPager.state.collect { clips -> _state.update { it.copy(clips = clips) } } }
        viewModelScope.launch {
            combine(
                settings.flow(CategoryOrderSetting),
                settings.flow(CategoryVideoTypeSetting),
                settings.flow(CategoryVideoOrderSetting),
                settings.flow(CategoryClipPeriodSetting),
                settings.flow(StreamLanguagesSetting),
                ::Choices,
            ).distinctUntilChanged().collect(::chosen)
        }
        loadInfo()
        toggle.load(name)
        showing(_state.value.tab)
    }

    /** Shows [tab]; Videos and Clips load the first time they show. */
    fun select(tab: CategoryTab) {
        saved[TAB] = tab.name
        _state.update { it.copy(tab = tab) }
        showing(tab)
    }

    /** Remembers [order] for the person watching, for every category; Live follows the setting. */
    fun chooseOrder(order: StreamOrder) {
        viewModelScope.launch { settings.set(CategoryOrderSetting, order) }
    }

    fun chooseVideoType(type: VideoType) {
        viewModelScope.launch { settings.set(CategoryVideoTypeSetting, type) }
    }

    fun chooseVideoOrder(order: VideoOrder) {
        viewModelScope.launch { settings.set(CategoryVideoOrderSetting, order) }
    }

    fun choosePeriod(period: ClipPeriod) {
        viewModelScope.launch { settings.set(CategoryClipPeriodSetting, period) }
    }

    /** Toggles [language] in or out of the languages of every list, or clears them (null: All languages). */
    fun pickLanguage(language: StreamLanguage?) {
        val languages = _state.value.languages.picked(language)
        viewModelScope.launch { settings.set(StreamLanguagesSetting, languages) }
    }

    /** The shown tab's next page, when a card of its last row has the focus. */
    fun more() = pager(_state.value.tab).more()

    /** Try again under a list that failed to load its next page: only that list asks again. */
    fun retryMore() = pager(_state.value.tab).retry()

    /** The page starts (again): a header that failed alone loads again, without a press on Try again. */
    fun start() {
        if (infoFailed) loadInfo()
    }

    /** The page's own Try again: the shown tab's first page or its next one, and the header and Follow if they did not load. */
    fun retry() {
        pager(_state.value.tab).retry()
        if (infoFailed) loadInfo()
        toggle.refresh(name)
    }

    fun follow() = toggle.follow()

    fun unfollow() = toggle.unfollow()

    fun retryFollow() = toggle.retry()

    /** Back on the page: the follow may have changed elsewhere (Browse, another TV), so Twitch is asked again. */
    fun refreshFollow() = toggle.refresh(name)

    /** Back from a video: the bars show where each video loaded was left now. */
    fun refreshWatched() {
        val shown = (_state.value.videos as? Paged.Ready)?.items ?: return
        watchedFor = shown
        watchedJob?.cancel()
        watchedJob = viewModelScope.launch {
            val result = watched(shown)
            _state.update { it.copy(watched = result) }
        }
    }

    /** [key] as [lastOpened] says it. */
    fun opened(key: String) {
        saved[LAST_OPENED] = key
    }

    private fun pager(tab: CategoryTab): Pager<*> = when (tab) {
        CategoryTab.Live -> livePager
        CategoryTab.Videos -> videosPager
        CategoryTab.Clips -> clipsPager
    }

    /** Shows [now] and asks again each list whose choices changed, Videos and Clips only once their tab has shown. */
    private fun chosen(now: Choices) {
        val before = asked
        asked = now
        _state.update {
            it.copy(order = now.order, videoType = now.videoType, videoOrder = now.videoOrder, period = now.period, languages = now.languages)
        }
        val languages = before?.languages != now.languages
        if (before == null || languages || before.order != now.order) livePager.load()
        if (videosShown && (before == null || languages || before.videoType != now.videoType || before.videoOrder != now.videoOrder)) videosPager.load()
        if (clipsShown && (before == null || languages || before.period != now.period)) clipsPager.load()
    }

    /** The first time Videos or Clips shows, its list loads: at once if the choices are known, else as soon as they are. */
    private fun showing(tab: CategoryTab) {
        when (tab) {
            CategoryTab.Live -> Unit
            CategoryTab.Videos -> if (!videosShown) {
                videosShown = true
                if (asked != null) videosPager.load()
            }
            CategoryTab.Clips -> if (!clipsShown) {
                clipsShown = true
                if (asked != null) clipsPager.load()
            }
        }
    }

    private suspend fun watched(shown: List<Video>): Map<String, Float> = try {
        shown.mapNotNull { video -> positions.share(video.id, video.lengthSeconds)?.let { video.id to it } }.toMap()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }

    private fun loadInfo() {
        infoFailed = false
        viewModelScope.launch {
            val info = try {
                categories.info(name)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ensureActive() // a blocking call that was cancelled may still fail late
                infoFailed = true
                return@launch
            }
            _state.update { it.copy(info = info) }
        }
    }

    /** The tab saved with the page, else Live. */
    private fun savedTab(): CategoryTab = saved.get<String>(TAB)?.let { tab -> CategoryTab.entries.find { it.name == tab } } ?: CategoryTab.Live

    private companion object {
        const val TAB = "tab"
        const val LAST_OPENED = "last_opened"
    }
}
