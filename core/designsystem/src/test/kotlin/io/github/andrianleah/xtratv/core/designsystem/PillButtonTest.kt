package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.captureToImage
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
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PillButtonTest {
    @get:Rule val compose = createComposeRule()
    private val focus = FocusRequester()

    private var labelLarge = androidx.compose.ui.text.TextStyle.Default
    private var secondaryContainer = Color.Unspecified
    private var onSecondaryContainer = Color.Unspecified
    private var inverseSurface = Color.Unspecified
    private var inverseOnSurface = Color.Unspecified

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme {
            val colors = MaterialTheme.colorScheme
            secondaryContainer = colors.secondaryContainer
            onSecondaryContainer = colors.onSecondaryContainer
            inverseSurface = colors.inverseSurface
            inverseOnSurface = colors.inverseOnSurface
            labelLarge = MaterialTheme.typography.labelLarge
            content()
        }
    }

    private fun labelStyle(text: String) =
        compose.onNodeWithText(text).fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!.let {
            val out = mutableListOf<TextLayoutResult>()
            val _ = it(out)
            out.single().layoutInput.style
        }

    private fun SemanticsNodeInteraction.restPixel(): Color {
        val image = captureToImage().toPixelMap()
        return image[image.height / 2 - 4, image.height / 2]
    }

    /** Mockup component "Button": Compact 48 (the live bar's Back to live), Regular 80, Large 104 (the page's main action). */
    @Test
    fun theThreeSizesMatchTheMockup() {
        show {
            Column {
                PillButton("Compact", {}, Modifier.testTag("compact"), size = PillButtonSize.Compact)
                PillButton("Regular", {}, Modifier.testTag("regular"))
                PillButton("Large", {}, Modifier.testTag("large"), icon = R.drawable.ic_play, size = PillButtonSize.Large)
                PillButton("Large without", {}, Modifier.testTag("largeBare"), size = PillButtonSize.Large)
            }
        }
        compose.onNodeWithTag("compact").assertHeightIsEqualTo(48.px)
        compose.onNodeWithTag("regular").assertHeightIsEqualTo(80.px)
        compose.onNodeWithTag("large").assertHeightIsEqualTo(104.px)
        for (label in listOf("Compact", "Regular", "Large")) {
            assertEquals(label, labelLarge.fontSize, labelStyle(label).fontSize)
        }
        assertEquals("labelLarge is 24 px", 12f, labelStyle("Large").fontSize.value, 0f)
    }

    /** A Large button with a label has the 30 px icon (`icon/medium`) and 16 px (`space.icon-label`) between it and the label. */
    @Test
    fun aLargeButtonWithALabelHasTheMediumIcon() {
        show {
            Column {
                PillButton("Watch", {}, Modifier.testTag("with"), icon = R.drawable.ic_play, size = PillButtonSize.Large)
                PillButton("Watch", {}, Modifier.testTag("without"), size = PillButtonSize.Large)
            }
        }
        val with = compose.onNodeWithTag("with").fetchSemanticsNode().size.width
        val without = compose.onNodeWithTag("without").fetchSemanticsNode().size.width
        assertEquals(30 + 16, with - without)
    }

    @Test
    fun atRestItIsTonalAndWithFocusItIsTheLightPill() {
        show {
            Column {
                PillButton("Rest", {}, Modifier.testTag("rest"))
                PillButton("Lit", {}, Modifier.testTag("lit").focusRequester(focus))
            }
        }
        assertEquals(secondaryContainer, compose.onNodeWithTag("rest").restPixel())
        assertEquals(onSecondaryContainer, labelStyle("Rest").color)
        compose.runOnIdle { focus.requestFocus() }
        compose.waitForIdle()
        assertEquals(inverseSurface, compose.onNodeWithTag("lit").restPixel())
        assertEquals(inverseOnSurface, labelStyle("Lit").color)
    }
}
