package io.github.andrianleah.xtratv.feature.search

import io.github.andrianleah.xtratv.core.designsystem.px
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.LiveStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class CategoryScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun stream(login: String) = LiveStream(login, login, login, null, "title", "Minecraft", 10, null, null)

    /** Back from a stream lands on the card you opened, as on Following, not on the first one. */
    @Test
    fun comingBackFocusesTheStreamYouOpened() {
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    CategoryContent("Minecraft", CategoryState.Live(listOf(stream("a"), stream("b"), stream("c"))), lastOpened = "c", onOpen = { _, _ -> }, onRetry = {})
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("card-c").assertIsFocused()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun openingGivesTheCategoryList() {
        var opened: Pair<String, List<String>>? = null
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    CategoryContent(
                        "Minecraft", CategoryState.Live(listOf(stream("a"), stream("b"), stream("c"))), lastOpened = "c",
                        onOpen = { stream, list -> opened = stream.login to list.map { it.login } }, onRetry = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("card-c").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals("c" to listOf("a", "b", "c"), opened)
    }

    /** The empty and the unreachable states are the one message: its shape is 260. */
    @Test
    fun everyEmptyAndFailedStateIsTheStateMessage() {
        val state = androidx.compose.runtime.mutableStateOf<CategoryState>(CategoryState.NobodyLive)
        compose.setContent { TvMode { XtraTvTheme { CategoryContent("Minecraft", state.value, null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        compose.runOnIdle { state.value = CategoryState.Unreachable }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
    }

    /** The message sits `state-top` under content-top: y 240 + 8, with no tabs above it. */
    @Test
    fun theMessageSitsUnderTheContentTop() {
        compose.setContent { TvMode { XtraTvTheme { CategoryContent("Minecraft", CategoryState.NobodyLive, null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        assertEquals(248.px.value, compose.onNodeWithTag("state-message").getUnclippedBoundsInRoot().top.value, 1f)
    }
}
