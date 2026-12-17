package io.github.andrianleah.xtratv.feature.search

import io.github.andrianleah.xtratv.core.settings.ChoiceSetting

/** How many searches are kept. */
internal const val RecentSearchesKept = 8

/**
 * The last searches of the person watching, newest first. It is never shown in Settings (its only option is the empty
 * list): the search page edits it. Saved one per line, which is why a query never holds a line break.
 */
val RecentSearchesSetting: ChoiceSetting<List<String>> = ChoiceSetting(
    key = "recent_searches",
    title = R.string.search_recent,
    default = emptyList(),
    options = listOf(emptyList()),
    label = { R.string.search_recent },
    encode = { searches -> searches.joinToString("\n") },
    decode = { text -> text.lines().filter { it.isNotBlank() } },
)

private val lineBreaks = Regex("\\s*[\\r\\n]+\\s*")

/** These searches after [query]: trimmed and without line breaks, blank ignored, a repeat (case ignored) moved to the top, the last eight. */
internal fun List<String>.remembering(query: String): List<String> {
    val search = query.replace(lineBreaks, " ").trim()
    if (search.isEmpty()) return this
    return (listOf(search) + filterNot { it.equals(search, ignoreCase = true) }).take(RecentSearchesKept)
}
