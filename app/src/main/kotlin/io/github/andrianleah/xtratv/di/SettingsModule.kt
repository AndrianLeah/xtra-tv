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
import io.github.andrianleah.xtratv.core.settings.ScopedSettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.settings.settingsDataStore
import io.github.andrianleah.xtratv.people.PersonData
import okio.Path.Companion.toOkioPath
import javax.inject.Singleton

/**
 * The app's settings (Plan 8): the TV's own in today's settings file, every other one in the file of the person
 * watching ([PersonData]). DataStore refuses two instances on the same file.
 */
@Module
@InstallIn(SingletonComponent::class)
object SettingsModule {
    @Provides @Singleton
    fun dataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        settingsDataStore(context.preferencesDataStoreFile("settings").toOkioPath())

    @Provides @Singleton
    fun store(dataStore: DataStore<Preferences>, person: PersonData): SettingsStore =
        ScopedSettingsStore(DataStoreSettingsStore(dataStore), person.settings)
}
