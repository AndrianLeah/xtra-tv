package io.github.andrianleah.xtratv.feature.search

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.ChannelResult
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
    )
    private val nav = TopNav(
        listOf(TopNavItem(FollowingRoute, R.string.search_title, DesignR.drawable.ic_following, 0), TopNavItem(SearchRoute, R.string.search_title, DesignR.drawable.ic_search, 1)),
    ) {}

    private fun show(lastOpened: String? = null, focusField: Boolean = true) {
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            CompositionLocalProvider(LocalTopNav provides nav) {
                TvMode { XtraTvTheme { SearchContent(results, "lirik", lastOpened, {}, {}, {}, {}) } }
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
}
