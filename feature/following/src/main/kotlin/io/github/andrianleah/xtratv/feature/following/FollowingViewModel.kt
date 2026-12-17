package io.github.andrianleah.xtratv.feature.following

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.FollowedChannelsSource
import io.github.andrianleah.xtratv.core.twitch.FollowedLiveSource
import io.github.andrianleah.xtratv.core.twitch.FollowedVideosSource
import io.github.andrianleah.xtratv.core.twitch.PopularLiveSource
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale
import javax.inject.Inject

sealed interface FollowingState {
    data object Loading : FollowingState
    data class Live(val streams: List<LiveStream>) : FollowingState
    /** [popular]: who is watched most right now, to watch instead; empty when Twitch did not say. */
    data class NobodyLive(val popular: List<LiveStream>) : FollowingState
    data class Unreachable(val retryInSec: Int) : FollowingState
    data object SignedOut : FollowingState
}

enum class FollowingTab { Live, Videos, Channels }

/** A list of the Videos or the Channels tab. */
sealed interface TabState<out T> {
    data object Loading : TabState<Nothing>
    data class Ready<T>(val items: List<T>) : TabState<T>
    data object Empty : TabState<Nothing>
    data class Unreachable(val retryInSec: Int) : TabState<Nothing>
}

/**
 * The tab shown and the lists of the Videos and Channels tabs ([channels] in [order]); the Live tab is [FollowingState].
 * [colors]: each login's colour, for the video cards; [watched]: how much of each video was seen.
 */
data class FollowingTabs(
    val tab: FollowingTab = FollowingTab.Live,
    val channels: TabState<FollowedChannel> = TabState.Loading,
    val videos: TabState<Video> = TabState.Loading,
    val order: FollowedOrder = FollowedOrder.LastLive,
    val colors: Map<String, String?> = emptyMap(),
    val watched: Map<String, Float> = emptyMap(),
)

