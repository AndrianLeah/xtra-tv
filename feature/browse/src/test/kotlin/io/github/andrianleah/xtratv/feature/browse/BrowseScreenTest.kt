package io.github.andrianleah.xtratv.feature.browse

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import io.github.andrianleah.xtratv.core.designsystem.px
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class BrowseScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun stream(login: String) = LiveStream(login, login, login, null, "title", "Chess", 10, null, null)
    private fun category(name: String) = Category(name, name, null, 1_000)

    private fun show(
        state: BrowseState,
        onTab: (BrowseTab) -> Unit = {},
        onRetry: () -> Unit = {},
        onStream: (LiveStream, List<LiveStream>) -> Unit = { _, _ -> },
    ) = compose.setContent {
        TvMode {
            XtraTvTheme {
                BrowseContent(state, lastStream = null, lastCategory = null, onTab = onTab, onStream = onStream, onCategory = {}, onRetry = onRetry)
            }
        }
    }

    @Test
    fun openingALiveStreamGivesTheList() {
        var opened: Pair<String, List<String>>? = null
        show(
            BrowseState(BrowseTab.Live, TabState.Ready(listOf(stream("a"), stream("b"))), TabState.Loading),
            onStream = { stream, list -> opened = stream.login to list.map { it.login } },
        )
        compose.waitForIdle()
        compose.onNodeWithTag("card-a").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals("a" to listOf("a", "b"), opened)
    }

    @Test
    fun liveTabFocusesTheFirstCard() {
        show(BrowseState(BrowseTab.Live, TabState.Ready(listOf(stream("a"), stream("b"))), TabState.Loading))
        compose.waitForIdle()
        compose.onNodeWithTag("card-a").assertIsFocused()
    }

    @Test
    fun categoriesTabShowsTheGrid() {
        show(BrowseState(BrowseTab.Categories, TabState.Ready(listOf(stream("a"))), TabState.Ready(listOf(category("Chess"), category("Art")))))
        compose.waitForIdle()
        compose.onNodeWithTag("category-Chess").assertIsFocused()
        compose.onNodeWithTag("category-Art").assertExists()
        compose.onNodeWithTag("card-a").assertDoesNotExist()
    }

    /** Up from the grid lands on the tab in use, not on whichever chip is nearest (seen on the emulator). */
    @Test
    fun upFromTheGridLandsOnTheSelectedTab() {
        show(BrowseState(BrowseTab.Live, TabState.Ready(listOf(stream("a"), stream("b"), stream("c"), stream("d"))), TabState.Loading))
        compose.waitForIdle()
        // The first card sits under both chips and Categories is nearer to its middle: Up must still land on Live, the tab in use.
        compose.onNodeWithTag("card-a").assertIsFocused().performKeyInput { pressKey(Key.DirectionUp) }
        compose.waitForIdle()
        compose.onNodeWithTag("tab-1").assertIsNotFocused()
        compose.onNodeWithTag("tab-0").assertIsFocused()
    }

    @Test
    fun tabsSwitchWithOk() {
        var picked: BrowseTab? = null
        show(BrowseState(BrowseTab.Live, TabState.Ready(listOf(stream("a"))), TabState.Loading), onTab = { picked = it })
        compose.onNodeWithText("Categories").performClick()
        assertEquals(BrowseTab.Categories, picked)
    }

    @Test
    fun cannotReachTwitchOffersRetry() {
        var retried = false
        show(BrowseState(BrowseTab.Live, TabState.Unreachable, TabState.Loading), onRetry = { retried = true })
        compose.waitForIdle()
        compose.onNodeWithText("Try again").assertIsFocused().performClick()
        assertTrue(retried)
    }

    /** The empty and the unreachable states are the one message: its shape is 260. */
    @Test
    fun everyEmptyAndFailedStateIsTheStateMessage() {
        val state = androidx.compose.runtime.mutableStateOf(BrowseState(BrowseTab.Live, TabState.Empty, TabState.Loading))
        compose.setContent {
            TvMode { XtraTvTheme { BrowseContent(state.value, lastStream = null, lastCategory = null, onTab = {}, onStream = { _, _ -> }, onCategory = {}, onRetry = {}) } }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        compose.runOnIdle { state.value = BrowseState(BrowseTab.Live, TabState.Unreachable, TabState.Loading) }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
    }

    /** The tabs sit 24 px under the title (y 184; the file draws 186) and the first row of cards at y 300, as the design file draws them. */
    @Test
    fun tabsAndGridSitWhereTheDesignFileDrawsThem() {
        show(BrowseState(BrowseTab.Live, TabState.Ready(listOf(stream("a"), stream("b"))), TabState.Loading))
        compose.waitForIdle()
        assertEquals(184.px.value, compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot().top.value, 1f)
        assertEquals(116.px.value, compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot().left.value, 1f)
        assertEquals(300.px.value, compose.onNodeWithTag("card-a").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** The message starts `state-tabs` under content-top: y 240 + 40. */
    @Test
    fun theMessageSitsUnderTheTabs() {
        show(BrowseState(BrowseTab.Live, TabState.Empty, TabState.Loading))
        compose.waitForIdle()
        assertEquals(280.px.value, compose.onNodeWithTag("state-message").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** Pair 06/07/08: the tab group's pill top at the file's 186: 24 under the title (the file draws 25). */
    @Test
    fun theTabsStandUnderTheTitleAsTheFileDrawsThem() {
        show(BrowseState(BrowseTab.Live, TabState.Ready(listOf(stream("a"))), TabState.Loading))
        compose.waitForIdle()
        val title = compose.onNodeWithText("Browse").getUnclippedBoundsInRoot()
        val tab = compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot()
        assertEquals(24.px.value, (tab.top - title.bottom).value, 0.01f)
    }
}
