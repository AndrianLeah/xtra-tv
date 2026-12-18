package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.focusable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The one message for every empty, failed and waiting state: a 260 shape, a 64 px title, a body, an action. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class StateMessageTest {
    @get:Rule val compose = createComposeRule()

    private var displayMedium = androidx.compose.ui.text.TextStyle.Default

    private fun show() = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme {
            displayMedium = MaterialTheme.typography.displayMedium
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                StateMessage(
                    title = "Nobody you follow is live",
                    body = "Come back later.",
                    content = { Text("icon") },
                    action = { PillButton("Browse", {}) },
                )
            }
        }
    }

    @Test
    fun messageShapeIs260() {
        show()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        compose.onNodeWithText("icon").assertExists()
    }

    @Test
    fun titleAndTheGapsFollowTheDocs() {
        show()
        val shape = compose.onNodeWithTag("state-message").getBoundsInRoot()
        val title = compose.onNodeWithText("Nobody you follow is live").getBoundsInRoot()
        val body = compose.onNodeWithText("Come back later.").getBoundsInRoot()
        val action = compose.onNodeWithText("Browse").getBoundsInRoot()
        assertEquals("shape to title", 48.px, title.top - shape.bottom)
        assertEquals("title to body", 16.px, body.top - title.bottom)
        assertEquals("body to action", 48.px, action.top - body.bottom)

        val style = compose.onNodeWithText("Nobody you follow is live").fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!.let {
            val out = mutableListOf<TextLayoutResult>()
            val _ = it(out)
            out.single().layoutInput.style
        }
        assertEquals(displayMedium.fontSize, style.fontSize)
        assertEquals(64.pxSp, style.fontSize)
    }

    private var takeFocus by mutableStateOf(true)

    private fun showFocused(action: String? = "Retry", fallback: Boolean = false, takeFocus: Boolean = true) {
        this.takeFocus = takeFocus
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                val fallbackFocus = remember { FocusRequester() }
                Box(Modifier.fillMaxSize()) {
                    // What a screen starts with the focus on: the fallback must take it from here, not just have it.
                    Box(Modifier.testTag("start").focusable())
                    Box(Modifier.testTag("fallback").focusRequester(fallbackFocus).focusable())
                    FocusedMessage(
                        title = "Nothing here", icon = R.drawable.ic_info, top = 0.px, action = action, onAction = {},
                        takeFocus = this@StateMessageTest.takeFocus, fallbackFocus = if (fallback) fallbackFocus else null,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun focusedMessageFocusesItsAction() {
        showFocused()
        compose.onNodeWithText("Retry").assertIsFocused()
    }

    @Test
    fun focusedMessageWithoutActionFocusesTheFallback() {
        showFocused(action = null, fallback = true)
        compose.onNodeWithTag("fallback").assertIsFocused()
    }

    @Test
    fun focusedMessageTakesNoFocusWhileTakeFocusIsFalse() {
        showFocused(fallback = true, takeFocus = false)
        compose.onNodeWithText("Retry").assertIsNotFocused()
        compose.onNodeWithTag("fallback").assertIsNotFocused()
    }

    @Test
    fun focusedMessageTakesTheFocusWhenTakeFocusTurnsTrue() {
        showFocused(takeFocus = false)
        compose.runOnIdle { takeFocus = true }
        compose.waitForIdle()
        compose.onNodeWithText("Retry").assertIsFocused()
    }

    @Test
    fun focusedMessageWithNeitherActionNorFallbackFocusesNothing() {
        showFocused(action = null)
        compose.onNodeWithTag("fallback").assertIsNotFocused()
        compose.onNodeWithText("Nothing here").assertExists()
    }
}
