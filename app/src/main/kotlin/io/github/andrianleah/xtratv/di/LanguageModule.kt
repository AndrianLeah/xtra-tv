package io.github.andrianleah.xtratv.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.xtratv.core.settings.AppStrings
import io.github.andrianleah.xtratv.core.settings.LocaleStrings
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.language.AppLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LanguageModule {
    @Provides @Singleton
    fun language(@ApplicationContext context: Context, store: SettingsStore): AppLocale = AppLocale(
        store, context.getSharedPreferences("xtratv_language", Context.MODE_PRIVATE),
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), context.resources.configuration.locales[0],
    )

    @Provides
    fun strings(@ApplicationContext context: Context, language: AppLocale): AppStrings = LocaleStrings(context, language.locale)
}
