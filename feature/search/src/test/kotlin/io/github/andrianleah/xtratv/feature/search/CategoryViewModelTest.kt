package io.github.andrianleah.xtratv.feature.search

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.model.CategoryInfo
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.twitch.CategorySource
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

/** Only [streams] is asked until the category's page (Task 9) uses the rest. */
private class FakeCategories(private val streamsOf: (String) -> List<LiveStream>) : CategorySource {
    override suspend fun info(name: String): CategoryInfo? = null
    override suspend fun streams(name: String, order: StreamOrder, languages: Set<StreamLanguage>, cursor: String?): Page<LiveStream> {
        assertEquals(StreamOrder.MostViewers, order)
        assertEquals(emptySet<StreamLanguage>(), languages)
        assertEquals(null, cursor)
        return Page(streamsOf(name), null)
    }
    override suspend fun videos(name: String, type: VideoType, order: VideoOrder, languages: Set<StreamLanguage>, cursor: String?): Page<Video> =
        error("not asked")
    override suspend fun clips(name: String, period: ClipPeriod, languages: Set<StreamLanguage>, cursor: String?): Page<Clip> = error("not asked")
}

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
        val vm = CategoryViewModel(saved, FakeCategories { asked += it; listOf(stream) })
        runCurrent()
        assertEquals(CategoryState.Live(listOf(stream)), vm.state.value)
        assertEquals(listOf("Minecraft"), asked)
        assertEquals("Minecraft", vm.title)
    }

    @Test
    fun emptyCategory() = runTest(dispatcher) {
        val vm = CategoryViewModel(saved, FakeCategories { emptyList() })
        runCurrent()
        assertEquals(CategoryState.NobodyLive, vm.state.value)
    }
}
