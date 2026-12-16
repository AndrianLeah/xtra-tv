package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusTonesTest {
    private fun assertClose(expected: Long, actual: Color, what: String) {
        val e = Color(expected).toArgb()
        val a = actual.toArgb()
        val channels = listOf(16, 8, 0).map { shift -> ((e shr shift) and 0xFF) to ((a shr shift) and 0xFF) }
        assertTrue("$what: expected %06X, got %06X".format(e and 0xFFFFFF, a and 0xFFFFFF), channels.all { (x, y) -> kotlin.math.abs(x - y) <= 1 })
    }

    @Test
    fun twitchPurpleMatchesMockup() {
        val tones = focusTones(Color(0xFF9146FF))

        assertClose(0xFF261A3A, tones.container, "container")
        assertClose(0xFFAD74FF, tones.shape, "shape")
        assertClose(0xFF1A0D2E, tones.onShape, "onShape")
        assertClose(0xFFF2E9FF, tones.text, "text")
    }

    /** The app's accent is its icon's violet beam (design/icon), not Twitch's purple. */
    @Test
    fun theAccentIsTheIconsViolet() {
        assertEquals(Color(0xFF7A3CFA), XtraTheme.palette.primaryKey)
        assertClose(0xFF9B6DFB, AccentTones.shape, "shape")
        assertClose(0xFFEC69C8, HighlightTones.shape, "highlight")
    }

    @Test
    fun brandColorFallsBackToTheAccent() {
        assertEquals(XtraTheme.palette.primaryKey, brandColor(null))
        assertEquals(XtraTheme.palette.primaryKey, brandColor("zz"))
        assertEquals(Color(0xFFFF90B3), brandColor("FF90B3"))
    }

    /** Twitch sends its own purple for a streamer who has chosen no colour. */
    @Test
    fun twitchsOwnPurpleCountsAsNoColour() {
        assertEquals(XtraTheme.palette.primaryKey, brandColor("9146FF"))
        assertEquals(XtraTheme.palette.primaryKey, brandColor("#9147ff"))
    }

    private fun contrast(a: Color, b: Color): Float {
        val hi = maxOf(a.luminance(), b.luminance())
        val lo = minOf(a.luminance(), b.luminance())
        return (hi + 0.05f) / (lo + 0.05f)
    }

    /** A brand that is nearly black must still leave a shape that shows on surface-container-low. */
    @Test
    fun nearBlackBrandKeepsAVisibleShape() {
        val shape = focusTones(Color(0xFF050505)).shape

        assertTrue("shape contrast ${contrast(shape, XtraColorScheme.surfaceContainerLow)}", contrast(shape, XtraColorScheme.surfaceContainerLow) >= 3f)
    }

    /** A brand that is nearly white must still leave readable text on the shape. */
    @Test
    fun nearWhiteBrandKeepsReadableText() {
        val tones = focusTones(Color(0xFFFAFAFA))

        assertTrue("onShape contrast ${contrast(tones.onShape, tones.shape)}", contrast(tones.onShape, tones.shape) >= 4.5f)
    }
}
