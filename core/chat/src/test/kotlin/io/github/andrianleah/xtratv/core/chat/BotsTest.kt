package io.github.andrianleah.xtratv.core.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BotsTest {
    @Test
    fun knownBotsWhateverTheCase() {
        assertTrue(isKnownBot("Nightbot"))
        assertTrue(isKnownBot("streamelements"))
        assertFalse(isKnownBot("luna"))
    }
}
