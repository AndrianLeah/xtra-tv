package io.github.andrianleah.xtratv.feature.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.twitch.CategorySource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface CategoryState {
    data object Loading : CategoryState
    data class Live(val streams: List<LiveStream>) : CategoryState
    data object NobodyLive : CategoryState
    data object Unreachable : CategoryState
}

/** A category's live streams, loaded when the page opens and again on "Try again". */
@HiltViewModel
class CategoryViewModel @Inject constructor(saved: SavedStateHandle, private val source: CategorySource) : ViewModel() {
    private val name: String = checkNotNull(saved["name"]) { "CategoryRoute without a name" }
    val title: String = saved["displayName"] ?: name

    private val _state = MutableStateFlow<CategoryState>(CategoryState.Loading)
    val state: StateFlow<CategoryState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.value = CategoryState.Loading
        viewModelScope.launch {
            _state.value = try {
                source.streams(name, StreamOrder.MostViewers, emptySet(), null).items.let { if (it.isEmpty()) CategoryState.NobodyLive else CategoryState.Live(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                CategoryState.Unreachable
            }
        }
    }
}
