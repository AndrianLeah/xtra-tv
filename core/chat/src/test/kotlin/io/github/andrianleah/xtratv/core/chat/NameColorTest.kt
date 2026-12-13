package io.github.andrianleah.xtratv.core.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NameColorTest {
    private fun luminance(argb: Long): Double {
        fun lin(c: Long): Double = (c / 255.0).let { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }
        return 0.2126 * lin(argb shr 16 and 0xFF) + 0.7152 * lin(argb shr 8 and 0xFF) + 0.0722 * lin(argb and 0xFF)
    }

    @Test
    fun readableOnBlack() {
        assertTrue(luminance(readableNameColor("#0000FF", "u")) >= 0.2)
        assertEquals(0xFFFF4500L, readableNameColor("#FF4500", "u"))
        val fallback = readableNameColor(null, "luna")
        assertEquals(fallback, readableNameColor(null, "luna"))
        assertTrue(luminance(fallback) >= 0.2)
    }
}
