package io.github.andrianleah.xtratv.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.settings.SettingsSection

/** Declares the sets modules add to (features, settings sections), so they exist even when empty. */
@Module
@InstallIn(SingletonComponent::class)
abstract class FeatureModule {
    @Multibinds
    abstract fun featureEntries(): Set<FeatureEntry>

    @Multibinds
    abstract fun settingsSections(): Set<SettingsSection>
}
