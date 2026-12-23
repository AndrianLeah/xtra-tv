package io.github.andrianleah.xtratv.core.settings

import kotlinx.coroutines.flow.Flow

/** Where settings live. Values arrive as flows, so a change shows at once wherever it is read. */
interface SettingsStore {
    fun <T> flow(setting: StoredValue<T>): Flow<T>

    suspend fun <T> set(setting: StoredValue<T>, value: T)
}
