package io.github.andrianleah.xtratv.feature.search

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.twitch.CategoryStreamsSource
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

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val saved = SavedStateHandle(mapOf("name" to "Minecraft", "displayName" to "Minecraft"))
    private val stream = LiveStream("1", "yogscast", "Yogscast", null, "title", "Minecraft", 3427, null, null)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun loadsLiveStreams() = runTest(dispatcher) {
        val asked = mutableListOf<String>()
        val vm = CategoryViewModel(saved, CategoryStreamsSource { asked += it; listOf(stream) })
        runCurrent()
        assertEquals(CategoryState.Live(listOf(stream)), vm.state.value)
        assertEquals(listOf("Minecraft"), asked)
        assertEquals("Minecraft", vm.title)
    }

    @Test
    fun emptyCategory() = runTest(dispatcher) {
        val vm = CategoryViewModel(saved, CategoryStreamsSource { emptyList() })
        runCurrent()
        assertEquals(CategoryState.NobodyLive, vm.state.value)
    }
}
