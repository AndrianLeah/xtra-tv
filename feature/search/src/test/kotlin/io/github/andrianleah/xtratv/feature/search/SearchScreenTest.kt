package io.github.andrianleah.xtratv.feature.search

import io.github.andrianleah.xtratv.core.model.Category
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import io.github.andrianleah.xtratv.core.designsystem.px
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.ChannelResult
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.Video
import androidx.compose.ui.test.assertTextContains
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.navigation.TopNav
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.twitch.SearchResults
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * Keys from a remote's D-pad must leave the search field: Compose keeps arrow keys inside a text field unless they
 * come from a physical D-pad-only device, which neither tests nor the emulator's keypad are.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class SearchScreenTest {
    @get:Rule val compose = createComposeRule()

    private val results = SearchState.Results(
        SearchResults((0..6).map { ChannelResult("c$it", "C$it", null, null, 100 - it, null) }, emptyList()),
        "lirik",
    )
    private val nav = TopNav(
        listOf(TopNavItem(FollowingRoute, R.string.search_title, DesignR.drawable.ic_following, 0), TopNavItem(SearchRoute, R.string.search_title, DesignR.drawable.ic_search, 1)),
    ) {}

    private fun show(
        state: SearchState = results,
        lastOpened: String? = null,
        focusField: Boolean = true,
        onChannel: (String) -> Unit = {},
        onVideo: (Video) -> Unit = {},
        onShowAll: (String, SearchGroup) -> Unit = { _, _ -> },
        onRemember: (String) -> Unit = {},
    ) {
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            CompositionLocalProvider(LocalTopNav provides nav) {
                TvMode {
                    XtraTvTheme {
                        SearchContent(
                            state, "lirik", lastOpened, {}, onChannel, {}, {},
                            onVideo = onVideo, onShowAll = onShowAll, onRemember = onRemember,
                        )
                    }
                }
            }
        }
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        if (focusField) compose.onNodeWithTag("search-field").requestFocus()
        compose.waitForIdle()
    }

    @Test
    fun comingBackFocusesTheResultYouOpened() {
        show(lastOpened = "channel-c3", focusField = false)
        compose.onNodeWithTag("channel-c3").assertIsFocused()
    }

    @Test
    fun downFromTheFieldGoesToTheFirstResult() {
        show()
        compose.onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("channel-c0").assertIsFocused()
    }

    @Test
    fun upFromTheFieldLeavesItForTheTopBar() {
        show()
        compose.onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionUp) }
        compose.onNodeWithTag("search-field").assertIsNotFocused()
    }

    /** Gboard's search key: the keyboard closes and the focus goes to the best match, as Down does. */
    @Test
    fun theSearchKeyClosesTheKeyboardAndGoesToTheResults() {
        assertEquals(1 to true, pressSearchKey(typed = "lirik"))
    }

    /** The results on screen are for an earlier text: the keyboard closes, the focus stays (the list is about to change). */
    @Test
    fun theSearchKeyWithStaleResultsOnlyClosesTheKeyboard() {
        assertEquals(1 to false, pressSearchKey(typed = "lirikk"))
    }

    /** Presses the search key with [typed] in the field over the `lirik` results; returns the hides and whether the first result got the focus. */
    private fun pressSearchKey(typed: String): Pair<Int, Boolean> {
        var hidden = 0
        val keyboard = object : SoftwareKeyboardController {
            override fun show() = Unit
            override fun hide() { hidden++ }
        }
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            CompositionLocalProvider(LocalTopNav provides nav, LocalSoftwareKeyboardController provides keyboard) {
                TvMode { XtraTvTheme { SearchContent(results, typed, null, {}, {}, {}, {}) } }
            }
        }
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        compose.onNodeWithTag("search-field").requestFocus()
        compose.waitForIdle()

        compose.onNodeWithTag("search-field").performImeAction()
        compose.waitForIdle()

        val first = compose.onNodeWithTag("channel-c0").fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }
        return hidden to first
    }

    /** The search key before the results for the text arrive: it searches at once, and the focus goes to the first result when they land. */
    @Test
    fun theSearchKeyBeforeTheResultsFocusesTheFirstResultWhenTheyArrive() {
        val searched = mutableListOf<String>()
        var state by mutableStateOf<SearchState>(SearchState.Searching)
        pressSearchKeyOver({ state }, { "lirik" }, searched)
        assertEquals(listOf("lirik"), searched)

        state = results
        compose.waitForIdle()
        compose.onNodeWithTag("channel-c0").assertIsFocused()
    }

    /** The text changes before the results arrive: nothing jumps. */
    @Test
    fun theSearchKeyIsForgottenWhenTheTextChangesBeforeTheResultsArrive() {
        var state by mutableStateOf<SearchState>(SearchState.Searching)
        var text by mutableStateOf("lirik")
        pressSearchKeyOver({ state }, { text }, mutableListOf())

        text = "liri"
        compose.waitForIdle()
        state = results
        compose.waitForIdle()
        compose.onNodeWithTag("channel-c0").assertIsNotFocused()
    }

    private fun pressSearchKeyOver(state: () -> SearchState, text: () -> String, searched: MutableList<String>) {
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            CompositionLocalProvider(LocalTopNav provides nav) {
                TvMode { XtraTvTheme { SearchContent(state(), text(), null, {}, {}, {}, {}, onSearch = { searched += it }) } }
            }
        }
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        compose.onNodeWithTag("search-field").requestFocus()
        compose.waitForIdle()
        compose.onNodeWithTag("search-field").performImeAction()
        compose.waitForIdle()
    }

    @Test
    fun theFieldShowsTheQuery() {
        show()
        compose.onNodeWithTag("search-field").assertTextEquals("lirik")
    }

    @Test
    fun whatIsTypedGoesUpOnce() {
        val typed = mutableListOf<String>()
        compose.setContent {
            CompositionLocalProvider(LocalTopNav provides nav) {
                TvMode { XtraTvTheme { SearchContent(SearchState.Idle, "", null, { typed += it }, {}, {}, {}) } }
            }
        }
        compose.onNodeWithTag("search-field").performTextInput("lirik")
        compose.waitForIdle()
        assertEquals(listOf("lirik"), typed)
    }

    /** The empty and the unreachable states are the one message: its shape is 260. */
    @Test
    fun everyEmptyAndFailedStateIsTheStateMessage() {
        val state = androidx.compose.runtime.mutableStateOf<SearchState>(SearchState.NoResults("zzz"))
        compose.setContent {
            CompositionLocalProvider(LocalTopNav provides nav) {
                TvMode { XtraTvTheme { SearchContent(state.value, "zzz", null, {}, {}, {}, {}) } }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        compose.runOnIdle { state.value = SearchState.Unreachable }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
    }

    /** The field is 96 px high and spans the page between its margins, under the title. */
    @Test
    fun theFieldSitsUnderTheTitle() {
        show()
        val field = compose.onNodeWithTag("search-field").getUnclippedBoundsInRoot()
        assertEquals(96.px.value, (field.bottom - field.top).value, 1f)
        assertEquals(116.px.value, field.left.value, 1f)
        assertEquals(1688.px.value, (field.right - field.left).value, 1f)
        assertEquals(216.px.value, field.top.value, 1f)
    }

    /** The message starts `state-field` under content-top: y 240 + 136. */
    @Test
    fun theMessageSitsUnderTheField() {
        compose.setContent {
            CompositionLocalProvider(LocalTopNav provides nav) { TvMode { XtraTvTheme { SearchContent(SearchState.NoResults("zzz"), "zzz", null, {}, {}, {}, {}) } } }
        }
        compose.waitForIdle()
        assertEquals(376.px.value, compose.onNodeWithTag("state-message").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** The file: Channels label y 354, its row 392; Categories label 664, its row 708; Videos 36 under them, its row 12 under its label. */
    @Test
    fun theResultsSitWhereTheFileDrawsThem() {
        val both = SearchState.Results(
            SearchResults((0..2).map { ChannelResult("c$it", "C$it", null, null, 100 - it, null) }, listOf(Category("Chess", "Chess", null, 10)), videoList(1)),
            "x",
        )
        compose.setContent {
            CompositionLocalProvider(LocalTopNav provides nav) { TvMode { XtraTvTheme { SearchContent(both, "x", null, {}, {}, {}, {}) } } }
        }
        compose.waitForIdle()
        fun box(node: androidx.compose.ui.test.SemanticsNodeInteraction) = node.getUnclippedBoundsInRoot()
        // Robolectric's text metrics make a line a little taller than the role's 32 px, so what follows a label is
        // pinned to the label's own bottom; the label's top is the file's absolute value.
        val channels = box(compose.onNodeWithText("Channels"))
        assertEquals(354.px.value, channels.top.value, 1f)
        assertEquals(channels.bottom.value + 6.px.value, box(compose.onNodeWithTag("channel-c0")).top.value, 1f)
        val row = box(compose.onNodeWithTag("channel-c0"))
        val categories = box(compose.onNodeWithText("Categories"))
        assertEquals(row.bottom.value + 36.px.value, categories.top.value, 1f)
        assertEquals(categories.bottom.value + 12.px.value, box(compose.onNodeWithTag("category-Chess")).top.value, 1f)
        val videosLabel = box(compose.onNodeWithText("Videos"))
        assertEquals(box(compose.onNodeWithTag("category-Chess")).bottom.value + 36.px.value, videosLabel.top.value, 1f)
        assertEquals(videosLabel.bottom.value + 12.px.value, box(compose.onNodeWithTag("video-v0")).top.value, 1f)
    }

    private fun channelList(count: Int) = (0 until count).map { ChannelResult("c$it", "C$it", null, null, 100 - it, null) }
    private fun videoList(count: Int) = (0 until count).map { Video("v$it", "V$it", 3_600, null, 10, null, "c$it", "C$it") }
    private fun found(channels: Int = 0, videos: Int = 0, more: Set<SearchGroup> = emptySet()) =
        SearchState.Results(SearchResults(channelList(channels), emptyList(), videoList(videos), more), "lirik")

    private fun press(tag: String, key: Key) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.onNodeWithTag(tag).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun aGroupThatFitsHasNoShowAll() {
        show(found(channels = 5))
        (0..4).forEach { compose.onNodeWithTag("channel-c$it").assertExists() }
        compose.onNodeWithTag("all-Channels").assertDoesNotExist()
    }

    @Test
    fun aGroupThatContinuesHasShowAll() {
        show(found(videos = 3, more = setOf(SearchGroup.Videos)))
        (0..2).forEach { compose.onNodeWithTag("video-v$it").assertExists() }
        compose.onNodeWithTag("all-Videos").assertTextContains("Show all").assertTextContains("Videos")
    }

    /** More items than places: the row keeps its last place for Show all (the rule, then the page). */
    @Test
    fun aFullRowKeepsAPlaceForShowAll() {
        assertEquals(ShownItems((0..5).toList(), showAll = true), shown((0..9).toList(), places = 7, more = false))
        assertEquals(ShownItems((0..6).toList(), showAll = false), shown((0..6).toList(), places = 7, more = false))
        assertEquals(ShownItems((0..2).toList(), showAll = true), shown((0..3).toList(), places = 4, more = true))
        assertEquals(ShownItems((0..1).toList(), showAll = true), shown((0..1).toList(), places = 4, more = true))
        show(found(channels = 10))
        (0..5).forEach { compose.onNodeWithTag("channel-c$it").assertExists() }
        compose.onNodeWithTag("channel-c6").assertDoesNotExist()
        compose.onNodeWithTag("all-Channels").assertTextContains("Show all").assertTextContains("Channels")
    }

    @Test
    fun openingAResultRemembersTheSearch() {
        val remembered = mutableListOf<String>()
        val opened = mutableListOf<String>()
        show(onChannel = { opened += it }, onRemember = { remembered += it })
        press("channel-c2", Key.DirectionCenter)
        assertEquals(listOf("lirik"), remembered)
        assertEquals(listOf("c2"), opened)
    }

    @Test
    fun showAllRemembersTheSearchAndOpensTheGroup() {
        val remembered = mutableListOf<String>()
        val opened = mutableListOf<Pair<String, SearchGroup>>()
        show(found(channels = 10), onShowAll = { query, group -> opened += query to group }, onRemember = { remembered += it })
        press("all-Channels", Key.DirectionCenter)
        assertEquals(listOf("lirik"), remembered)
        assertEquals(listOf("lirik" to SearchGroup.Channels), opened)
    }

    @Test
    fun aVideoOpensItsPlayer() {
        val opened = mutableListOf<Video>()
        val remembered = mutableListOf<String>()
        show(found(videos = 3), onVideo = { opened += it }, onRemember = { remembered += it })
        press("video-v1", Key.DirectionCenter)
        assertEquals(listOf(videoList(3)[1]), opened)
        assertEquals(listOf("lirik"), remembered)
    }

    @Test
    fun backFromShowAllLandsOnIt() {
        show(found(channels = 10), lastOpened = "all-Channels", focusField = false)
        compose.onNodeWithTag("all-Channels").assertIsFocused()
    }

    @Test
    fun backFromAVideoLandsOnIt() {
        show(found(channels = 3, videos = 3), lastOpened = "video-v2", focusField = false)
        compose.onNodeWithTag("video-v2").assertIsFocused()
    }

    @Test
    fun rightReachesShowAll() {
        show(found(channels = 10))
        press("channel-c5", Key.DirectionRight)
        compose.onNodeWithTag("all-Channels").assertIsFocused()
    }

    /** With no channels and no categories, Down from the field goes to the first video. */
    @Test
    fun downFromTheFieldReachesTheFirstVideo() {
        show(found(videos = 3))
        compose.onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("video-v0").assertIsFocused()
    }

    private val recent = (1..8).map { "search $it" }

    /** The page as the screen drives it: [text] is the field's, a recent search or a clear changes what the page is shown. */
    private fun showRecent(initial: List<String>, typed: MutableList<String> = mutableListOf()) {
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            var searches by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(initial) }
            var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
            CompositionLocalProvider(LocalTopNav provides nav) {
                TvMode {
                    XtraTvTheme {
                        SearchContent(
                            SearchState.Idle, text, null, { typed += it; text = it }, {}, {}, {},
                            recent = searches, onClearRecent = { searches = emptyList() },
                        )
                    }
                }
            }
        }
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        compose.onNodeWithTag("search-field").requestFocus()
        compose.waitForIdle()
    }

    @Test
    fun anEmptyFieldShowsRecentSearches() {
        showRecent(recent)
        compose.onNodeWithText("Recent searches").assertExists()
        recent.forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("Clear recent searches").assertExists()
        // Newest first down the left column, then the right one.
        val left = compose.onNodeWithTag("recent-3").getUnclippedBoundsInRoot()
        val right = compose.onNodeWithTag("recent-4").getUnclippedBoundsInRoot()
        val first = compose.onNodeWithTag("recent-0").getUnclippedBoundsInRoot()
        assertEquals(first.left.value, left.left.value, 1f)
        assertEquals(first.top.value, right.top.value, 1f)
        assertEquals(true, right.left.value > left.right.value)
        assertEquals(true, left.top.value > first.top.value)
    }

    @Test
    fun aRecentSearchSearchesAgain() {
        val typed = mutableListOf<String>()
        showRecent(recent, typed)
        compose.onNodeWithTag("recent-1").requestFocus()
        compose.onNodeWithTag("recent-1").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals(listOf("search 2"), typed)
        compose.onNodeWithTag("search-field").assertTextEquals("search 2")
        compose.onNodeWithText("Recent searches").assertDoesNotExist()
    }

    @Test
    fun clearEmptiesThem() {
        showRecent(recent)
        compose.onNodeWithTag("clear-recent").requestFocus()
        compose.onNodeWithTag("clear-recent").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        compose.onNodeWithText("Recent searches").assertDoesNotExist()
        compose.onNodeWithText("search 1").assertDoesNotExist()
        compose.onNodeWithTag("search-field").assertIsFocused()
    }

    @Test
    fun noRecentSearchesShowsNothing() {
        showRecent(emptyList())
        compose.onNodeWithText("Recent searches").assertDoesNotExist()
        compose.onNodeWithText("Clear recent searches").assertDoesNotExist()
    }

    @Test
    fun downFromTheFieldReachesTheFirst() {
        showRecent(recent)
        compose.onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("recent-0").assertIsFocused()
    }

    @Test
    fun upFromATopRowGoesToTheField() {
        showRecent(recent)
        listOf("recent-0", "recent-4").forEach { tag ->
            compose.onNodeWithTag(tag).requestFocus()
            compose.onNodeWithTag(tag).performKeyInput { pressKey(Key.DirectionUp) }
            compose.onNodeWithTag("search-field").assertIsFocused()
        }
    }

    @Test
    fun upFromClearGoesToTheLastRowOfTheFirstColumn() {
        showRecent(recent)
        compose.onNodeWithTag("clear-recent").requestFocus()
        compose.onNodeWithTag("clear-recent").performKeyInput { pressKey(Key.DirectionUp) }
        compose.onNodeWithTag("recent-3").assertIsFocused()
    }

    @Test
    fun typingHidesTheRecentSearches() {
        showRecent(recent)
        compose.onNodeWithTag("search-field").performTextInput("a")
        compose.waitForIdle()
        compose.onNodeWithText("Recent searches").assertDoesNotExist()
    }
}
