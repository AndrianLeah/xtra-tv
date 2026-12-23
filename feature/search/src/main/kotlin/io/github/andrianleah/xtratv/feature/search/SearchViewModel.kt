package io.github.andrianleah.xtratv.feature.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.SearchResults
import io.github.andrianleah.xtratv.core.twitch.SearchSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SearchState {
    data object Idle : SearchState
    data object Searching : SearchState
    /** What [query] (trimmed) found. */
    data class Results(val results: SearchResults, val query: String) : SearchState
    data class NoResults(val query: String) : SearchState
    data object Unreachable : SearchState
}

/**
 * Searches 400 ms after typing stops, or at once for [searchNow] (the keyboard's search key); a newer query cancels the one
 * still loading, so only the latest shows; a space before or after the words is no newer query. [retry] asks again for the same text (each attempt is a distinct value, so it is not dropped as a repeat).
 * The text is in [saved] too: Android may drop the activity behind a video and make it again, and then the search is asked
 * again as it was. In a new process the app starts anew, and so does the search.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val source: SearchSource,
    private val settings: SettingsStore,
    private val saved: SavedStateHandle,
) : ViewModel() {
    /** What the field holds. */
    var text by mutableStateOf(saved.get<String>(TEXT).orEmpty())
        private set

    /** [now]: skip the debounce; it is not part of what makes a query a repeat. */
    private data class Query(val text: String, val attempt: Int, val now: Boolean = false)

    private val queries = MutableStateFlow(Query(text, 0, now = true))

    val state: StateFlow<SearchState> = queries
        .debounce { if (it.now) 0L else 400L }
        .distinctUntilChangedBy { it.text.trim() to it.attempt }
        .transformLatest { asked ->
            val query = asked.text.trim()
            if (query.isEmpty()) return@transformLatest emit(SearchState.Idle)
            emit(SearchState.Searching)
            emit(
                try {
                    source.search(query).let {
                        if (it.channels.isEmpty() && it.categories.isEmpty() && it.videos.isEmpty()) SearchState.NoResults(query) else SearchState.Results(it, query)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    SearchState.Unreachable
                },
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SearchState.Idle)

    /** The last eight searches of the person watching, newest first. */
    val recent: StateFlow<List<String>> = settings.flow(RecentSearchesSetting)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Keeps [query] on top of the recent searches; the page calls it when a result or Show all opens, never at each letter. */
    fun rememberSearch(query: String) {
        viewModelScope.launch { settings.set(RecentSearchesSetting, settings.flow(RecentSearchesSetting).first().remembering(query)) }
    }

    fun clearRecent() {
        viewModelScope.launch { settings.set(RecentSearchesSetting, emptyList()) }
    }

    fun query(text: String) = ask(text, now = false)

    /** Searches [text] at once, without the wait: the keyboard's search key. The same text already asked is not asked again. */
    fun searchNow(text: String) = ask(text, now = true)

    private fun ask(text: String, now: Boolean) {
        this.text = text
        saved[TEXT] = text
        queries.update { it.copy(text = text, now = now) }
    }

    fun retry() {
        queries.update { it.copy(attempt = it.attempt + 1) }
    }

    private companion object {
        const val TEXT = "text"
    }
}
