package io.github.andrianleah.xtratv.feature.browse

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.twitch.LiveStreamsSource
import io.github.andrianleah.xtratv.core.twitch.TopCategoriesSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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
class BrowseViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val stream = LiveStream("1", "luna", "Luna", null, "title", "Chess", 10, null, null)
    private val category = Category("Just Chatting", "Just Chatting", null, 560_170)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun loadsBothTabsOnce() = runTest(dispatcher) {
        var popular = 0
        var top = 0
        val vm = BrowseViewModel(LiveStreamsSource { _, _, _ -> popular++; Page(listOf(stream), null) }, TopCategoriesSource { top++; Page(listOf(category), null) }, SavedStateHandle())
        runCurrent()
        assertEquals(BrowseState(BrowseTab.Live, TabState.Ready(listOf(stream)), TabState.Ready(listOf(category))), vm.state.value)

        vm.select(BrowseTab.Categories)
        vm.select(BrowseTab.Live)
        vm.select(BrowseTab.Categories)
        runCurrent()

        assertEquals(BrowseTab.Categories, vm.state.value.tab)
        assertEquals(1, popular)
        assertEquals(1, top)
    }

    @Test
    fun retryReloadsOnlyWhatFailed() = runTest(dispatcher) {
        var popular = 0
        var top = 0
        val vm = BrowseViewModel(
            LiveStreamsSource { _, _, _ -> popular++; if (popular == 1) throw IOException("offline") else Page(listOf(stream), null) },
            TopCategoriesSource { top++; Page(listOf(category), null) },
            SavedStateHandle(),
        )
        runCurrent()
        assertEquals(TabState.Unreachable, vm.state.value.live)

        vm.retry()
        runCurrent()

        assertEquals(TabState.Ready(listOf(stream)), vm.state.value.live)
        assertEquals(2, popular)
        assertEquals(1, top)
    }

    @Test
    fun nothingLiveIsEmpty() = runTest(dispatcher) {
        val vm = BrowseViewModel(LiveStreamsSource { _, _, _ -> Page(emptyList(), null) }, TopCategoriesSource { Page(listOf(category), null) }, SavedStateHandle())
        runCurrent()
        assertEquals(TabState.Empty, vm.state.value.live)
    }
}
