package io.github.andrianleah.xtratv.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class ChoicesTest {
    @Test
    fun ofTakesTheAppLanguage() {
        assertEquals(StreamLanguage.IT, StreamLanguage.of(Locale.forLanguageTag("it")))
        assertEquals(StreamLanguage.PT, StreamLanguage.of(Locale.forLanguageTag("pt-BR")))
        assertEquals(StreamLanguage.ZH, StreamLanguage.of(Locale.forLanguageTag("zh-Hant")))
        assertEquals(StreamLanguage.NO, StreamLanguage.of(Locale.forLanguageTag("nb")))
        assertNull(StreamLanguage.of(Locale.forLanguageTag("xx")))
    }

    @Test
    fun videoCodesAreLowerCase() {
        assertEquals("it", StreamLanguage.IT.videoCode)
        assertEquals("zh-hk", StreamLanguage.ZH_HK.videoCode)
    }
}
