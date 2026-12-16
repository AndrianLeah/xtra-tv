package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The one dialog: 880 wide, radius 48, padding 56, a 56 px title, over the 85 % scrim. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class DialogCardTest {
    @get:Rule val compose = createComposeRule()

    private var displaySmall = androidx.compose.ui.text.TextStyle.Default
    private var container = Color.Unspecified
    private var scrim = Color.Unspecified

    private fun show() = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme {
            displaySmall = MaterialTheme.typography.displaySmall
            container = MaterialTheme.colorScheme.surfaceContainerLow
            scrim = MaterialTheme.colorScheme.scrim
            Box(Modifier.testTag("scrim").background(Color.White)) {
                DialogCard("Sign out?", body = { Text("Body") }, actions = { PillButton("OK", {}) })
            }
        }
    }

    @Test
    fun dialogMatchesTheOneRule() {
        show()
        compose.onNodeWithTag("dialog-card").assertWidthIsEqualTo(880.px)

        val card = compose.onNodeWithTag("dialog-card").getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText("Sign out?").getBoundsInRoot()
        assertEquals("padding left", 56.px, title.left - card.left)
        assertEquals("padding top", 56.px, title.top - card.top)

        val layout = compose.onNodeWithText("Sign out?").fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!.let {
            val out = mutableListOf<TextLayoutResult>()
            val _ = it(out)
            out.single().layoutInput.style
        }
        assertEquals(displaySmall.fontSize, layout.fontSize)
        assertEquals(56.pxSp, layout.fontSize)

        // The corner is cut at radius 48: outside the arc the card shows nothing of its own colour, inside it does.
        val image = compose.onNodeWithTag("dialog-card").captureToImage().toPixelMap()
        assertNotEquals(container, image[10, 10].compositeOver(Color.Black))
        assertEquals(container, image[24, 24].compositeOver(Color.Black))
    }

    @Test
    fun noActionsLeavesNoEmptyRowUnderTheBody() {
        compose.setContent { XtraTvTheme { DialogCard("Updating", body = { Text("Body", Modifier.testTag("body")) }) } }
        val card = compose.onNodeWithTag("dialog-card").getUnclippedBoundsInRoot()
        val body = compose.onNodeWithTag("body").getUnclippedBoundsInRoot()
        assertEquals("padding bottom", 56.px, card.bottom - body.bottom)
    }

    @Test
    fun theScrimIsTheOneScrim() {
        show()
        val image = compose.onNodeWithTag("scrim").captureToImage().toPixelMap()
        assertEquals(scrim.compositeOver(Color.White), image[2, 2].compositeOver(Color.White))
        assertEquals(0xD9 / 255f, scrim.alpha, 0.001f)
    }
}
