package io.github.andrianleah.xtratv.feature.following

import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.FollowedLiveSource
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import org.junit.Assert.assertEquals
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.LiveStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class FollowingScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun stream(login: String) = LiveStream(login, login, login, null, "title", "cat", 10, null, null)

    @Test
    fun focusStartsOnFirstCard() {
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            XtraTvTheme {
                FollowingContent(
                    state = FollowingState.Live(listOf(stream("a"), stream("b"), stream("c"))),
                    lastOpened = null,
                    onOpen = { _, _ -> },
                    onRetry = {},
                )
            }
        }
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        compose.waitForIdle()

        compose.onNodeWithTag("card-a").assertIsFocused()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun openingGivesTheWholeList() {
        var opened: Pair<String, List<String>>? = null
        val streams = listOf(stream("a"), stream("b"), stream("c"))
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    FollowingContent(
                        state = FollowingState.Live(streams),
                        lastOpened = "b",
                        onOpen = { stream, list -> opened = stream.login to list.map { it.login } },
                        onRetry = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("card-b").assertIsFocused()

        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()

        assertEquals("b" to listOf("a", "b", "c"), opened)
    }

    @Test
    fun theWatchedStreamHasTheFocusOnReturn() {
        val tokens = object : TokenStore {
            override suspend fun current(): AuthToken? = null
            override suspend fun refreshed(): AuthToken? = null
            override suspend fun save(token: AuthToken) = Unit
            override suspend fun clear() = Unit
            override fun signedIn() = true
        }
        // Opened "a" from the list, then zapped to "c" in the player: the list focuses "c" on return.
        val viewModel = FollowingViewModel(
            FollowedLiveSource { listOf(stream("a"), stream("b"), stream("c")) },
            { emptyList() },
            tokens,
            SavedStateHandle(),
        ).also { it.opened("a") }
        compose.setContent {
            TvMode { XtraTvTheme { FollowingScreen(onOpen = { _, _ -> }, onSignedOut = {}, lastWatched = "c", viewModel = viewModel) } }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("card-c").assertIsFocused()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun withNobodyLiveThePopularOnesCanBeOpened() {
        var opened: Pair<String, List<String>>? = null
        compose.setContent {
            TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(listOf(stream("big"), stream("huge"))), null, { s, list -> opened = s.login to list.map { it.login } }, {}) } }
        }
        compose.waitForIdle()
        compose.onNodeWithText("None of your followed channels is live").assertIsDisplayed()
        compose.onNodeWithText("Popular right now").assertIsDisplayed()
        compose.onNodeWithTag("card-big").assertIsFocused()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals("the arrows go through them", "big" to listOf("big", "huge"), opened)
    }

    @Test
    fun withNothingToShowTheWayToSearchStays() {
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        compose.onNodeWithText("Search").assertIsFocused()
    }
}
