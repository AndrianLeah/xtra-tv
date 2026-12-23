package io.github.andrianleah.xtratv.core.settings

import io.github.andrianleah.xtratv.core.model.StreamLanguage
import org.junit.Assert.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class StreamLanguagesTest {
    private val setting = StreamLanguagesSetting

    @Test
    fun languagesRoundTrip() {
        val saved = setOf(StreamLanguage.IT, StreamLanguage.EN)
        assertEquals(saved, setting.decode(setting.encode(saved)))
    }

    /** What is on the TVs: a change here loses the saved choice. */
    @Test
    fun theKeyAndTheTextSavedNeverChange() {
        assertEquals("stream_languages", setting.key)
        assertEquals(SettingScope.Person, setting.scope)
        assertEquals("IT,EN", setting.encode(linkedSetOf(StreamLanguage.IT, StreamLanguage.EN)))
        assertEquals(setOf(StreamLanguage.IT, StreamLanguage.EN), setting.decode("IT,EN"))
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

    @Test
    fun pickStreamLanguageAddsRemovesAndClears() = runTest {
        val store = MemorySettingsStore()
        store.pickStreamLanguage(emptySet(), StreamLanguage.IT)
        assertEquals(setOf(StreamLanguage.IT), store.flow(setting).first())
        store.pickStreamLanguage(setOf(StreamLanguage.IT), StreamLanguage.EN)
        assertEquals(setOf(StreamLanguage.IT, StreamLanguage.EN), store.flow(setting).first())
        store.pickStreamLanguage(setOf(StreamLanguage.IT, StreamLanguage.EN), StreamLanguage.IT)
        assertEquals(setOf(StreamLanguage.EN), store.flow(setting).first())
        store.pickStreamLanguage(setOf(StreamLanguage.EN), null)
        assertEquals(emptySet<StreamLanguage>(), store.flow(setting).first())
    }
}
