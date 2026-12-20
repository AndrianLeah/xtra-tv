package io.github.andrianleah.xtratv.feature.search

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
import kotlinx.coroutines.flow.distinctUntilChanged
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
 * Searches 400 ms after typing stops; a newer query cancels the one still loading, so only the latest shows.
 * [retry] asks again for the same text (each attempt is a distinct value, so it is not dropped as a repeat).
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(private val source: SearchSource, private val settings: SettingsStore) : ViewModel() {
    private data class Query(val text: String, val attempt: Int)

    private val queries = MutableStateFlow(Query("", 0))

    val state: StateFlow<SearchState> = queries
        .debounce(400)
        .distinctUntilChanged()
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

    fun query(text: String) {
        queries.update { it.copy(text = text) }
    }

    fun retry() {
        queries.update { it.copy(attempt = it.attempt + 1) }
    }
}
