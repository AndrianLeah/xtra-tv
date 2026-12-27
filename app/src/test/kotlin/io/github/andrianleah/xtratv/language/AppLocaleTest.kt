package io.github.andrianleah.xtratv.language

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.settings.AppLanguage
import io.github.andrianleah.xtratv.core.settings.LanguageSettings
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AppLocaleTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("language", Context.MODE_PRIVATE)
    private val german = Locale.forLanguageTag("de-AT")

    @Test
    fun theDevicesUntilSomeoneChooses() = runTest {
        val store = MemorySettingsStore()
        val language = AppLocale(store, prefs, backgroundScope, german)
        runCurrent()
        assertEquals(german, language.locale.value)
        assertEquals(german, lastLocale(prefs, german))
        store.set(LanguageSettings.language, AppLanguage.Japanese)
        runCurrent()
        assertEquals("ja", language.locale.value.toLanguageTag())
        assertEquals("Who's watching? keeps the device's", german, language.device.value)
        store.set(LanguageSettings.language, AppLanguage.Device)
        runCurrent()
        assertEquals(german, language.locale.value)
    }

    /** The choice is read from a file a moment after start: the first frame already has the last one. */
    @Test
    fun theLastLanguageIsThereFromTheFirstFrame() = runTest {
        val store = MemorySettingsStore()
        AppLocale(store, prefs, backgroundScope, german)
        store.set(LanguageSettings.language, AppLanguage.Japanese)
        runCurrent()
        val again = AppLocale(store, prefs, backgroundScope, german)
        assertEquals("ja", again.locale.value.toLanguageTag())
        assertEquals("known without anyone's settings", "ja", lastLocale(prefs, german).toLanguageTag())
    }

    @Test
    fun theDeviceCanChangeItsLanguage() = runTest {
        val language = AppLocale(MemorySettingsStore(), prefs, backgroundScope, german)
        language.deviceIs(Locale.forLanguageTag("sv-SE"))
        runCurrent()
        assertEquals("en", language.locale.value.toLanguageTag())
    }
}
