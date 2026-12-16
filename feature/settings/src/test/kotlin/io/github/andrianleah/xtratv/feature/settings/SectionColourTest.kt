package io.github.andrianleah.xtratv.feature.settings

import androidx.compose.ui.graphics.Color
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Each section has the colour the design file gives it (Settings — section focused), not the one of its place in the list. */
class SectionColourTest {
    private val people = XtraTheme.colors.people
    private val primary = Color(0xFF123456)

    /** Language is third in the list (Chat, Account, Language, About) but is people/0 in the file, not people/2. */
    @Test
    fun sectionColourIsTheSections() {
        assertEquals(people[0], sectionColour("language", primary, people))
        assertNotEquals(people[2], sectionColour("language", primary, people))
    }

    @Test
    fun theOthersAreTheFiles() {
        assertEquals(primary, sectionColour("chat", primary, people))
        assertEquals(people[1], sectionColour("account", primary, people))
        assertEquals(people[3], sectionColour("about", primary, people))
    }

    @Test
    fun aSectionTheFileDoesNotKnowTakesTheAccent() = assertEquals(primary, sectionColour("something-new", primary, people))
}
