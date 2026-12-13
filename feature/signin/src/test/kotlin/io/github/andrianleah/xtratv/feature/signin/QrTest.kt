package io.github.andrianleah.xtratv.feature.signin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrTest {
    @Test
    fun encodesVerificationUri() {
        val matrix = qrMatrix("https://www.twitch.tv/activate?device-code=ABCD", 348)

        assertEquals(348, matrix.width)
        assertEquals(348, matrix.height)
        assertTrue("some modules are dark", (0 until 348).any { matrix[it, it] })
    }
}
