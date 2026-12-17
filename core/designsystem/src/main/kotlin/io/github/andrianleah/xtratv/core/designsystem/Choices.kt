package io.github.andrianleah.xtratv.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import java.text.Collator

@get:StringRes
val StreamOrder.label: Int
    get() = when (this) {
        StreamOrder.MostViewers -> R.string.designsystem_order_most_viewers
        StreamOrder.RecentlyStarted -> R.string.designsystem_order_recently_started
        StreamOrder.Recommended -> R.string.designsystem_order_recommended
    }

/** The plural noun that names a kind of video. */
@get:StringRes
val VideoType.label: Int
    get() = when (this) {
        VideoType.Archive -> R.string.designsystem_type_archive
        VideoType.Highlight -> R.string.designsystem_type_highlight
        VideoType.Upload -> R.string.designsystem_type_upload
    }

@get:StringRes
val VideoOrder.label: Int
    get() = when (this) {
        VideoOrder.Newest -> R.string.designsystem_video_newest
        VideoOrder.MostViewed -> R.string.designsystem_video_most_viewed
    }

@get:StringRes
val ClipPeriod.label: Int
    get() = when (this) {
        ClipPeriod.LastDay -> R.string.designsystem_period_day
        ClipPeriod.LastWeek -> R.string.designsystem_period_week
        ClipPeriod.LastMonth -> R.string.designsystem_period_month
        ClipPeriod.AllTime -> R.string.designsystem_period_all
    }

/** A language's own name, the same whatever the app is shown in; Other is translated. */
@get:StringRes
val StreamLanguage.label: Int
    get() = when (this) {
        StreamLanguage.AR -> R.string.designsystem_language_ar
        StreamLanguage.ASL -> R.string.designsystem_language_asl
        StreamLanguage.BG -> R.string.designsystem_language_bg
        StreamLanguage.CA -> R.string.designsystem_language_ca
        StreamLanguage.CS -> R.string.designsystem_language_cs
        StreamLanguage.DA -> R.string.designsystem_language_da
        StreamLanguage.DE -> R.string.designsystem_language_de
        StreamLanguage.EL -> R.string.designsystem_language_el
        StreamLanguage.EN -> R.string.designsystem_language_en
        StreamLanguage.ES -> R.string.designsystem_language_es
        StreamLanguage.FI -> R.string.designsystem_language_fi
        StreamLanguage.FR -> R.string.designsystem_language_fr
        StreamLanguage.HI -> R.string.designsystem_language_hi
        StreamLanguage.HU -> R.string.designsystem_language_hu
        StreamLanguage.ID -> R.string.designsystem_language_id
        StreamLanguage.IT -> R.string.designsystem_language_it
        StreamLanguage.JA -> R.string.designsystem_language_ja
        StreamLanguage.KO -> R.string.designsystem_language_ko
        StreamLanguage.MS -> R.string.designsystem_language_ms
        StreamLanguage.NL -> R.string.designsystem_language_nl
        StreamLanguage.NO -> R.string.designsystem_language_no
        StreamLanguage.OTHER -> R.string.designsystem_language_other
        StreamLanguage.PL -> R.string.designsystem_language_pl
        StreamLanguage.PT -> R.string.designsystem_language_pt
        StreamLanguage.RO -> R.string.designsystem_language_ro
        StreamLanguage.RU -> R.string.designsystem_language_ru
        StreamLanguage.SK -> R.string.designsystem_language_sk
        StreamLanguage.SV -> R.string.designsystem_language_sv
        StreamLanguage.TH -> R.string.designsystem_language_th
        StreamLanguage.TL -> R.string.designsystem_language_tl
        StreamLanguage.TR -> R.string.designsystem_language_tr
        StreamLanguage.UK -> R.string.designsystem_language_uk
        StreamLanguage.VI -> R.string.designsystem_language_vi
        StreamLanguage.ZH -> R.string.designsystem_language_zh
        StreamLanguage.ZH_HK -> R.string.designsystem_language_zh_hk
    }

/** Every language for the panel: [app] first, then by [name] with [collator], Other last. */
fun panelLanguages(app: StreamLanguage?, collator: Collator, name: (StreamLanguage) -> String): List<StreamLanguage> {
    val rest = StreamLanguage.entries
        .filter { it != app && it != StreamLanguage.OTHER }
        .sortedWith { a, b -> collator.compare(name(a), name(b)) }
    return listOfNotNull(app?.takeIf { it != StreamLanguage.OTHER }) + rest + StreamLanguage.OTHER
}

/** The [parts] joined with " · ", then the one language's name or "N languages"; nothing for an empty set. */
@Composable
fun choiceText(vararg parts: String, languages: Set<StreamLanguage>): String {
    val languagePart = when (languages.size) {
        0 -> null
        1 -> stringResource(languages.first().label)
        else -> pluralStringResource(R.plurals.designsystem_languages_count, languages.size, languages.size)
    }
    return (parts.toList() + listOfNotNull(languagePart)).joinToString(" · ")
}
