package io.github.andrianleah.xtratv.feature.following

import org.junit.Assert.assertTrue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import io.github.andrianleah.xtratv.core.designsystem.px
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertHeightIsEqualTo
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

    /**
     * Pair 04: the shape's top at 228 (the file draws 227, 13 above content-top), and the title and body block's centre
     * 24 above the shape's centre (the file draws it ~22 above), not centred on it.
     */
    @Test
    fun thePopularHeaderStandsAgainstTheShapeAsTheFileDrawsIt() {
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(listOf(stream("big"))), null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        val shape = compose.onNodeWithTag("popular-shape").getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText("None of your followed channels is live").getUnclippedBoundsInRoot()
        val body = compose.onNodeWithText("Meanwhile, here is who is on now.").getUnclippedBoundsInRoot()
        assertEquals(228.px.value, shape.top.value, 0.51f)
        val shapeCentre = (shape.top.value + shape.bottom.value) / 2
        assertEquals(shapeCentre - 24.px.value, (title.top.value + body.bottom.value) / 2, 0.51f)
    }

    @Test
    fun withNothingToShowTheWayToSearchStays() {
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        compose.onNodeWithText("Search").assertIsFocused()
    }

    /** The empty and the unreachable states are the one message: its shape is 260. */
    @Test
    fun everyEmptyAndFailedStateIsTheStateMessage() {
        val state = androidx.compose.runtime.mutableStateOf<FollowingState>(FollowingState.NobodyLive(emptyList()))
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(state.value, null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        compose.runOnIdle { state.value = FollowingState.Unreachable(5) }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
    }

    /** The title is where every page puts it, with or without the count; the first row of cards starts at content-top. */
    @Test
    fun theTitleAndTheFirstRowSitOnTheScaffold() {
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.Live(listOf(stream("a"), stream("b"))), null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        val title = compose.onNodeWithText("Following").getUnclippedBoundsInRoot()
        assertEquals("title top", 84.px.value, title.top.value, 1f)
        assertEquals("title left", 116.px.value, title.left.value, 1f)
        assertEquals("first row", 240.px.value, compose.onNodeWithTag("card-a").getUnclippedBoundsInRoot().top.value, 1f)
    }

    @Test
    fun theTitleDoesNotMoveWhenTheCountAppears() {
        val state = androidx.compose.runtime.mutableStateOf<FollowingState>(FollowingState.Loading)
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(state.value, null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        val before = compose.onNodeWithText("Following").getUnclippedBoundsInRoot().top
        compose.runOnIdle { state.value = FollowingState.Live(listOf(stream("a"))) }
        compose.waitForIdle()
        assertEquals(before.value, compose.onNodeWithText("Following").getUnclippedBoundsInRoot().top.value, 0.5f)
    }

    /** The message starts `state-top` under content-top: y 240 + 8. */
    @Test
    fun theMessageSitsUnderContentTop() {
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.Unreachable(5), null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        assertEquals(248.px.value, compose.onNodeWithTag("state-message").getUnclippedBoundsInRoot().top.value, 1f)
    }
}
