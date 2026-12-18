package io.github.andrianleah.xtratv.feature.search

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.ChannelResult
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.twitch.Paged
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockup "Search — Show all: channels for “minecraft”" and its videos' page: one group, a grid that keeps loading. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class SearchAllScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun channel(login: String) = ChannelResult(login, login.uppercase(), null, null, null, null)
    private fun channels(count: Int, more: More = More.End) = Paged.Ready((0 until count).map { channel("c$it") }, more)
    private fun categories(vararg names: String, more: More = More.End) = Paged.Ready(names.map { Category(it, it, null, 10) }, more)
    private fun videos(vararg ids: String, more: More = More.End) = Paged.Ready(ids.map { Video(it, "V$it", 3_600, null, 10, null, "mara", "Mara") }, more)

    /** Whatever the page was told, by the name of the call. */
    private val calls = mutableListOf<String>()

    private fun show(state: MutableState<SearchAllState>, lastOpened: MutableState<String?> = mutableStateOf(null)) {
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    SearchAllContent(
                        query = "minecraft",
                        state = state.value,
                        lastOpened = lastOpened.value,
                        onChannel = { calls += "channel $it" },
                        onCategory = { calls += "category ${it.name}" },
                        onVideo = { calls += "video ${it.id}" },
                        onMore = { calls += "more" },
                        onRetryMore = { calls += "retry more" },
                        onRetry = { calls += "retry" },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun show(state: SearchAllState, lastOpened: String? = null): MutableState<SearchAllState> =
        mutableStateOf(state).also { show(it, mutableStateOf(lastOpened)) }

    private fun MutableState<SearchAllState>.becomes(state: SearchAllState) {
        compose.runOnIdle { value = state }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun box(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    /** The group's name in the page title's place, and “minecraft” beside it, `title-count` apart and centred on it. */
    @Test
    fun theTitleSaysGroupAndQuery() {
        val state = show(SearchAllState(SearchGroup.Channels, channels = channels(3)))
        val title = compose.onNodeWithText("Channels").getUnclippedBoundsInRoot()
        val query = compose.onNodeWithText("“minecraft”").getUnclippedBoundsInRoot()
        assertEquals("the page margin", 116.px.value, title.left.value, 1f)
        assertEquals("title-top", 84.px.value, title.top.value, 1f)
        assertEquals("title-count apart", (title.right + 20.px).value, query.left.value, 1f)
        assertEquals("centred on the title", ((title.top + title.bottom) / 2).value, ((query.top + query.bottom) / 2).value, 1f)

        state.becomes(SearchAllState(SearchGroup.Categories, categories = categories("Minecraft")))
        compose.onNodeWithText("Categories").assertIsDisplayed()
        state.becomes(SearchAllState(SearchGroup.Videos, videos = videos("1")))
        compose.onNodeWithText("Videos").assertIsDisplayed()
        compose.onNodeWithText("“minecraft”").assertIsDisplayed()
    }

    /** Mockup: seven tiles a row at the page margin, the first focused, the grid `grid-top` under content-top. */
    @Test
    fun channelsShowSevenARow() {
        show(SearchAllState(SearchGroup.Channels, channels = channels(14)))
        compose.onNodeWithTag("channel-c0").assertIsFocused()
        val first = box("channel-c0")
        assertEquals("the page margin", 116.px.value, first.left.value, 1f)
        assertEquals("grid-top under content-top", (240 + 40).px.value, first.top.value, 1f)
        (1..6).forEach { assertEquals("c$it in the first row", first.top.value, box("channel-c$it").top.value, 1f) }
        val eighth = box("channel-c7")
        assertEquals("the eighth starts the next row", first.left.value, eighth.left.value, 1f)
        assertTrue("the eighth is below the first row", eighth.top > first.bottom)
    }

    /** A card of the last row asks for the next page; while it loads, a row of the grid's placeholders follows the last card. */
    @Test
    fun theNextPageLoadsBelow() {
        val state = show(SearchAllState(SearchGroup.Channels, channels = channels(7, More.Idle)))
        compose.onNodeWithTag("channel-c0").assertIsFocused()
        assertEquals(listOf("more"), calls)

        state.becomes(SearchAllState(SearchGroup.Channels, channels = channels(7, More.Loading)))
        val placeholders = compose.onAllNodesWithTag("more-placeholder")
        placeholders.assertCountEquals(7)
        assertTrue("below the last row", placeholders[0].getUnclippedBoundsInRoot().top > box("channel-c0").bottom)

        state.becomes(SearchAllState(SearchGroup.Categories, categories = categories("a", "b", more = More.Loading)))
        compose.onAllNodesWithTag("more-placeholder").assertCountEquals(8)
        state.becomes(SearchAllState(SearchGroup.Videos, videos = videos("1", "2", more = More.Loading)))
        compose.onAllNodesWithTag("more-placeholder").assertCountEquals(4)
    }

    /** The next page failed: it says which, Down reaches Try again, and Try again asks for that page again. */
    @Test
    fun aFailedNextPageOffersTryAgain() {
        val state = show(SearchAllState(SearchGroup.Channels, channels = channels(3, More.Failed)))
        compose.onNodeWithTag("more-failed").assertTextEquals("Couldn’t load more channels")
        press(Key.DirectionDown)
        compose.onNodeWithTag("more-retry").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("retry more"), calls)

        state.becomes(SearchAllState(SearchGroup.Categories, categories = categories("a", more = More.Failed)))
        compose.onNodeWithTag("more-failed").assertTextEquals("Couldn’t load more categories")
        state.becomes(SearchAllState(SearchGroup.Videos, videos = videos("1", more = More.Failed)))
        compose.onNodeWithTag("more-failed").assertTextEquals("Couldn’t load more videos")
    }

    /** Back from what was opened: its card has the focus again, whichever group the page shows. */
    @Test
    fun backLandsOnTheOpenedItem() {
        val state = mutableStateOf(SearchAllState(SearchGroup.Channels, channels = channels(14)))
        val lastOpened = mutableStateOf<String?>("channel-c9")
        show(state, lastOpened)
        compose.onNodeWithTag("channel-c9").assertIsFocused()

        compose.runOnIdle { lastOpened.value = "b" }
        state.becomes(SearchAllState(SearchGroup.Categories, categories = categories("a", "b", "c")))
        compose.onNodeWithTag("category-b").assertIsFocused()

        compose.runOnIdle { lastOpened.value = "video-2" }
        state.becomes(SearchAllState(SearchGroup.Videos, videos = videos("1", "2", "3")))
        compose.onNodeWithTag("video-2").assertIsFocused()
    }

    /** OK opens what has the focus: a channel's page, a category's page, a video's player. */
    @Test
    fun okOpensTheFocusedItem() {
        val state = show(SearchAllState(SearchGroup.Channels, channels = channels(3)))
        press(Key.DirectionCenter)
        state.becomes(SearchAllState(SearchGroup.Categories, categories = categories("Chess")))
        press(Key.DirectionCenter)
        state.becomes(SearchAllState(SearchGroup.Videos, videos = videos("7")))
        press(Key.DirectionCenter)
        assertEquals(listOf("channel c0", "category Chess", "video 7"), calls)
    }

    /** The first page: the grid's own placeholders while it loads. */
    @Test
    fun theFirstPageLoadsWithTheGridsPlaceholders() {
        val state = show(SearchAllState(SearchGroup.Channels))
        compose.onAllNodesWithTag("grid-placeholder").assertCountEquals(14)
        state.becomes(SearchAllState(SearchGroup.Categories))
        compose.onAllNodesWithTag("grid-placeholder").assertCountEquals(16)
        state.becomes(SearchAllState(SearchGroup.Videos))
        compose.onAllNodesWithTag("grid-placeholder").assertCountEquals(8)
    }

    /** Nothing found says so; a first page that failed says what the Search page says, and Try again (focused) asks again. */
    @Test
    fun emptyAndFailedSaySo() {
        val state = show(SearchAllState(SearchGroup.Videos, videos = Paged.Empty))
        compose.onNodeWithText("No results for “minecraft”").assertIsDisplayed()

        state.becomes(SearchAllState(SearchGroup.Videos, videos = Paged.Unreachable))
        compose.onNodeWithText("Can’t reach Twitch").assertIsDisplayed()
        compose.onNodeWithText("Check the TV’s network connection.").assertIsDisplayed()
        compose.onNodeWithText("Try again").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("retry"), calls)
    }
}
