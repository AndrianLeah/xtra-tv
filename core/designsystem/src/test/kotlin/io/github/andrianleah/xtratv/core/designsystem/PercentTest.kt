package io.github.andrianleah.xtratv.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** A percentage as the language writes it. */
class PercentTest {
    private fun at(tag: String) = formatPercent(62, Locale.forLanguageTag(tag)).replace(Regex("[\\u00A0\\u202F]"), " ")

    @Test
    fun theSignGoesWhereTheLanguagePutsIt() {
        assertEquals("62%", at("en"))
        assertEquals("%62", at("tr"))
        assertEquals("62 %", at("fr"))
    }
}
