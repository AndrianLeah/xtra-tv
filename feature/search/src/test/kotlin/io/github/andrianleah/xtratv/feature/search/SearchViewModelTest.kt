package io.github.andrianleah.xtratv.feature.search

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.ChannelResult
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.twitch.SearchResults
import io.github.andrianleah.xtratv.core.twitch.SearchSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private fun results(name: String) = SearchResults(listOf(ChannelResult(name, name, null, null, 10, null)), listOf(Category(name, name, null, 1)))

    private val saved = SavedStateHandle()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun debouncesTyping() = runTest(dispatcher) {
        val asked = mutableListOf<Pair<String, Long>>()
        val vm = SearchViewModel(SearchSource { asked += it to testScheduler.currentTime; results(it) }, MemorySettingsStore(), saved)

        vm.query("m"); advanceTimeBy(100)
        vm.query("mi"); advanceTimeBy(100)
        vm.query("min"); advanceTimeBy(401)
        runCurrent()

        assertEquals(listOf("min" to 600L), asked)
        assertEquals(SearchState.Results(results("min"), "min"), vm.state.value)
    }

    /** The search key asks at once for the current text, and the typing's own wait does not ask again. */
    @Test
    fun searchNowSkipsTheDebounce() = runTest(dispatcher) {
        val asked = mutableListOf<Pair<String, Long>>()
        val vm = SearchViewModel(SearchSource { asked += it to testScheduler.currentTime; results(it) }, MemorySettingsStore(), saved)

        vm.query("min"); advanceTimeBy(100)
        vm.searchNow("min")
        runCurrent()
        assertEquals(listOf("min" to 100L), asked)
        assertEquals(SearchState.Results(results("min"), "min"), vm.state.value)

        advanceTimeBy(1_000)
        assertEquals(1, asked.size)
    }

    @Test
    fun onlyTheLatestQueryWins() = runTest(dispatcher) {
        val vm = SearchViewModel(SearchSource { q -> if (q == "min") delay(1_000); results(q) }, MemorySettingsStore(), saved)

        vm.query("min"); advanceTimeBy(500)
        vm.query("minecraft"); advanceTimeBy(500)
        advanceTimeBy(2_000)

        assertEquals(SearchState.Results(results("minecraft"), "minecraft"), vm.state.value)
    }

    @Test
    fun blankIsIdle() = runTest(dispatcher) {
        val vm = SearchViewModel(SearchSource { results(it) }, MemorySettingsStore(), saved)
        vm.query("minecraft"); advanceTimeBy(500)
        vm.query("  "); advanceTimeBy(500)
        assertEquals(SearchState.Idle, vm.state.value)
    }

    @Test
    fun noResults() = runTest(dispatcher) {
        val vm = SearchViewModel(SearchSource { SearchResults(emptyList(), emptyList()) }, MemorySettingsStore(), saved)
        vm.query("zzzz"); advanceTimeBy(500)
        assertEquals(SearchState.NoResults("zzzz"), vm.state.value)
    }

    /** Past broadcasts alone are results: the page shows their row, not "No results". */
    @Test
    fun onlyVideosIsNotNoResults() = runTest(dispatcher) {
        val found = SearchResults(emptyList(), emptyList(), listOf(Video("v1", "Day 214", 3_600, null, 10, null, "mara", "Mara")))
        val vm = SearchViewModel(SearchSource { found }, MemorySettingsStore(), saved)
        vm.query("day 214"); advanceTimeBy(500)
        assertEquals(SearchState.Results(found, "day 214"), vm.state.value)
    }

    @Test
    fun tryAgainRepeatsTheSameQuery() = runTest(dispatcher) {
        var calls = 0
        val vm = SearchViewModel(SearchSource { if (calls++ == 0) throw IOException("offline") else results(it) }, MemorySettingsStore(), saved)
        vm.query("min"); advanceTimeBy(500)
        vm.retry(); advanceTimeBy(500)
        assertEquals(SearchState.Results(results("min"), "min"), vm.state.value)
    }

    @Test
    fun errorIsUnreachable() = runTest(dispatcher) {
        val vm = SearchViewModel(SearchSource { throw IOException("offline") }, MemorySettingsStore(), saved)
        vm.query("min"); advanceTimeBy(500)
        assertEquals(SearchState.Unreachable, vm.state.value)
    }

    @Test
    fun recentSearchesAreRememberedAndCleared() = runTest(dispatcher) {
        val vm = SearchViewModel(SearchSource { results(it) }, MemorySettingsStore(), saved)
        runCurrent()
        assertEquals(emptyList<String>(), vm.recent.value)

        vm.rememberSearch("chess"); vm.rememberSearch(" Minecraft "); vm.rememberSearch("CHESS")
        runCurrent()
        assertEquals(listOf("CHESS", "Minecraft"), vm.recent.value)

        vm.clearRecent()
        runCurrent()
        assertEquals(emptyList<String>(), vm.recent.value)
    }

    /** Android closed the app behind a video: the text came back without its results, and the page stayed empty. */
    @Test
    fun aSavedTextIsSearchedAgain() = runTest(dispatcher) {
        SearchViewModel(SearchSource { results(it) }, MemorySettingsStore(), saved).query("min")

        val back = SearchViewModel(SearchSource { results(it) }, MemorySettingsStore(), saved)
        assertEquals("min", back.text)
        runCurrent()
        assertEquals(SearchState.Results(results("min"), "min"), back.state.value)
    }

    /** The results stay: the same words with a space after them are the same search. */
    @Test
    fun aSpaceAfterTheWordAsksNothing() = runTest(dispatcher) {
        val asked = mutableListOf<String>()
        val vm = SearchViewModel(SearchSource { asked += it; delay(100); results(it) }, MemorySettingsStore(), saved)
        vm.query("luna"); advanceTimeBy(1_000)
        assertEquals(SearchState.Results(results("luna"), "luna"), vm.state.value)

        vm.query("luna "); advanceTimeBy(450)
        assertEquals(SearchState.Results(results("luna"), "luna"), vm.state.value)
        assertEquals(listOf("luna"), asked)
    }
}
