package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
@GraphicsMode(GraphicsMode.Mode.NATIVE) // The real pixels.
class XtraMarkTest {
    @get:Rule
    val compose = createComposeRule()

    /** Their light comes from outside: a beam that starts or ends inside the tile looks like a propeller. */
    @Test
    fun theBeamsCrossTheTileFromEdgeToEdge() {
        compose.setContent { XtraMark(100.dp, Modifier.testTag("mark")) }
        val pixels = compose.onNodeWithTag("mark").captureToImage().toPixelMap()
        fun at(x: Float, y: Float) = pixels[(x * (pixels.width - 1)).toInt(), (y * (pixels.height - 1)).toInt()]
        val tile = at(0.6f, 0.02f)
        assertNotEquals("the tile shows on a black screen", Color.Black, tile)
        assertEquals("between the beams", tile, at(0.2f, 0.95f))
        for ((edge, beam) in mapOf("top" to at(0.27f, 0.01f), "right" to at(0.98f, 0.2f), "bottom" to at(0.65f, 0.99f), "left" to at(0.01f, 0.62f))) {
            assertNotEquals("no light at the $edge edge", tile, beam)
        }
    }
}
