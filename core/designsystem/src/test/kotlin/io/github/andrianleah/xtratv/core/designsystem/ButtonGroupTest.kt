package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.text.TextLayoutResult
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

    /** A member at rest is Regular (80 px) in `secondary-container`, its label in `on-secondary-container` (the old ChipText). */
    @Test
    fun aMemberAtRestHasTheButtonsSizeAndColours() {
        var rest = Color.Unspecified
        var onRest = Color.Unspecified
        var light = Color.Unspecified
        compose.setContent {
            XtraTvTheme {
                rest = MaterialTheme.colorScheme.secondaryContainer
                onRest = MaterialTheme.colorScheme.onSecondaryContainer
                light = MaterialTheme.colorScheme.inverseSurface
                ButtonGroup(listOf(GroupButton(R.drawable.ic_quality, "1080p60", "Quality", Modifier.testTag("b")) {}))
            }
        }
        compose.onNodeWithTag("b").assertHeightIsEqualTo(80.px)
        val image = compose.onNodeWithTag("b").captureToImage().toPixelMap()
        assertEquals(rest, image[20, image.height / 2])
        val out = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("1080p60").fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!(out)
        assertEquals(onRest, out.single().layoutInput.style.color)
        assertEquals(12f, out.single().layoutInput.style.fontSize.value, 0f)
    }

    /** "Ukryj czat", "1080p60" and the info button side by side, with and without focus, never overlap. */
    @Test
    fun aLongPolishLabelDoesNotOverlap() {
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                ButtonGroup(
                    listOf(
                        GroupButton(R.drawable.ic_chat, "Ukryj czat", "Chat", Modifier.focusRequester(first).testTag("a")) {},
                        GroupButton(R.drawable.ic_quality, "1080p60", "Quality", Modifier.testTag("b")) {},
                        GroupButton(R.drawable.ic_info, null, "Info", Modifier.testTag("c")) {},
                    ),
                )
            }
        }
        fun assertApart() {
            val bounds = listOf("a", "b", "c").map { compose.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot }
            bounds.zipWithNext().forEach { (left, right) -> assertTrue("$left vs $right", left.right <= right.left) }
        }
        assertApart()
        compose.runOnIdle { first.requestFocus() }
        compose.waitForIdle()
        assertApart()
    }

    @Test
    fun itsButtonsAnswer() {
        show()
        compose.onNodeWithText("1080p60").performClick()
        assertEquals("b", pressed)
    }
}
