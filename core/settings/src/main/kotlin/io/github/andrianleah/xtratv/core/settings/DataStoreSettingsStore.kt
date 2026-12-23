package io.github.andrianleah.xtratv.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException

/**
 * Settings saved on the TV in one DataStore file: switches as booleans, everything else as its encoded text. A disk that fails
 * (full, say) is never the screen's problem: what cannot be read is at its default, and read again a little later; what
 * cannot be written stays as it was.
 */
class DataStoreSettingsStore(private val dataStore: DataStore<Preferences>) : SettingsStore {
    private val data: Flow<Preferences> = dataStore.data.retryWhen { failure, _ ->
        if (failure !is IOException) return@retryWhen false
        emit(emptyPreferences())
        delay(READ_AGAIN_MS)
        true
    }

    override fun <T> flow(setting: StoredValue<T>): Flow<T> = data.map { read(it, setting) }.distinctUntilChanged()

    override suspend fun <T> set(setting: StoredValue<T>, value: T) {
        try {
            val _ = dataStore.edit { prefs ->
                when (setting) {
                    is SwitchSetting -> prefs[booleanPreferencesKey(setting.key)] = value as Boolean
                    is SavedText -> prefs[stringPreferencesKey(setting.key)] = setting.encode(value)
                }
            }
        } catch (_: IOException) {
            // Kept as it was: [flow] still says so, and the row with it.
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> read(prefs: Preferences, setting: StoredValue<T>): T = when (setting) {
        is SwitchSetting -> (prefs[booleanPreferencesKey(setting.key)] ?: setting.default) as T
        is SavedText -> prefs[stringPreferencesKey(setting.key)]?.let(setting.decode) ?: setting.default
    }

    private companion object {
        const val READ_AGAIN_MS = 5_000L
    }
}
