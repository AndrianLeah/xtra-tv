package io.github.andrianleah.xtratv.core.navigation

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedEnumsTest {
    private enum class Letter { A, B }

    @Test
    fun aSavedNameGivesItsEntry() {
        assertEquals(Letter.B, SavedStateHandle(mapOf("letter" to "B")).enumOrNull<Letter>("letter"))
    }

    @Test
    fun anUnknownNameGivesNull() {
        assertNull(SavedStateHandle(mapOf("letter" to "Nope")).enumOrNull<Letter>("letter"))
    }

    @Test
    fun nothingSavedGivesNull() {
        assertNull(SavedStateHandle().enumOrNull<Letter>("letter"))
    }
}
