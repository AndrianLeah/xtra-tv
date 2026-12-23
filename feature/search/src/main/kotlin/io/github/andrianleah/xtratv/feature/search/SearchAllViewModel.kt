package io.github.andrianleah.xtratv.feature.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.ChannelResult
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.navigation.SearchAllRoute
import io.github.andrianleah.xtratv.core.twitch.Pager
import io.github.andrianleah.xtratv.core.twitch.SearchGroupSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** What Show all shows: one [group]'s list, in pages. */
sealed interface SearchAllState {
    val group: SearchGroup

    data class Channels(val list: Paged<ChannelResult> = Paged.Loading) : SearchAllState {
        override val group get() = SearchGroup.Channels
    }

    data class Categories(val list: Paged<Category> = Paged.Loading) : SearchAllState {
        override val group get() = SearchGroup.Categories
    }

    data class Videos(val list: Paged<Video> = Paged.Loading) : SearchAllState {
        override val group get() = SearchGroup.Videos
    }
}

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
    private val list: GroupList<*> = when (SearchGroup.valueOf(route.group)) {
        SearchGroup.Channels -> GroupList(Pager(viewModelScope, { it.login }) { source.channels(query, it) }, SearchAllState::Channels)
        SearchGroup.Categories -> GroupList(Pager(viewModelScope, { it.name }) { source.categories(query, it) }, SearchAllState::Categories)
        SearchGroup.Videos -> GroupList(Pager(viewModelScope, { it.id }) { source.videos(query, it) }, SearchAllState::Videos)
    }
    val state: StateFlow<SearchAllState> = list.state(viewModelScope)

    /** The grid's key of the item opened last (`channel-<login>`, a category's name, `video-<id>`), so the focus goes back to it. */
    val lastOpened: String? get() = saved[LAST_OPENED]

    init {
        list.pager.load()
    }

    /** The next page, when a card of the grid's last row has the focus. */
    fun more() = list.pager.more()

    /** Try again, in the page's place or under the grid: the page that failed, the first or a next one, is asked again. */
    fun retry() = list.pager.retry()

    /** [key] as [lastOpened] says it. */
    fun opened(key: String) {
        saved[LAST_OPENED] = key
    }

    private companion object {
        const val LAST_OPENED = "last_opened"
    }
}

/** A group's [pager], and what its list is on the page ([show]). */
private class GroupList<T>(val pager: Pager<T>, private val show: (Paged<T>) -> SearchAllState) {
    fun state(scope: CoroutineScope): StateFlow<SearchAllState> =
        pager.state.map(show).stateIn(scope, SharingStarted.Eagerly, show(pager.state.value))
}
