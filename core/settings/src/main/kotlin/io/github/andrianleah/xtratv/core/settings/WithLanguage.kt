package io.github.andrianleah.xtratv.core.settings

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Shows [content] in [locale], whatever the device's: its texts, and the process' default for numbers and for the
 * shape of Chinese and Japanese characters. Changing it keeps the screens as they are. Always left to right, as the
 * screens are laid out: on an Arabic device the app is in English.
 */
@Composable
fun WithLanguage(locale: Locale, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val device = LocalConfiguration.current
    val configuration = remember(device, locale) {
        LocaleList.setDefault(LocaleList(locale))
        device.inLanguage(locale)
    }
    val localized = remember(context, configuration) { LocalizedContext(context, configuration) }
    CompositionLocalProvider(
        LocalAppLocale provides locale,
        LocalContext provides localized,
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides LayoutDirection.Ltr,
        content = content,
    )
}

/** What [WithLanguage] shows around here. */
private val LocalAppLocale = staticCompositionLocalOf<Locale?> { null }

/**
 * For what opens in a window of its own inside [WithLanguage] (a dialog): the window starts again from the device's
 * language, and this takes it back to the app's.
 */
@Composable
fun InAppLanguage(content: @Composable () -> Unit) {
    val locale = LocalAppLocale.current
    if (locale == null) content() else WithLanguage(locale, content)
}

private fun Configuration.inLanguage(locale: Locale) = Configuration(this).apply { setLocale(locale) }

/** [base] with the texts of [configuration]; still a wrapper of the activity, which Hilt looks for. */
private class LocalizedContext(base: Context, configuration: Configuration) : ContextWrapper(base) {
    private val localized = base.createConfigurationContext(configuration)
    override fun getResources(): Resources = localized.resources
    override fun getAssets(): AssetManager = localized.assets
}

/** Texts made outside the screens (what a settings row says), in the language the app shows; [locale] tells when to make them again. */
interface AppStrings {
    val locale: StateFlow<Locale>

    fun get(@StringRes id: Int, vararg args: Any): String
}

class LocaleStrings(private val context: Context, override val locale: StateFlow<Locale>) : AppStrings {
    override fun get(@StringRes id: Int, vararg args: Any): String =
        context.createConfigurationContext(context.resources.configuration.inLanguage(locale.value)).getString(id, *args)
}
