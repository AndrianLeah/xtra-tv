package io.github.andrianleah.xtratv.core.settings

import androidx.annotation.StringRes
import java.util.Locale

/** The languages the app speaks, and [Device]: the device's. [tag] is its BCP 47 name; saved by the constant's name, never rename one. */
enum class AppLanguage(val tag: String?, @StringRes val label: Int) {
    Device(null, R.string.language_device),
    English("en", R.string.language_name_en),
    Italian("it", R.string.language_name_it),
    Spanish("es", R.string.language_name_es),
    PortugueseBrazil("pt-BR", R.string.language_name_pt),
    French("fr", R.string.language_name_fr),
    German("de", R.string.language_name_de),
    Dutch("nl", R.string.language_name_nl),
    Polish("pl", R.string.language_name_pl),
    Turkish("tr", R.string.language_name_tr),
    Russian("ru", R.string.language_name_ru),
    Ukrainian("uk", R.string.language_name_uk),
    Japanese("ja", R.string.language_name_ja),
    Korean("ko", R.string.language_name_ko),
    ChineseSimplified("zh-Hans", R.string.language_name_zh_hans),
    ChineseTraditional("zh-Hant", R.string.language_name_zh_hant),
}

/** The device's language among the app's, or English when it is none of them. */
fun deviceLanguage(device: Locale): AppLanguage = supported(device) ?: AppLanguage.English

private fun supported(locale: Locale): AppLanguage? {
    if (locale.language == "zh") {
        val traditional = if (locale.script.isNotEmpty()) locale.script == "Hant" else locale.country in setOf("TW", "HK", "MO")
        return if (traditional) AppLanguage.ChineseTraditional else AppLanguage.ChineseSimplified
    }
    return AppLanguage.entries.find { it.tag != null && Locale.forLanguageTag(it.tag).language == locale.language }
}

/** What the app is shown in for [choice]: the device's own locale when that is the language, so numbers keep its habits. */
fun appLocale(choice: AppLanguage, device: Locale): Locale {
    val language = if (choice == AppLanguage.Device) deviceLanguage(device) else choice
    return if (supported(device) == language) device else Locale.forLanguageTag(checkNotNull(language.tag))
}

object LanguageSettings {
    /** Per person, as every setting of theirs. */
    val language = enumChoice("app.language", R.string.language_title, AppLanguage.Device) { it.label }
}
