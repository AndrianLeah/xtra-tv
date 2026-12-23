package io.github.andrianleah.xtratv.feature.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.createGraph
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.ChannelResult
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.navigation.SearchAllRoute
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.twitch.SearchGroupSource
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchAllViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private fun channel(login: String, viewers: Int? = null) = ChannelResult(login, login, null, null, viewers, null)
    private fun category(name: String, viewers: Int = 10) = Category(name, name, null, viewers)
    private fun video(id: String, title: String = "title $id") = Video(id, title, 3_600, null, 10, null, "mara", "Mara")

    /** Twitch's answers, one line per request in [asked]: `<group> <query> <cursor>`. */
    private class FakeGroups(
        private val channels: (String?) -> Page<ChannelResult> = { Page(emptyList(), null) },
        private val categories: (String?) -> Page<Category> = { Page(emptyList(), null) },
        private val videos: (String?) -> Page<Video> = { Page(emptyList(), null) },
    ) : SearchGroupSource {
        val asked = mutableListOf<String>()

        override suspend fun channels(query: String, cursor: String?): Page<ChannelResult> {
            asked += "channels $query $cursor"
            return channels(cursor)
        }

        override suspend fun categories(query: String, cursor: String?): Page<Category> {
            asked += "categories $query $cursor"
            return categories(cursor)
        }

        override suspend fun videos(query: String, cursor: String?): Page<Video> {
            asked += "videos $query $cursor"
            return videos(cursor)
        }
    }

    /**
     * The handle Navigation gives Show all's page: the app's own destinations (SearchEntry's) on a real controller,
     * navigated to [route], so the group's name goes through the argument types the graph really uses.
     */
    private fun saved(route: SearchAllRoute): SavedStateHandle {
        val nav = NavHostController(ApplicationProvider.getApplicationContext())
        nav.navigatorProvider.addNavigator(ComposeNavigator())
        nav.setViewModelStore(ViewModelStore())
        nav.graph = nav.createGraph(startDestination = SearchRoute) { with(SearchEntry) { register(nav) } }
        nav.navigate(route)
        return checkNotNull(nav.currentBackStackEntry).savedStateHandle
    }

    private fun viewModel(source: SearchGroupSource, group: SearchGroup = SearchGroup.Channels, handle: SavedStateHandle = saved(SearchAllRoute("minecraft", group.name))) =
        SearchAllViewModel(handle, source)

    /** The list shown, whichever group's it is. */
    private val SearchAllViewModel.list: Paged<*>
        get() = when (val shown = state.value) {
            is SearchAllState.Channels -> shown.list
            is SearchAllState.Categories -> shown.list
            is SearchAllState.Videos -> shown.list
        }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    /** Each group asks only for itself, from its first page (Show all starts over, the row's items included). */
    @Test
    fun itAsksItsGroupFromTheStart() = runTest(dispatcher) {
        val source = FakeGroups(
            channels = { Page(listOf(channel("mara", viewers = 120)), null) },
            categories = { Page(listOf(category("Minecraft")), null) },
            videos = { Page(listOf(video("v1")), null) },
        )
        val channels = viewModel(source, SearchGroup.Channels)
        assertEquals(SearchAllState.Channels(), channels.state.value)
        assertEquals("minecraft", channels.query)
        runCurrent()
        assertEquals(listOf("channels minecraft null"), source.asked)
        assertEquals(SearchAllState.Channels(Paged.Ready(listOf(channel("mara", viewers = 120)), More.End)), channels.state.value)

        source.asked.clear()
        val categories = viewModel(source, SearchGroup.Categories)
        runCurrent()
        assertEquals(listOf("categories minecraft null"), source.asked)
        assertEquals(SearchAllState.Categories(Paged.Ready(listOf(category("Minecraft")), More.End)), categories.state.value)

        source.asked.clear()
        val videos = viewModel(source, SearchGroup.Videos)
        runCurrent()
        assertEquals(listOf("videos minecraft null"), source.asked)
        assertEquals(SearchAllState.Videos(Paged.Ready(listOf(video("v1")), More.End)), videos.state.value)
    }

    /** Each next page is asked from the cursor the group gave last; a blank one is the end. */
    @Test
    fun itKeepsLoadingFromTheGroupsCursor() = runTest(dispatcher) {
        val source = FakeGroups(
            channels = { cursor ->
                when (cursor) {
                    null -> Page(listOf(channel("a"), channel("b")), "MTA=")
                    "MTA=" -> Page(listOf(channel("c")), "NDA=")
                    else -> Page(listOf(channel("d")), "")
                }
            },
        )
        val vm = viewModel(source)
        runCurrent()
        assertEquals(Paged.Ready(listOf(channel("a"), channel("b")), More.Idle), vm.list)

        vm.more()
        runCurrent()
        assertEquals(Paged.Ready(listOf(channel("a"), channel("b"), channel("c")), More.Idle), vm.list)

        vm.more()
        runCurrent()
        assertEquals(listOf("channels minecraft null", "channels minecraft MTA=", "channels minecraft NDA="), source.asked)
        assertEquals(Paged.Ready(listOf("a", "b", "c", "d").map { channel(it) }, More.End), vm.list)

        vm.more()
        runCurrent()
        assertEquals("nothing is asked after the end", 3, source.asked.size)
    }

    /** Twitch may send an item again on the next page: a channel by its login, a category by its name, a video by its id. */
    @Test
    fun repeatsAreDropped() = runTest(dispatcher) {
        val source = FakeGroups(
            channels = { cursor -> if (cursor == null) Page(listOf(channel("a"), channel("b")), "MTA=") else Page(listOf(channel("b", viewers = 9), channel("c")), null) },
            categories = { cursor -> if (cursor == null) Page(listOf(category("Chess")), "MTA=") else Page(listOf(category("Chess", viewers = 99), category("Go")), null) },
            videos = { cursor -> if (cursor == null) Page(listOf(video("1")), "MTA=") else Page(listOf(video("1", "renamed"), video("2")), null) },
        )
        val channels = viewModel(source, SearchGroup.Channels)
        val categories = viewModel(source, SearchGroup.Categories)
        val videos = viewModel(source, SearchGroup.Videos)
        runCurrent()
        channels.more()
        categories.more()
        videos.more()
        runCurrent()

        assertEquals(Paged.Ready(listOf(channel("a"), channel("b"), channel("c")), More.End), channels.list)
        assertEquals(Paged.Ready(listOf(category("Chess"), category("Go")), More.End), categories.list)
        assertEquals(Paged.Ready(listOf(video("1"), video("2")), More.End), videos.list)
    }

    @Test
    fun anEmptyGroupSaysSo() = runTest(dispatcher) {
        val vm = viewModel(FakeGroups(), SearchGroup.Categories)
        runCurrent()
        assertEquals(SearchAllState.Categories(Paged.Empty), vm.state.value)
    }

    /** The first page failed: the page's Try again asks for it again; a next page that failed asks again from its cursor. */
    @Test
    fun aFailedFirstPageRetries() = runTest(dispatcher) {
        var reachable = false
        var nextFails = true
        val source = FakeGroups(
            videos = { cursor ->
                when {
                    !reachable -> throw IOException("offline")
                    cursor == null -> Page(listOf(video("1")), "MTA=")
                    nextFails -> throw IOException("offline")
                    else -> Page(listOf(video("2")), null)
                }
            },
        )
        val vm = viewModel(source, SearchGroup.Videos)
        runCurrent()
        assertEquals(Paged.Unreachable, vm.list)

        reachable = true
        vm.retry()
        runCurrent()
        assertEquals(Paged.Ready(listOf(video("1")), More.Idle), vm.list)

        vm.more()
        runCurrent()
        assertEquals(Paged.Ready(listOf(video("1")), More.Failed), vm.list)

        nextFails = false
        vm.retry()
        runCurrent()
        assertEquals(listOf("videos minecraft null", "videos minecraft null", "videos minecraft MTA=", "videos minecraft MTA="), source.asked)
        assertEquals(Paged.Ready(listOf(video("1"), video("2")), More.End), vm.list)
    }

    /** What was opened is kept with the page, so Back lands on it even after the app was put away. */
    @Test
    fun theOpenedItemIsKept() = runTest(dispatcher) {
        val handle = saved(SearchAllRoute("minecraft", SearchGroup.Channels.name))
        val vm = viewModel(FakeGroups(), handle = handle)
        assertEquals(null, vm.lastOpened)
        vm.opened("channel-mara")
        assertEquals("channel-mara", vm.lastOpened)
        assertEquals("channel-mara", viewModel(FakeGroups(), handle = handle).lastOpened)
    }
}
