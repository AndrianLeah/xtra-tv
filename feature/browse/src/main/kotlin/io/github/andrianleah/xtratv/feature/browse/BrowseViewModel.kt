package io.github.andrianleah.xtratv.feature.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.navigation.enumOrNull
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.settings.StreamLanguagesSetting
import io.github.andrianleah.xtratv.core.settings.pickStreamLanguage
import io.github.andrianleah.xtratv.core.twitch.FollowedCategoriesSource
import io.github.andrianleah.xtratv.core.twitch.LIVE_LIST_AGE_MS
import io.github.andrianleah.xtratv.core.twitch.LiveStreamsSource
import io.github.andrianleah.xtratv.core.twitch.Pager
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.SignedIn
import io.github.andrianleah.xtratv.core.twitch.TopCategoriesSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

enum class BrowseTab { Live, Categories, Followed }

/**
 * What Browse shows: the [tab], the [live] streams in [order] and [languages] and the [categories], both in pages, and the
 * categories the person follows, most watched first ([followed]: asked in one request, so a list that is Ready has no
 * more; null while nobody is signed in, and the tab is hidden).
 */
data class BrowseState(
    val tab: BrowseTab = BrowseTab.Live,
    val live: Paged<LiveStream> = Paged.Loading,
    val categories: Paged<Category> = Paged.Loading,
    val followed: Paged<Category>? = null,
    val order: StreamOrder = StreamOrder.MostViewers,
    val languages: Set<StreamLanguage> = emptySet(),
)

/**
 * The live streams load as soon as the order and the languages remembered are known, and again each time either changes
 * (the languages are every list's, a category's too) and when Browse shows again and they are old; the categories load once; Followed loads when someone is signed in,
 * and again, quietly, each time Browse shows ([refreshFollowed]) and each time an unfollow ends ([PendingFollows]), a category
 * being unfollowed left out meanwhile. Switching tabs asks nothing.
 */
