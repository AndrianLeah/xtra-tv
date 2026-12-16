package io.github.andrianleah.xtratv.feature.signin

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class WhoGlowTest {
    @get:Rule val compose = createComposeRule()

    /** Pair 26: the focused tile glows all around, like the focused cards, not under it only: 8 px above its edge the page is lit about as much as 8 px below it. */
    @Test
    fun theFocusedTileGlowsAllAround() {
        val people = listOf(Person("a", "1", "andrian", "Andrian", null), Person("b", "2", "mia", "Mia", null))
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { WhoContent(people, "a", canAdd = false, onChoose = {}, onAdd = {}) }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        val tile = compose.onNodeWithTag("person-a").getUnclippedBoundsInRoot()
        val image = compose.onRoot().captureToImage().toPixelMap()
        // Density 2: dp * 2 are the pixels. 8 px above the middle of the tile's top edge.
        val x = ((tile.left.value + tile.right.value) / 2 * 2).toInt()
        val y = (tile.top.value * 2).toInt() - 8
        val above = image[x, y]
        val below = image[x, (tile.bottom.value * 2).toInt() + 8]
        fun light(c: androidx.compose.ui.graphics.Color) = c.red + c.green + c.blue
        assertTrue("lit above the tile as it is below: $above vs $below", light(above) > 0.02f && light(above) >= 0.6f * light(below))
    }
}
