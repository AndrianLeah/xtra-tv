package io.github.andrianleah.xtratv.feature.player.shared

import androidx.compose.ui.platform.LocalContext
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.countText
import io.github.andrianleah.xtratv.core.designsystem.clockFormatter
import android.text.format.DateFormat
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.ChoiceGroup
import io.github.andrianleah.xtratv.core.designsystem.ChoicePanel
import io.github.andrianleah.xtratv.core.designsystem.ChoiceRow
import io.github.andrianleah.xtratv.core.designsystem.GroupRow
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.RowTrailing
import io.github.andrianleah.xtratv.core.designsystem.SidePanel
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatUptime
import io.github.andrianleah.xtratv.core.designsystem.rememberTickingNow
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.toInstantOrNull
import io.github.andrianleah.xtratv.core.navigation.Route
import io.github.andrianleah.xtratv.core.player.PlaybackSpeeds
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.qualityLabel
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.SettingsList
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.twitch.Chapter
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.ZoneId
import java.util.Locale

/** Draw order over the video: the chat above the controls' scrim, and the panels and the ad cover above the chat. */
internal const val CHAT_LAYER = 1f
internal const val COVER_LAYER = 2f

/** "1×", "1.25×", "1,5×" in Italian: the locale's decimal separator, no trailing zeros. */
internal fun speedLabel(speed: Float, locale: Locale): String = DecimalFormat("0.##", DecimalFormatSymbols(locale)).format(speed) + "×"

/** A past broadcast's or a clip's speeds, the chosen one checked; [onPick] gets the speed. */
@Composable
internal fun SpeedPanel(speed: Float, onPick: (Float) -> Unit, onClose: () -> Unit, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val group = ChoiceGroup(null, PlaybackSpeeds.map { ChoiceRow(it.toString(), speedLabel(it, locale), it == speed) }) { key ->
        PlaybackSpeeds.firstOrNull { it.toString() == key }?.let(onPick)
    }
    ChoicePanel(stringResource(R.string.player_speed), listOf(group), onClose, modifier)
}

/** "3 h 07 min", "35 min". */
@Composable
internal fun chapterLength(durationMs: Long): String {
    val minutes = (durationMs / 60_000).coerceAtLeast(1)
    return if (minutes >= 60) stringResource(R.string.chapter_hours, minutes / 60, minutes % 60) else stringResource(R.string.chapter_minutes, minutes)
}

/** A past broadcast's categories: each with where it starts and how long; the one [playing] says "Now" and has the focus. */
@Composable
internal fun ChaptersPanel(chapters: List<Chapter>, playing: Chapter?, onPick: (Chapter) -> Unit, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    SidePanel(stringResource(R.string.player_chapters), modifier) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(XtraTheme.space.group)) {
            chapters.forEachIndexed { index, chapter ->
                val from = stringResource(R.string.chapter_from, formatDuration(chapter.startMs / 1_000), chapterLength(chapter.durationMs))
                val isPlaying = chapter == playing
                GroupRow(
                    chapter.name, { onPick(chapter) }, Modifier.then(if (isPlaying) Modifier.focusRequester(focus) else Modifier),
                    detail = if (isPlaying) stringResource(R.string.chapter_now, from) else from,
                    panel = true, first = index == 0, last = index == chapters.lastIndex,
                )
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

// The side panels opened from the controls' buttons: quality, stream info, chat position.
/** [playing] is the rendition on screen now, named beside Auto. The focus starts on the [selected] one, or on Auto when the video has not got it. */
@Composable
internal fun QualityPanel(qualities: List<Quality>, selected: Quality?, playing: Quality?, modifier: Modifier, onPick: (Quality?) -> Unit) {
    val focus = remember { FocusRequester() }
    SidePanel(stringResource(R.string.player_quality), modifier) {
        QualityRow(
            stringResource(R.string.player_quality_auto), playing?.let { stringResource(R.string.player_quality_now, qualityLabel(it, qualities)) },
            chosen = selected == null, first = true, last = qualities.isEmpty(),
            Modifier.then(if (selected == null || selected !in qualities) Modifier.focusRequester(focus) else Modifier),
        ) { onPick(null) }
        qualities.forEachIndexed { index, quality ->
            val label = qualityLabel(quality, qualities) + if (index == 0) " · " + stringResource(R.string.player_quality_source) else ""
            val chosen = quality == selected
            QualityRow(label, null, chosen, first = false, last = index == qualities.lastIndex, Modifier.then(if (chosen) Modifier.focusRequester(focus) else Modifier)) { onPick(quality) }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** One row of the quality group: the design's panel row, the chosen one with its check, [now] (what plays under Auto) at the end. */
@Composable
private fun QualityRow(label: String, now: String?, chosen: Boolean, first: Boolean, last: Boolean, modifier: Modifier, onClick: () -> Unit) {
    GroupRow(
        label, onClick, modifier, value = now, trailing = if (chosen) RowTrailing.Chosen else RowTrailing.None,
        panel = true, first = first, last = last, selected = chosen,
    )
}

@Composable
internal fun InfoPanel(info: LiveStream?, onChannel: (login: String) -> Unit, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val started = info?.startedAt.toInstantOrNull()
    val now by rememberTickingNow()
    val focus = remember { FocusRequester() }
    // With the stream known, focus sits on the Channel button; without it, on the panel itself.
    SidePanel(stringResource(R.string.player_info), if (info == null) modifier.focusRequester(focus).focusable() else modifier, text = true) {
        if (info == null) return@SidePanel
        val colors = MaterialTheme.colorScheme
        // The lines of the file's Info panel: 12 between them, 8 to the button under them.
        Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.infoLines)) {
            Text(info.title, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            info.category?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
            Text(countText(DesignR.plurals.designsystem_viewers, info.viewers), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            if (started != null) {
                Text(
                    stringResource(R.string.player_live_for, formatUptime(started, now), clockFormatter(locale, DateFormat.is24HourFormat(LocalContext.current)).withZone(ZoneId.systemDefault()).format(started)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        PillButton(stringResource(R.string.player_channel), { onChannel(info.login) }, Modifier.focusRequester(focus))
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** The Chat panel: every chat option, as in Settings, changed in place while the chat shows what it does. */
@Composable
internal fun ChatOptionsPanel(store: SettingsStore, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    val noActions = remember { object : ActionScope { override fun navigate(route: Route, clearBackStack: Boolean) = Unit } }
    SidePanel(stringResource(R.string.player_chat), modifier) {
        SettingsList(ChatSettings.section.items, store, noActions, compact = true, Modifier.weight(1f), firstFocus = focus)
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