@HiltViewModel
class BrowseViewModel @Inject constructor(
    private val live: LiveStreamsSource,
    private val top: TopCategoriesSource,
    private val followedCategories: FollowedCategoriesSource,
    private val settings: SettingsStore,
    private val account: SignedIn,
    private val saved: SavedStateHandle,
    private val pending: PendingFollows,
    clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(firstState())
    val state: StateFlow<BrowseState> = _state.asStateFlow()

    /** Asks in the order and languages shown: a new choice starts the list over before its next page is asked. */
    private val livePager = Pager<LiveStream>(viewModelScope, { it.login }, clock::millis) { cursor ->
        val shown = _state.value
        live.liveStreams(shown.order, shown.languages, cursor)
    }
    private val categoriesPager = Pager<Category>(viewModelScope, { it.name }) { cursor -> top.topCategories(cursor) }
    private var followedJob: Job? = null

    /** The stream and the category opened last, so focus goes back to their cards. */
    val lastStream: String? get() = saved[LAST_STREAM]
    val lastCategory: String? get() = saved[LAST_CATEGORY]

    init {
        viewModelScope.launch { livePager.state.collect { live -> _state.update { it.copy(live = live) } } }
        viewModelScope.launch { categoriesPager.state.collect { categories -> _state.update { it.copy(categories = categories) } } }
        viewModelScope.launch {
            combine(settings.flow(BrowseOrderSetting), settings.flow(StreamLanguagesSetting), ::Pair).distinctUntilChanged().collect { (order, languages) ->
                _state.update { it.copy(order = order, languages = languages) }
                livePager.load()
            }
        }
        // A category's unfollow ended (Back may have raced it): what Twitch answered before it landed may be out of date.
        viewModelScope.launch { pending.settled.drop(1).collect { refreshFollowed() } }
        categoriesPager.load()
        if (_state.value.followed != null) loadFollowed(quiet = false)
    }

    /** Shows [tab]; Followed only while someone is signed in. */
    fun select(tab: BrowseTab) {
        if (tab == BrowseTab.Followed && _state.value.followed == null) return
        saved[TAB] = tab.name
        _state.update { it.copy(tab = tab) }
    }

    /** Remembers [order] for the person watching; the live streams follow the setting. */
    fun chooseOrder(order: StreamOrder) {
        viewModelScope.launch { settings.set(BrowseOrderSetting, order) }
    }

    /** Toggles [language] in or out of the languages of every list, or clears them (null: All languages). */
    fun pickLanguage(language: StreamLanguage?) {
        val current = _state.value.languages
        viewModelScope.launch { settings.pickStreamLanguage(current, language) }
    }

    /** The live streams' next page, when a card of their last row has the focus. */
    fun moreLive() = livePager.more()

    fun moreCategories() = categoriesPager.more()

    /** Try again, on the tab shown: its first page or its next page, or Followed. */
    fun retry() {
        when (_state.value.tab) {
            BrowseTab.Live -> livePager.retry()
            BrowseTab.Categories -> categoriesPager.retry()
            BrowseTab.Followed -> if (_state.value.followed == Paged.Unreachable) loadFollowed(quiet = false)
        }
    }

    /** Browse shows (again): Followed is asked again, and the live streams once they are old, both quietly. */
    fun start() {
        refreshFollowed()
        livePager.refresh(LIVE_LIST_AGE_MS)
    }

    /**
     * Followed again, quietly, each time Browse shows (a category may have been unfollowed on its page): what shows stays
     * until the answer, and a failure keeps it. The first load, still on its way, is as fresh as a new one.
     */
    fun refreshFollowed() {
        if (!account.signedIn()) {
            followedJob?.cancel()
            _state.update { it.signedOut() }
            return
        }
        val followed = _state.value.followed
        if (followed == Paged.Loading && followedJob?.isActive == true) return
        loadFollowed(quiet = followed != null)
    }

    fun openedStream(login: String) {
        saved[LAST_STREAM] = login
    }

    fun openedCategory(name: String) {
        saved[LAST_CATEGORY] = name
    }

    /** The saved tab, but Live for a saved Followed when nobody is signed in. */
    private fun firstState(): BrowseState {
        val signedIn = account.signedIn()
        val tab = saved.enumOrNull<BrowseTab>(TAB)?.takeIf { signedIn || it != BrowseTab.Followed }
        return BrowseState(tab = tab ?: BrowseTab.Live, followed = if (signedIn) Paged.Loading else null)
    }

    /** Loads Followed, most watched first; [quiet]: the list shown stays meanwhile, and a failure keeps it. */
    private fun loadFollowed(quiet: Boolean) {
        followedJob?.cancel()
        if (!quiet) _state.update { it.copy(followed = Paged.Loading) }
        followedJob = viewModelScope.launch {
            val categories = try {
                followedCategories.followedCategories()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ensureActive() // a blocking call that was cancelled may still fail late
                _state.update {
                    when {
                        !account.signedIn() -> it.signedOut()
                        it.followed == Paged.Loading -> it.copy(followed = Paged.Unreachable)
                        else -> it
                    }
                }
                return@launch
            }
            ensureActive()
            // What is being unfollowed is no longer followed, whatever Twitch said before the unfollow landed.
            val unfollowing = pending.names()
            val shown = categories.filterNot { it.name in unfollowing }
            _state.update { it.copy(followed = if (shown.isEmpty()) Paged.Empty else Paged.Ready(shown, More.End)) }
        }
    }

    /** Nobody is signed in: no Followed, and Live if it was shown. */
    private fun BrowseState.signedOut(): BrowseState = copy(followed = null, tab = if (tab == BrowseTab.Followed) BrowseTab.Live else tab)

    private companion object {
        const val TAB = "tab"
        const val LAST_STREAM = "last_stream"
        const val LAST_CATEGORY = "last_category"
    }
}
