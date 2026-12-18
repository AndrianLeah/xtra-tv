package io.github.andrianleah.xtratv.core.settings

import io.github.andrianleah.xtratv.core.model.enumOrNull
import io.github.andrianleah.xtratv.core.designsystem.R
import io.github.andrianleah.xtratv.core.model.StreamLanguage

/**
 * The languages chosen once for every list; empty is all languages. It is never shown in Settings (its only option is
 * the empty set): the panels of the lists edit it. Saved as the names joined by `,`.
 */
val StreamLanguagesSetting: ChoiceSetting<Set<StreamLanguage>> = ChoiceSetting(
    key = "stream_languages",
    title = R.string.designsystem_language,
    default = emptySet(),
    options = listOf(emptySet()),
    label = { R.string.designsystem_all_languages },
    encode = { languages -> languages.joinToString(",") { it.name } },
    decode = { text -> text.split(',').mapNotNull { name -> enumOrNull<StreamLanguage>(name) }.toSet() },
)

/** These languages after a choice in the panel: null (All languages) clears them, a language toggles in or out. */
fun Set<StreamLanguage>.picked(language: StreamLanguage?): Set<StreamLanguage> = when {
    language == null -> emptySet()
    language in this -> this - language
    else -> this + language
}

/** Saves the languages of every list after a choice in a panel: [language] picked from the [current] ones ([picked]). */
suspend fun SettingsStore.pickStreamLanguage(current: Set<StreamLanguage>, language: StreamLanguage?) {
    set(StreamLanguagesSetting, current.picked(language))
}
