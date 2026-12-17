package io.github.andrianleah.xtratv.feature.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.twitch.LiveStreamsSource
import io.github.andrianleah.xtratv.core.twitch.TopCategoriesSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class BrowseTab { Live, Categories }

sealed interface TabState<out T> {
    data object Loading : TabState<Nothing>
    data class Ready<T>(val items: List<T>) : TabState<T>
    data object Empty : TabState<Nothing>
    data object Unreachable : TabState<Nothing>
}

data class BrowseState(
    val tab: BrowseTab = BrowseTab.Live,
    val live: TabState<LiveStream> = TabState.Loading,
    val categories: TabState<Category> = TabState.Loading,
)

/** Both tabs load once when Browse opens, so switching tabs is instant; only a failed tab loads again, on Retry. */
@HiltViewModel
class BrowseViewModel @Inject constructor(
    private val live: LiveStreamsSource,
    private val top: TopCategoriesSource,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val _state = MutableStateFlow(BrowseState(tab = saved.get<String>(TAB)?.let { name -> BrowseTab.entries.find { it.name == name } } ?: BrowseTab.Live))
    val state: StateFlow<BrowseState> = _state.asStateFlow()

    /** The stream and the category opened last, so focus goes back to their cards. */
    val lastStream: String? get() = saved[LAST_STREAM]
    val lastCategory: String? get() = saved[LAST_CATEGORY]

    init {
        loadLive()
        loadCategories()
    }

    fun select(tab: BrowseTab) {
        saved[TAB] = tab.name
        _state.update { it.copy(tab = tab) }
    }

    fun retry() {
        if (_state.value.live == TabState.Unreachable) loadLive()
        if (_state.value.categories == TabState.Unreachable) loadCategories()
    }

    fun openedStream(login: String) {
        saved[LAST_STREAM] = login
    }

    fun openedCategory(name: String) {
        saved[LAST_CATEGORY] = name
    }

    private fun loadLive() {
        _state.update { it.copy(live = TabState.Loading) }
        viewModelScope.launch { load { live.liveStreams(StreamOrder.MostViewers, emptySet(), null).items }.let { result -> _state.update { it.copy(live = result) } } }
    }

    private fun loadCategories() {
        _state.update { it.copy(categories = TabState.Loading) }
        viewModelScope.launch { load { top.topCategories(null).items }.let { result -> _state.update { it.copy(categories = result) } } }
    }

    private suspend fun <T> load(block: suspend () -> List<T>): TabState<T> = try {
        block().let { if (it.isEmpty()) TabState.Empty else TabState.Ready(it) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        TabState.Unreachable
    }

    private companion object {
        const val TAB = "tab"
        const val LAST_STREAM = "last_stream"
        const val LAST_CATEGORY = "last_category"
    }
}
