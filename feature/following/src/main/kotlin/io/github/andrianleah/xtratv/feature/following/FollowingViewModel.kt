package io.github.andrianleah.xtratv.feature.following

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.quietly
import io.github.andrianleah.xtratv.core.navigation.enumOrNull
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.player.WatchedShares
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.ChannelFollows
import io.github.andrianleah.xtratv.core.twitch.FollowedChannelsSource
import io.github.andrianleah.xtratv.core.twitch.FollowedLiveSource
import io.github.andrianleah.xtratv.core.twitch.FollowedVideosSource
import io.github.andrianleah.xtratv.core.twitch.LiveStreamsSource
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.SignedIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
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
    data object Unreachable : FollowingState
    data object SignedOut : FollowingState
}

enum class FollowingTab { Live, Videos, Channels }

/**
 * The tab shown and the lists of the Videos and Channels tabs ([channels] in [order]); the Live tab is [FollowingState].
 * [colors]: each login's colour, for the video cards; [watched]: how much of each video was seen.
 */
data class FollowingTabs(
    val tab: FollowingTab = FollowingTab.Live,
    val channels: Paged<FollowedChannel> = Paged.Loading,
    val videos: Paged<Video> = Paged.Loading,
    val order: FollowedOrder = FollowedOrder.LastLive,
    val colors: Map<String, String?> = emptyMap(),
    val watched: Map<String, Float> = emptyMap(),
)

