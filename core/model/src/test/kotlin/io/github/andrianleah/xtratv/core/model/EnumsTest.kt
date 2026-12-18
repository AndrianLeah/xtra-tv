package io.github.andrianleah.xtratv.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EnumsTest {
    private enum class Letter { A, B }

    @Test
    fun aNameGivesItsEntry() {
        assertEquals(Letter.B, enumOrNull<Letter>("B"))
    }

    @Test
    fun noNameOrAnUnknownOneGivesNull() {
        assertNull(enumOrNull<Letter>(null))
        assertNull(enumOrNull<Letter>("Nope"))
        assertNull(enumOrNull<Letter>("b"))
    }
}
