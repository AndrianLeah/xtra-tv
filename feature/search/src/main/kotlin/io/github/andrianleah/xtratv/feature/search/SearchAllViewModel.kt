package io.github.andrianleah.xtratv.feature.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.ChannelResult
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.navigation.SearchAllRoute
import io.github.andrianleah.xtratv.core.twitch.Paged
import io.github.andrianleah.xtratv.core.twitch.Pager
import io.github.andrianleah.xtratv.core.twitch.SearchGroupSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What Show all shows: its [group], and that group's list in pages; the other two stay [Paged.Loading], never asked. */
data class SearchAllState(
    val group: SearchGroup,
    val channels: Paged<ChannelResult> = Paged.Loading,
    val categories: Paged<Category> = Paged.Loading,
    val videos: Paged<Video> = Paged.Loading,
)

/**
 * Search's Show all (`SearchAllRoute`'s `query` and `group`): the group alone, from its first page, in Twitch's order,
 * a page after another as the grid asks ([more]); a repeat of a channel's login, a category's name or a video's id is
 * dropped.
 */
@HiltViewModel
class SearchAllViewModel @Inject constructor(private val saved: SavedStateHandle, private val source: SearchGroupSource) : ViewModel() {
    private val route = saved.toRoute<SearchAllRoute>()

    /** What was searched: the title says it beside the group's name. */
    val query: String = route.query

    /** The route carries the group's name: a route never carries an enum. */
    private val group = SearchGroup.valueOf(route.group)

    private val _state = MutableStateFlow(SearchAllState(group))
    val state: StateFlow<SearchAllState> = _state.asStateFlow()

    private val pager: Pager<*> = when (group) {
        SearchGroup.Channels -> pager({ it.login }, { source.channels(query, it) }) { shown, channels -> shown.copy(channels = channels) }
        SearchGroup.Categories -> pager({ it.name }, { source.categories(query, it) }) { shown, categories -> shown.copy(categories = categories) }
        SearchGroup.Videos -> pager({ it.id }, { source.videos(query, it) }) { shown, videos -> shown.copy(videos = videos) }
    }

    /** The grid's key of the item opened last (`channel-<login>`, a category's name, `video-<id>`), so the focus goes back to it. */
    val lastOpened: String? get() = saved[LAST_OPENED]

    init {
        pager.load()
    }

    /** The next page, when a card of the grid's last row has the focus. */
    fun more() = pager.more()

    /** Try again under the grid, after its next page failed: that page is asked again. */
    fun retryMore() = pager.retry()

    /** The page's own Try again, after the first page failed: it is asked again. */
    fun retry() = pager.retry()

    /** [key] as [lastOpened] says it. */
    fun opened(key: String) {
        saved[LAST_OPENED] = key
    }

    /** A pager for the group's items, told apart by [key], whose state [show] puts in the page's. */
    private fun <T> pager(key: (T) -> String, fetch: suspend (cursor: String?) -> Page<T>, show: (SearchAllState, Paged<T>) -> SearchAllState): Pager<T> =
        Pager(viewModelScope, key, fetch).also { pager ->
            viewModelScope.launch { pager.state.collect { paged -> _state.update { show(it, paged) } } }
        }

    private companion object {
        const val LAST_OPENED = "last_opened"
    }
}
