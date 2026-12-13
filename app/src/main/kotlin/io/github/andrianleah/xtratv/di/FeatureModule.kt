package io.github.andrianleah.xtratv.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry

/** Declares the set every feature module adds its `FeatureEntry` to, so it exists even when empty. */
@Module
@InstallIn(SingletonComponent::class)
abstract class FeatureModule {
    @Multibinds
    abstract fun featureEntries(): Set<FeatureEntry>
}
