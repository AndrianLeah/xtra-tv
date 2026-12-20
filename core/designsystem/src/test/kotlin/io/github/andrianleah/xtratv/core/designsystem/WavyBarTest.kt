package io.github.andrianleah.xtratv.core.designsystem

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Rule 2: what plays is a wave, what is paused a straight line. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class WavyBarTest {
    @get:Rule val compose = createComposeRule()

    private fun draw(moving: Boolean, fraction: Float = 0.5f, thumb: Boolean = false, focused: Boolean = false): Bitmap {
        compose.mainClock.autoAdvance = false
        compose.setContent { XtraTvTheme { Box(Modifier.background(Color.Black).padding(20.px)) { WavyBar({ fraction }, moving, Modifier.size(1000.px, 64.px), thumb = thumb, focused = focused) } } }
        compose.mainClock.advanceTimeBy(2_000)
        return compose.onRoot().captureToImage().asAndroidBitmap()
    }

    /** How many px high the accent goes between [from] and [to]. */
    private fun Bitmap.high(from: Int, to: Int): Int {
        val rows = (0 until 72).filter { y -> (from until to step 3).any { x -> getPixel(x, y).let { android.graphics.Color.blue(it) > 150 && android.graphics.Color.green(it) < 140 } } }
        return if (rows.isEmpty()) 0 else rows.last() - rows.first() + 1
    }

    @Test
    fun playingIsAWave() {
        val high = draw(moving = true).high(60, 480)
        assertTrue("$high px high: a wave, but a low one", high in 16..22)
    }

    @Test
    fun pausedIsALine() = assertTrue(draw(moving = false).high(60, 480) in 4..10)

    @Test
    fun whatIsLeftIsNotInTheAccent() = assertEquals(0, draw(moving = true).high(580, 1010))

    /** What tests of the screens read of the shape ([Waving]) is what is drawn: a wave while moving, a line otherwise. */
    @Test
    fun theShapeIsReadable() {
        var moving by mutableStateOf(true)
        compose.setContent { XtraTvTheme { WavyBar({ 0.5f }, moving, Modifier.size(1000.px, 64.px)) } }
        fun waving() = compose.onNode(SemanticsMatcher.keyIsDefined(Waving)).fetchSemanticsNode().config[Waving]
        assertTrue(waving())
        moving = false
        compose.waitForIdle()
        assertFalse(waving())
    }

    /** In the player the wave stands still: moving, it took the Shield from 39 % to 91 % of a core (2026-12-15), and the eye from the video. */
    @Test
    fun theWaveStandsStill() {
        val before = draw(moving = true)
        compose.mainClock.advanceTimeBy(700)
        val after = compose.onRoot().captureToImage().asAndroidBitmap()
        assertTrue("the same picture", before.sameAs(after))
    }

    /** The thumb is 10 × 48 px, in the colour of `on-primary-container`, with or without focus (the focus makes the stroke thicker, not the thumb). */
    @Test
    fun theThumbIsTenByFortyEight() {
        val bitmap = draw(moving = false, thumb = true)
        // Edges are anti-aliased: a pixel is the thumb's when it is close to it (an edge pixel is only partly covered).
        fun Int.isThumb() = maxOf(abs(android.graphics.Color.red(this) - 0xEF), abs(android.graphics.Color.green(this) - 0xE8), abs(android.graphics.Color.blue(this) - 0xFE)) < 64
        val middle = bitmap.height / 2
        val across = (0 until bitmap.width).filter { bitmap.getPixel(it, middle).isThumb() }
        val x = across.first() + 5
        val along = (0 until bitmap.height).filter { bitmap.getPixel(x, it).isThumb() }
        assertEquals("wide", 10, across.last() - across.first() + 1)
        assertEquals("high", 48, along.last() - along.first() + 1)
    }

    /** Focused, the thumb grows from 10 × 48 to 14 × 56 (the stroke thickens too), so the focus shows on the thumb as well. */
    @Test
    fun theFocusedThumbIsFourteenByFiftySix() {
        val bitmap = draw(moving = false, thumb = true, focused = true)
        fun Int.isThumb() = maxOf(abs(android.graphics.Color.red(this) - 0xEF), abs(android.graphics.Color.green(this) - 0xE8), abs(android.graphics.Color.blue(this) - 0xFE)) < 64
        val middle = bitmap.height / 2
        val across = (0 until bitmap.width).filter { bitmap.getPixel(it, middle).isThumb() }
        val x = across.first() + 7
        val along = (0 until bitmap.height).filter { bitmap.getPixel(x, it).isThumb() }
        assertEquals("wide", 14, across.last() - across.first() + 1)
        assertEquals("high", 56, along.last() - along.first() + 1)
    }
}
