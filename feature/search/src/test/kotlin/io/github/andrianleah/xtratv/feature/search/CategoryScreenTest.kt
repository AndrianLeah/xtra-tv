package io.github.andrianleah.xtratv.feature.search

import androidx.compose.ui.test.assertIsFocused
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
                    CategoryContent("Minecraft", CategoryState.Live(listOf(stream("a"), stream("b"), stream("c"))), lastOpened = "c", onOpen = {}, onRetry = {})
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("card-c").assertIsFocused()
    }
}
