package io.github.andrianleah.xtratv.core.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLanguageTest {
    private fun device(tag: String) = deviceLanguage(Locale.forLanguageTag(tag))

    @Test
    fun theDevicesLanguageWhenSupported() {
        assertEquals(AppLanguage.Italian, device("it-IT"))
        assertEquals(AppLanguage.Spanish, device("es-MX"))
        assertEquals(AppLanguage.PortugueseBrazil, device("pt-PT"))
        assertEquals(AppLanguage.Ukrainian, device("uk-UA"))
    }

    @Test
    fun englishWhenNot() {
        assertEquals(AppLanguage.English, device("sv-SE"))
        assertEquals(AppLanguage.English, device("ar-EG"))
        assertEquals(AppLanguage.English, device("und"))
    }

    @Test
    fun chineseByScriptOrPlace() {
        assertEquals(AppLanguage.ChineseSimplified, device("zh-CN"))
        assertEquals(AppLanguage.ChineseSimplified, device("zh-Hans-HK"))
        assertEquals(AppLanguage.ChineseTraditional, device("zh-TW"))
        assertEquals(AppLanguage.ChineseTraditional, device("zh-HK"))
        assertEquals(AppLanguage.ChineseTraditional, device("zh-Hant"))
    }

    /** The device's own place stays, so numbers read as they do everywhere else on it. */
    @Test
    fun theLocaleOfAChoice() {
        val mexican = Locale.forLanguageTag("es-MX")
        assertEquals(mexican, appLocale(AppLanguage.Device, mexican))
        assertEquals(mexican, appLocale(AppLanguage.Spanish, mexican))
        assertEquals("it", appLocale(AppLanguage.Italian, mexican).toLanguageTag())
        assertEquals("zh-Hant", appLocale(AppLanguage.ChineseTraditional, mexican).toLanguageTag())
        assertEquals("en", appLocale(AppLanguage.Device, Locale.forLanguageTag("sv-SE")).toLanguageTag())
    }
}
