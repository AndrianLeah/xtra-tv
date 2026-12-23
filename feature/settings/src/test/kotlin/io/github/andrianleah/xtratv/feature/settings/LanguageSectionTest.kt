package io.github.andrianleah.xtratv.feature.settings

import io.github.andrianleah.xtratv.core.settings.AppLanguage
import io.github.andrianleah.xtratv.core.settings.LanguageSettings
import io.github.andrianleah.xtratv.core.settings.SectionShape
import io.github.andrianleah.xtratv.core.settings.SettingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LanguageSectionTest {
    @Suppress("UNCHECKED_CAST")
    private fun options(device: String) = languageSection { Locale.forLanguageTag(device) }.items.single() as SettingItem.Options<AppLanguage>

    /** The colour and the shape the design file gives this section (Settings — section focused). */
    @Test
    fun theSectionHasItsOwnColourAndShape() {
        val section = languageSection { Locale.ENGLISH }
        assertEquals(0 to SectionShape.Sunny, section.colour to section.shape)
    }

    @Test
    fun theDevicesLanguageFirstThenEachInItsOwnName() {
        val options = options("de-DE")
        assertEquals(LanguageSettings.language, options.setting)
        assertEquals(AppLanguage.Device, options.setting.options.first())
        assertEquals(16, options.setting.options.size)
    }

    @Test
    fun theDevicesRowSaysWhichItIs() {
        assertEquals(AppLanguage.German.label, options("de-DE").detail(AppLanguage.Device))
        assertEquals("not one of ours: English", AppLanguage.English.label, options("sv-SE").detail(AppLanguage.Device))
        assertNull(options("de-DE").detail(AppLanguage.Italian))
    }

    /** Between Account (10) and About (90). */
    @Test
    fun itsPlace() = assertTrue(languageSection { Locale.ENGLISH }.order in 11..89)
}
