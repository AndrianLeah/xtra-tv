package io.github.andrianleah.xtratv.core.settings

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * The app's settings (Plan 8): the TV's own in [device]; every other one in the store of the person watching now,
 * which changes when someone else is chosen. With nobody, the defaults show and a change is not kept.
 */
class ScopedSettingsStore(private val device: SettingsStore, private val person: StateFlow<SettingsStore?>) : SettingsStore {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun <T> flow(setting: StoredValue<T>): Flow<T> = when (setting.scope) {
        SettingScope.Device -> device.flow(setting)
        SettingScope.Person -> person.flatMapLatest { it?.flow(setting) ?: flowOf(setting.default) }
    }

    override suspend fun <T> set(setting: StoredValue<T>, value: T) {
        when (setting.scope) {
            SettingScope.Device -> device.set(setting, value)
            SettingScope.Person -> person.value?.set(setting, value)
        }
    }
}
