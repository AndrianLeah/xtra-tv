package io.github.andrianleah.xtratv.core.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Settings kept in memory, for tests and previews. */
class MemorySettingsStore : SettingsStore {
    private val values = MutableStateFlow<Map<String, Any?>>(emptyMap())

    @Suppress("UNCHECKED_CAST")
    override fun <T> flow(setting: StoredValue<T>): Flow<T> =
        values.map { if (setting.key in it) it[setting.key] as T else setting.default }.distinctUntilChanged()

    override suspend fun <T> set(setting: StoredValue<T>, value: T) {
        values.update { it + (setting.key to value) }
    }
}