@HiltViewModel
class FollowingViewModel @Inject constructor(
    private val source: FollowedLiveSource,
    private val popularLive: PopularLiveSource,
    private val followedChannels: FollowedChannelsSource,
    private val followedVideos: FollowedVideosSource,
    private val positions: ResumePositions,
    private val settings: SettingsStore,
    private val tokens: TokenStore,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val _state = MutableStateFlow<FollowingState>(FollowingState.Loading)
    val state: StateFlow<FollowingState> = _state.asStateFlow()
    private var job: Job? = null

    private val _tabs = MutableStateFlow(FollowingTabs(tab = saved.get<String>(TAB)?.let { name -> FollowingTab.entries.find { it.name == name } } ?: FollowingTab.Live))
    val tabs: StateFlow<FollowingTabs> = _tabs.asStateFlow()

    /** Loads the selected tab's list, and tries again while Twitch cannot be reached. */
    private var tabJob: Job? = null

    /** Asked once each time the screen finds nobody live: a list that changed every minute would move under the focus. */
    private var popular: List<LiveStream> = emptyList()

    /** The channel opened last, so focus goes back to its card when the stream is closed. */
    val lastOpened: String? get() = saved[LAST_OPENED]

    /** The channel opened last from the Channels tab, so focus goes back to its tile. */
    val lastChannel: String? get() = saved[LAST_CHANNEL]

    /** The video opened last from the Videos tab, so focus goes back to its card. */
    val lastVideo: String? get() = saved[LAST_VIDEO]

    init {
        viewModelScope.launch {
            settings.flow(FollowedOrderSetting).collect { order -> _tabs.update { it.copy(order = order, channels = it.channels.inOrder(order)) } }
        }
        start()
    }

    /**
     * Loads now, then every minute (every 10 seconds while Twitch is unreachable). The screen stops it when hidden. The
     * Videos or Channels tab, when selected, loads again too, quietly: its list stays until the answer replaces it.
     */
    fun start() {
        if (tabJob?.isActive != true) loadTab(quiet = true)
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
        tabJob?.cancel()
        tabJob = null
    }

    fun retry() {
        stop()
        start()
    }

    fun opened(login: String) {
        saved[LAST_OPENED] = login
    }

    /** Shows [tab]; its list loads the first time, or again after it failed. */
    fun select(tab: FollowingTab) {
        if (tab == _tabs.value.tab) return
        saved[TAB] = tab.name
        _tabs.update { it.copy(tab = tab) }
        tabJob?.cancel()
        tabJob = null
        val shown = when (tab) {
            FollowingTab.Live -> return
            FollowingTab.Videos -> _tabs.value.videos
            FollowingTab.Channels -> _tabs.value.channels
        }
        if (shown == TabState.Loading || shown is TabState.Unreachable) loadTab(quiet = false)
    }

    /** Remembers [order] for the person watching; the list follows the setting. */
    fun choose(order: FollowedOrder) {
        viewModelScope.launch { settings.set(FollowedOrderSetting, order) }
    }

    /** "Try again" on a tab that could not reach Twitch: now, not at the next retry. */
    fun retryTab() {
        tabJob?.cancel()
        loadTab(quiet = true)
    }

    fun openedChannel(login: String) {
        saved[LAST_CHANNEL] = login
    }

    fun openedVideo(id: String) {
        saved[LAST_VIDEO] = id
    }

    /** Loads the selected tab's list ([quiet]: the one shown stays meanwhile), every 10 seconds while it fails. */
    private fun loadTab(quiet: Boolean) {
        val tab = _tabs.value.tab
        if (tab == FollowingTab.Live) return
        tabJob = viewModelScope.launch {
            if (!quiet) _tabs.update { if (tab == FollowingTab.Videos) it.copy(videos = TabState.Loading) else it.copy(channels = TabState.Loading) }
            while (true) {
                val failed = if (tab == FollowingTab.Videos) loadVideos(reuseChannels = !quiet) else loadChannels()
                if (!failed) break
                delay(RETRY_SEC * 1_000L)
            }
        }
    }

    /** Loads the Channels tab's list; true when Twitch could not be reached. */
    private suspend fun loadChannels(): Boolean {
        val next = channels()
        _tabs.update { it.copy(channels = next.inOrder(it.order)) }
        return next is TabState.Unreachable
    }

    /**
     * Loads the Videos tab: the latest videos of the channels most recently live. The channels come first, when they are
     * not loaded yet or [reuseChannels] is false (they are then the Channels tab's too); true when Twitch could not be reached.
     */
    private suspend fun loadVideos(reuseChannels: Boolean): Boolean {
        val known = _tabs.value.channels
        if (!(reuseChannels && (known is TabState.Ready || known == TabState.Empty)) && loadChannels()) {
            _tabs.update { it.copy(videos = TabState.Unreachable(RETRY_SEC)) }
            return true
        }
        val followed = (_tabs.value.channels as? TabState.Ready)?.items.orEmpty()
        val ids = recentlyLive(followed)
        if (ids.isEmpty()) {
            _tabs.update { it.copy(videos = TabState.Empty) }
            return false
        }
        val videos = try {
            followedVideos.latestVideos(ids, VIDEOS_PER_CHANNEL)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _tabs.update { it.copy(videos = TabState.Unreachable(RETRY_SEC)) }
            return true
        }
        val shares = watched(videos)
        _tabs.update {
            it.copy(
                videos = if (videos.isEmpty()) TabState.Empty else TabState.Ready(videos),
                colors = followed.associate { channel -> channel.login to channel.colorHex },
                watched = shares,
            )
        }
        return false
    }

    /** Each video's watched share, 0 to 1, from where it was left. */
    private suspend fun watched(shown: List<Video>): Map<String, Float> = try {
        shown.mapNotNull { video ->
            val ms = positions.get(video.id) ?: return@mapNotNull null
            if (video.lengthSeconds <= 0) null else video.id to (ms / (video.lengthSeconds * 1_000f)).coerceIn(0f, 1f)
        }.toMap()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyMap()
    }

    private suspend fun channels(): TabState<FollowedChannel> = try {
        followedChannels.followedChannels().let { if (it.isEmpty()) TabState.Empty else TabState.Ready(it) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        TabState.Unreachable(RETRY_SEC)
    }

    /** The list in [order]; names compare in the app's language, ignoring case and accents. */
    private fun TabState<FollowedChannel>.inOrder(order: FollowedOrder): TabState<FollowedChannel> =
        if (this is TabState.Ready) TabState.Ready(items.ordered(order, Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY })) else this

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
        const val LAST_CHANNEL = "last_channel"
        const val LAST_VIDEO = "last_video"
        const val TAB = "tab"
        const val VIDEOS_PER_CHANNEL = 5
        const val REFRESH_MS = 60_000L
        const val RETRY_SEC = 10
    }
}
