package io.github.andrianleah.xtratv.core.settings

import io.github.andrianleah.xtratv.core.model.StreamLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamLanguagesTest {
    private val setting = StreamLanguagesSetting

    @Test
    fun languagesRoundTrip() {
        val saved = setOf(StreamLanguage.IT, StreamLanguage.EN)
        assertEquals(saved, setting.decode(setting.encode(saved)))
    }

    @Test
    fun anUnknownLanguageIsDropped() {
        assertEquals(setOf(StreamLanguage.IT), setting.decode("IT,XX"))
    }

    @Test
    fun allLanguagesClears() {
        assertEquals(emptySet<StreamLanguage>(), setOf(StreamLanguage.IT).picked(null))
    }

    @Test
    fun aLanguageToggles() {
        val one = emptySet<StreamLanguage>().picked(StreamLanguage.IT)
        assertEquals(setOf(StreamLanguage.IT), one)
        assertEquals(setOf(StreamLanguage.IT, StreamLanguage.EN), one.picked(StreamLanguage.EN))
        assertEquals(setOf(StreamLanguage.EN), one.picked(StreamLanguage.EN).picked(StreamLanguage.IT))
    }
}
