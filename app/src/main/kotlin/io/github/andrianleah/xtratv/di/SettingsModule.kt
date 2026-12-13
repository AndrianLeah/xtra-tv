package io.github.andrianleah.xtratv.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.xtratv.core.settings.DataStoreSettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.settings.settingsDataStore
import okio.Path.Companion.toOkioPath
import javax.inject.Singleton

/** One settings file for the whole app: DataStore refuses two instances on the same file. */
@Module
@InstallIn(SingletonComponent::class)
object SettingsModule {
    @Provides @Singleton
    fun dataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        settingsDataStore(context.preferencesDataStoreFile("settings").toOkioPath())

    @Provides @Singleton
    fun store(dataStore: DataStore<Preferences>): SettingsStore = DataStoreSettingsStore(dataStore)
}
