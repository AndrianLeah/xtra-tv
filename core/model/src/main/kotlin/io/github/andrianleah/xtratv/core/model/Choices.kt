package io.github.andrianleah.xtratv.core.model

import java.util.Locale

/** How a list of live streams is ordered; [twitch] is Twitch's `StreamSort`. */
enum class StreamOrder(val twitch: String) {
    MostViewers("VIEWER_COUNT"),
    RecentlyStarted("RECENT"),
    Recommended("RELEVANCE"),
}

/** A language a broadcaster streams in, as Twitch names it. */
enum class StreamLanguage {
    AR, ASL, BG, CA, CS, DA, DE, EL, EN, ES, FI, FR, HI, HU, ID, IT, JA, KO, MS, NL, NO, OTHER, PL, PT, RO, RU, SK, SV, TH, TL, TR, UK, VI, ZH, ZH_HK;

    /** For a category's videos: `it`, `zh-hk`. */
    val videoCode: String get() = name.lowercase(Locale.ROOT).replace('_', '-')

    companion object {
        /** The app's [locale] as a stream language; null when Twitch has none for it. */
        fun of(locale: Locale): StreamLanguage? = when (val code = locale.language.lowercase(Locale.ROOT)) {
            "nb", "nn", "no" -> NO
            "in", "id" -> ID
            "fil", "tl" -> TL
            else -> entries.firstOrNull { it.name == code.uppercase(Locale.ROOT) && it != ASL && it != OTHER && it != ZH_HK }
        }
    }
}

/** How a category's videos are ordered; [twitch] is Twitch's `VideoSort`. */
enum class VideoOrder(val twitch: String) {
    Newest("TIME"),
    MostViewed("VIEWS"),
}
