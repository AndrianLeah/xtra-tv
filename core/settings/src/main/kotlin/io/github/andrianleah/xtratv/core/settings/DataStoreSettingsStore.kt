package io.github.andrianleah.xtratv.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Settings saved on the TV in one DataStore file: switches as booleans, choices as their encoded text. */
class DataStoreSettingsStore(private val dataStore: DataStore<Preferences>) : SettingsStore {
    private val data: Flow<Preferences> = dataStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

    override fun <T> flow(setting: Setting<T>): Flow<T> = data.map { read(it, setting) }.distinctUntilChanged()

    override suspend fun <T> set(setting: Setting<T>, value: T) {
        dataStore.edit { prefs ->
            when (setting) {
                is SwitchSetting -> prefs[booleanPreferencesKey(setting.key)] = value as Boolean
                is ChoiceSetting -> prefs[stringPreferencesKey(setting.key)] = setting.encode(value)
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> read(prefs: Preferences, setting: Setting<T>): T = when (setting) {
        is SwitchSetting -> (prefs[booleanPreferencesKey(setting.key)] ?: setting.default) as T
        is ChoiceSetting -> prefs[stringPreferencesKey(setting.key)]?.let(setting.decode) ?: setting.default
    }
}
