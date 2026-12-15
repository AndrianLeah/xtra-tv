package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Rule 4: the button with focus widens and the others give it room, so the group stays where it is. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ButtonGroupTest {
    @get:Rule val compose = createComposeRule()
    private val first = FocusRequester()
    private var pressed = ""

    private fun show() = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme {
            ButtonGroup(
                listOf(
                    GroupButton(R.drawable.ic_chat, "Chat", "Chat", Modifier.focusRequester(first).testTag("a")) { pressed = "a" },
                    GroupButton(R.drawable.ic_quality, "1080p60", "Quality", Modifier.testTag("b")) { pressed = "b" },
                    GroupButton(R.drawable.ic_info, null, "Info", Modifier.testTag("c")) { pressed = "c" },
                ),
                Modifier.testTag("group"),
            )
        }
    }

    private fun width(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().size.width

    @Test
    fun theOneWithFocusIsWiderAndTheGroupKeepsItsWidth() {
        show()
        val before = listOf("group", "a", "b").map(::width)
        compose.runOnIdle { first.requestFocus() }
        compose.waitForIdle()
        compose.onNodeWithTag("a").assertIsFocused()
        val after = listOf("group", "a", "b").map(::width)
        assertTrue("$before → $after", after[1] > before[1] && after[2] < before[2])
        assertEquals("the group", before[0].toFloat(), after[0].toFloat(), 3f)
    }

    @Test
    fun itsButtonsAnswer() {
        show()
        compose.onNodeWithText("1080p60").performClick()
        assertEquals("b", pressed)
    }
}
