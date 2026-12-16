package io.github.andrianleah.xtratv.feature.player

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Frame 49: the focused neighbour has the cards' glow around its container; the other one has none. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class NeighbourGlowTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun theFocusedNeighbourGlowsAndTheOtherDoesNot() {
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { Ended("Luna is offline", "The stream has ended.", {}, ZapArrowsState(ZapEntry("anna", "Anna", null), ZapEntry("zoe", "Zoe", null)), login = "luna") }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        val image = compose.onRoot().captureToImage().toPixelMap()
        fun above(description: String): Color {
            val bounds = compose.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot
            return image[((bounds.left + bounds.right) / 2).toInt(), bounds.top.toInt() - 8]
        }
        fun light(c: Color) = c.red + c.green + c.blue
        val focused = above("Next stream: Zoe")
        val rest = above("Previous stream: Anna")
        assertTrue("the focused one is lit above its edge: $focused vs $rest", light(focused) > light(rest) + 0.02f)
    }
}
