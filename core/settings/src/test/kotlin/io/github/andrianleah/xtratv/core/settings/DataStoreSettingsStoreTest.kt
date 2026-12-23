package io.github.andrianleah.xtratv.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class DataStoreSettingsStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private enum class Width { Narrow, Normal, Wide }

    private val emotes = SwitchSetting("chat.emotes", 0, default = true)
    private val width = enumChoice("chat.width", 0, Width.Normal) { 0 }

    private fun file() = File(folder.root, "settings.preferences_pb")

    /** A store on its own scope, so a test can close it and open the file again, as a restart does. */
    private class Opened(file: File) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = settingsDataStore(file.toOkioPath(), scope)
        val store = DataStoreSettingsStore(dataStore)
    }

    @Test
    fun defaultsUntilSet() = runBlocking {
        val opened = Opened(file())
        assertEquals(true, opened.store.flow(emotes).first())
        assertEquals(Width.Normal, opened.store.flow(width).first())
        opened.scope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin()
    }

    @Test
    fun setValuesFlowOut() = runBlocking {
        val opened = Opened(file())
        opened.store.set(width, Width.Wide)
        opened.store.set(emotes, false)
        assertEquals(Width.Wide, opened.store.flow(width).first())
        assertEquals(false, opened.store.flow(emotes).first())
        opened.scope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin()
    }

    @Test
    fun survivesANewStore() = runBlocking {
        val first = Opened(file())
        first.store.set(width, Width.Narrow)
        first.scope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin()

        val second = Opened(file())
        assertEquals(Width.Narrow, second.store.flow(width).first())
        second.scope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin()
    }

    /** A later version may drop an option: what was saved for it must not break the setting. */
    @Test
    fun unknownStoredChoiceFallsBackToDefault() = runBlocking {
        val opened = Opened(file())
        opened.dataStore.edit { it[stringPreferencesKey("chat.width")] = "Gone" }
        assertEquals(Width.Normal, opened.store.flow(width).first())
        opened.scope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin()
    }

    /** Without this every change to it failed for good, and closed the app. */
    @Test
    fun aDamagedFileStartsOverEmpty() = runBlocking {
        file().writeBytes(ByteArray(64) { -1 })
        val opened = Opened(file())
        assertEquals(Width.Normal, opened.store.flow(width).first())
        opened.store.set(width, Width.Wide)
        assertEquals(Width.Wide, opened.store.flow(width).first())
        opened.scope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin()
    }

    /** A disk that fails [failures] times, then holds [saved]; it can never be written. */
    private class BadDisk(private var failures: Int, private val saved: Preferences) : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow {
            if (failures-- > 0) throw IOException("the disk")
            emit(saved)
        }

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = throw IOException("full")
    }

    /** One failed read left every setting at its default until the app closed. */
    @Test
    fun settingsAreReadAgainAfterAFailure() = runTest {
        val store = DataStoreSettingsStore(BadDisk(failures = 2, preferencesOf(stringPreferencesKey("chat.width") to "Wide")))
        assertEquals(listOf(Width.Normal, Width.Wide), store.flow(width).distinctUntilChanged().take(2).toList())
    }

    @Test
    fun aFullDiskIsNoCrash() = runTest {
        val store = DataStoreSettingsStore(BadDisk(failures = 0, emptyPreferences()))
        store.set(width, Width.Wide)
        assertEquals(Width.Normal, store.flow(width).first())
    }
}
