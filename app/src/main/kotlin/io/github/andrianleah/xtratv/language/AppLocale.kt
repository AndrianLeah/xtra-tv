package io.github.andrianleah.xtratv.language

import io.github.andrianleah.xtratv.core.model.enumOrNull
import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.andrianleah.xtratv.core.settings.AppLanguage
import io.github.andrianleah.xtratv.core.settings.LanguageSettings
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.settings.appLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import java.util.Locale

/**
 * What the app is shown in: the choice of the person watching, or the device's language. The last one is kept in
 * [prefs], read at once, so the first frame after a start is already in it (their choice comes from a file a moment
 * later).
 */
class AppLocale(store: SettingsStore, prefs: SharedPreferences, scope: CoroutineScope, device: Locale) {
    private val deviceLocale = MutableStateFlow(device)
    private val last = enumOrNull<AppLanguage>(prefs.getString(LAST, null)) ?: AppLanguage.Device

    val locale: StateFlow<Locale> = combine(
        store.flow(LanguageSettings.language).onEach { prefs.edit { putString(LAST, it.name) } }, deviceLocale, ::appLocale,
    ).stateIn(scope, SharingStarted.Eagerly, appLocale(last, device))

    /** The device's language, or English: for "Who's watching?", before anyone's choice counts. */
    val device: StateFlow<Locale> = deviceLocale.map { appLocale(AppLanguage.Device, it) }
        .stateIn(scope, SharingStarted.Eagerly, appLocale(AppLanguage.Device, device))

    /** The device's language now: it can change in Android's settings while the app is there. */
    fun deviceIs(locale: Locale) {
        deviceLocale.value = locale
    }

    private companion object {
        const val LAST = "last"
    }
}
