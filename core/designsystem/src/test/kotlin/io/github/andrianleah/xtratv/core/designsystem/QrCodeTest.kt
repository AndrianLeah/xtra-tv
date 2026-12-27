package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.xtratv.core.testing.scan
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** A code drawn as on a TV, read back as a phone does. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QrCodeTest {
    @get:Rule val compose = createComposeRule()
    private var text by mutableStateOf<String?>(null)
    private var shown = 0

    private fun show(size: Dp, compact: Boolean = false) = compose.setContent {
        XtraTvTheme { QrCode(text, size, Modifier.testTag("code"), compact) { shown++ } }
    }

    private fun picture() = compose.onNodeWithTag("code").captureToImage()

    /** Where the code begins, past the panel's round corner. */
    private fun PixelMap.firstDark(): Pair<Int, Int> {
        for (y in 24 until height) for (x in 24 until width / 2) if (this[x, y].luminance() < 0.5f) return x to y
        error("no code")
    }

    @Test
    fun aPhoneReadsTheOneOfSignIn() {
        text = "https://www.twitch.tv/activate?device-code=ABCDEFGH"
        show(XtraTheme.size.qrPanel)
        compose.waitUntil(5_000) { shown == 1 }
        assertEquals(text, scan(picture()))
    }

    /** The longest report there may be: 89 modules of 8 px, with four free on each side. */
    @Test
    fun aPhoneReadsTheLongestReportAndItsModulesAreEightPixels() {
        text = "https://andrianleah.github.io/xtra-tv/report/#" + List(1_609) { it * 7 % 10 }.joinToString("")
        show(XtraTheme.size.qrReport, compact = true)
        compose.waitUntil(5_000) { shown == 1 }
        val picture = picture()
        assertEquals(text, scan(picture))
        val map = picture.toPixelMap()
        val (left, top) = map.firstDark()
        assertEquals("four modules free", 32 to 32, left to top)
        assertEquals("the corner mark, seven modules wide", 7 * 8, (left until map.width).takeWhile { map[it, top].luminance() < 0.5f }.size)
    }

    @Test
    fun itSaysItIsShownOnceThereIsACodeAndOnlyThen() {
        show(XtraTheme.size.qrPanel)
        compose.waitForIdle()
        assertEquals(0, shown)
        compose.runOnIdle { text = "https://www.twitch.tv/activate" }
        compose.waitForIdle()
        compose.waitUntil(5_000) { shown == 1 }
        compose.waitForIdle()
        assertEquals(1, shown)
    }
}
