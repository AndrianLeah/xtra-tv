package io.github.andrianleah.xtratv.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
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

// The row keys of the panels' groups, unique across a panel's groups; the screens' tests and the panels' focus read them.
private const val ORDER = "order-"
private const val TYPE = "type-"
private const val VIDEO_ORDER = "video-order-"
private const val PERIOD = "period-"
private const val LANGUAGE = "lang-"
private const val ALL_LANGUAGES = "lang-all"

/** The Order group of the live streams' panels. */
@Composable
fun streamOrderChoiceGroup(order: StreamOrder, onOrder: (StreamOrder) -> Unit): ChoiceGroup =
    enumChoiceGroup(R.string.designsystem_order, ORDER, StreamOrder.entries, order, { it.label }, onOrder)

/** The Type group of the videos' panels. */
@Composable
fun videoTypeChoiceGroup(type: VideoType, onType: (VideoType) -> Unit): ChoiceGroup =
    enumChoiceGroup(R.string.designsystem_type, TYPE, VideoType.entries, type, { it.label }, onType)

/** The Order group of the videos' panels. */
@Composable
fun videoOrderChoiceGroup(order: VideoOrder, onOrder: (VideoOrder) -> Unit): ChoiceGroup =
    enumChoiceGroup(R.string.designsystem_order, VIDEO_ORDER, VideoOrder.entries, order, { it.label }, onOrder)

/** The Period group of the clips' panels. */
@Composable
fun clipPeriodChoiceGroup(period: ClipPeriod, onPeriod: (ClipPeriod) -> Unit): ChoiceGroup =
    enumChoiceGroup(R.string.designsystem_period, PERIOD, ClipPeriod.entries, period, { it.label }, onPeriod)

/**
 * The Language group of every panel: All languages, the app's language, the others by their own names, Other last
 * ([panelLanguages]); the [languages] chosen have the check, All languages when there are none. A pick calls [onLanguage]
 * with the language, or null for All languages.
 */
@Composable
fun languageChoiceGroup(languages: Set<StreamLanguage>, onLanguage: (StreamLanguage?) -> Unit): ChoiceGroup {
    val locale = LocalConfiguration.current.locales[0]
    val names = StreamLanguage.entries.associateWith { stringResource(it.label) }
    val shown = panelLanguages(StreamLanguage.of(locale), Collator.getInstance(locale)) { names.getValue(it) }
    val all = ChoiceRow(ALL_LANGUAGES, stringResource(R.string.designsystem_all_languages), languages.isEmpty())
    return ChoiceGroup(
        stringResource(R.string.designsystem_language),
        listOf(all) + shown.map { ChoiceRow(LANGUAGE + it.name, names.getValue(it), it in languages) },
    ) { key -> onLanguage(if (key == ALL_LANGUAGES) null else StreamLanguage.valueOf(key.removePrefix(LANGUAGE))) }
}
