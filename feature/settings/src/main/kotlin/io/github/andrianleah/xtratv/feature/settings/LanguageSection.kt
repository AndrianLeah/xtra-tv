package io.github.andrianleah.xtratv.feature.settings

import io.github.andrianleah.xtratv.core.settings.SectionShape
import android.content.res.Resources
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.settings.AppLanguage
import io.github.andrianleah.xtratv.core.settings.LanguageSettings
import io.github.andrianleah.xtratv.core.settings.SettingItem
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.settings.deviceLanguage
import java.util.Locale
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.settings.R as SettingsR

/** Settings → Language (mockup "Settings — Language"): the device's, saying which it is, then each in its own name. */
fun languageSection(device: () -> Locale) = SettingsSection(
    id = "language",
    title = SettingsR.string.language_title,
    icon = DesignR.drawable.ic_language,
    order = 20,
    colour = 0,
    shape = SectionShape.Sunny,
    items = listOf(SettingItem.Options(LanguageSettings.language) { if (it == AppLanguage.Device) deviceLanguage(device()).label else null }),
)

@Module
@InstallIn(SingletonComponent::class)
object LanguageSectionModule {
    /** The system's own locale: the app's follows the choice made here. */
    @Provides @IntoSet
    fun language(): SettingsSection = languageSection { Resources.getSystem().configuration.locales[0] }
}