@HiltViewModel
class FollowingViewModel @Inject constructor(
    private val source: FollowedLiveSource,
    private val liveStreams: LiveStreamsSource,
    private val followedChannels: FollowedChannelsSource,
    private val followedVideos: FollowedVideosSource,
    positions: ResumePositions,
    private val settings: SettingsStore,
    private val account: SignedIn,
    private val saved: SavedStateHandle,
    @ChannelFollows private val pending: PendingFollows,
) : ViewModel() {
    /** Who is watched most right now, as Twitch last said; asked with each answer that nobody followed is live. */
    private val popular = MutableStateFlow<List<LiveStream>>(emptyList())

    /** Twitch refused the sign-in: no list is asked for any more. */
    private val signedOut = MutableStateFlow(false)

    private val live = RefreshingList(viewModelScope, REFRESH_MS) { followedLive() }
    private val channels = RefreshingList(viewModelScope) { everyFollow() }
    private val videos = RefreshingList(viewModelScope) { latestVideos() }
    private val watchedShares = WatchedShares(viewModelScope, positions)

    val state: StateFlow<FollowingState> = combine(live.state, popular, signedOut) { live, popular, signedOut ->
        if (signedOut) {
            FollowingState.SignedOut
        } else {
            when (live) {
                Paged.Loading -> FollowingState.Loading
                is Paged.Ready -> FollowingState.Live(live.items)
                Paged.Empty -> FollowingState.NobodyLive(popular)
                Paged.Unreachable -> FollowingState.Unreachable
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, FollowingState.Loading)

    private val _tabs = MutableStateFlow(FollowingTabs(tab = saved.enumOrNull<FollowingTab>(TAB) ?: FollowingTab.Live))
    val tabs: StateFlow<FollowingTabs> = _tabs.asStateFlow()

    /** Every follow, as read since the page was last shown; null until then. Videos goes by it instead of reading them again. */
    private var follows: List<FollowedChannel>? = null

    /** Whether the page is on screen: hidden, it asks for nothing. */
    private var showing = false

    /** The channel opened last, so focus goes back to its card when the stream is closed. */
    val lastOpened: String? get() = saved[LAST_OPENED]

    /** The channel opened last from the Channels tab, so focus goes back to its tile. */
    val lastChannel: String? get() = saved[LAST_CHANNEL]

    /** The video opened last from the Videos tab, so focus goes back to its card. */
    val lastVideo: String? get() = saved[LAST_VIDEO]

    init {
        viewModelScope.launch { channels.state.collect { list -> _tabs.update { it.copy(channels = list.inOrder(it.order)) } } }
        viewModelScope.launch {
            videos.state.collect { list ->
                // The bars of new videos are asked for first, so a card's first frame has its bar.
                val watched = watchedShares.show(list, WatchedShares.LIST_WAIT_MS)
                _tabs.update { it.copy(videos = list, colors = it.channels.colors(), watched = watched) }
            }
        }
        viewModelScope.launch { watchedShares.shares.collect { shares -> _tabs.update { it.copy(watched = shares) } } }
        viewModelScope.launch {
            settings.flow(FollowedOrderSetting).collect { order -> _tabs.update { it.copy(order = order, channels = it.channels.inOrder(order)) } }
        }
        // A follow or an unfollow ended (Back may have raced it): what Twitch answered before it landed may be out of date.
        viewModelScope.launch { pending.settled.drop(1).collect { if (showing) retry() } }
        start()
    }

    /**
     * Loads now: Live, then again every minute, and the Videos or the Channels tab when selected; every 10 seconds while
     * Twitch is unreachable. What shows stays until an answer replaces it, but for the videos' bars, which show at once
     * where each was left. The screen stops it when hidden.
     */
    fun start() {
        showing = true
        signedOut.value = false
        live.start()
        tabList()?.start()
        watchedShares.refreshAgain()
    }

    fun stop() {
        showing = false
        live.stop()
        channels.stop()
        videos.stop()
        follows = null
    }

    fun retry() {
        stop()
        start()
    }

    fun opened(login: String) {
        saved[LAST_OPENED] = login
    }

    /** Shows [tab] and loads its list, quietly when it shows one already. */
    fun select(tab: FollowingTab) {
        if (tab == _tabs.value.tab) return
        saved[TAB] = tab.name
        tabList()?.stop()
        _tabs.update { it.copy(tab = tab) }
        tabList()?.start(startOver = true)
    }

    /** Remembers [order] for the person watching; the list follows the setting. */
    fun choose(order: FollowedOrder) {
        viewModelScope.launch { settings.set(FollowedOrderSetting, order) }
    }

    /** "Try again" on a tab that could not reach Twitch: now, not at the next retry. */
    fun retryTab() {
        tabList()?.run {
            stop()
            start()
        }
    }

    fun openedChannel(login: String) {
        saved[LAST_CHANNEL] = login
    }

    fun openedVideo(id: String) {
        saved[LAST_VIDEO] = id
    }

    /** The selected tab's list; null on Live, which goes on under the other two (the title counts who is live). */
    private fun tabList(): RefreshingList<*>? = when (_tabs.value.tab) {
        FollowingTab.Live -> null
        FollowingTab.Videos -> videos
        FollowingTab.Channels -> channels
    }

    private suspend fun followedLive(): List<LiveStream> {
        val streams = try {
            source.followedLive().stillFollowed { it.login }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive() // a blocking call that was cancelled may still fail late
            // A refused refresh empties the token store; Twitch then answers without a user, whatever the code.
            if (!account.signedIn()) {
                signedOut.value = true
                stop()
            }
            throw e
        }
        // Before the answer shows, so that nobody live comes with who to watch instead; a failure keeps the last ones.
        if (streams.isEmpty()) popular.value = quietly { liveStreams.liveStreams(StreamOrder.MostViewers, emptySet(), cursor = null).items } ?: popular.value
        return streams
    }

    private suspend fun everyFollow(): List<FollowedChannel> {
        val every = followedChannels.followedChannels().stillFollowed { it.login }
        currentCoroutineContext().ensureActive()
        follows = every
        return every
    }

    /** The latest videos of the channels most recently live. The follows come first, when they are not read yet: the Channels tab shows them too. */
    private suspend fun latestVideos(): List<Video> {
        val ids = recentlyLive(follows ?: channels.refresh())
        val latest = if (ids.isEmpty()) emptyList() else followedVideos.latestVideos(ids, VIDEOS_PER_CHANNEL)
        // The same videos again do not count as a new list, but where the last one was left may have been saved meanwhile.
        watchedShares.refreshAgain()
        return latest
    }

    /** Without the channels being unfollowed, by [login]: they are not followed any more, whatever Twitch said before the unfollow landed. */
    private fun <T> List<T>.stillFollowed(login: (T) -> String): List<T> {
        val unfollowing = pending.names()
        return filterNot { login(it) in unfollowing }
    }

    /** The list in [order]; names compare in the app's language, ignoring case and accents. */
    private fun Paged<FollowedChannel>.inOrder(order: FollowedOrder): Paged<FollowedChannel> =
        if (this is Paged.Ready) copy(items = items.ordered(order, Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY })) else this

    /** Each channel's colour, by login. */
    private fun Paged<FollowedChannel>.colors(): Map<String, String?> =
        (this as? Paged.Ready)?.items.orEmpty().associate { it.login to it.colorHex }

    private companion object {
        const val LAST_OPENED = "last_opened"
        const val LAST_CHANNEL = "last_channel"
        const val LAST_VIDEO = "last_video"
        const val TAB = "tab"
        const val VIDEOS_PER_CHANNEL = 5
        const val REFRESH_MS = 60_000L
    }
}
