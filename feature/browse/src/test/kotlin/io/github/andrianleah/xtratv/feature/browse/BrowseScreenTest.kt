package io.github.andrianleah.xtratv.feature.browse

import androidx.compose.ui.test.assertIsFocused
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class BrowseScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun stream(login: String) = LiveStream(login, login, login, null, "title", "Chess", 10, null, null)
    private fun category(name: String) = Category(name, name, null, 1_000)

    private fun show(state: BrowseState, onTab: (BrowseTab) -> Unit = {}, onRetry: () -> Unit = {}) = compose.setContent {
        TvMode {
            XtraTvTheme {
                BrowseContent(state, lastStream = null, lastCategory = null, onTab = onTab, onStream = {}, onCategory = {}, onRetry = onRetry)
            }
        }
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
}
