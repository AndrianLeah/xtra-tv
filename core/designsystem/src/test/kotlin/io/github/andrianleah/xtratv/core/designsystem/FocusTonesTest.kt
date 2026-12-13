package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.graphics.Color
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

    @Test
    fun brandColorFallsBackToPurple() {
        assertEquals(Color(0xFF9146FF), brandColor(null))
        assertEquals(Color(0xFF9146FF), brandColor("zz"))
        assertEquals(Color(0xFFFF90B3), brandColor("FF90B3"))
    }
}
