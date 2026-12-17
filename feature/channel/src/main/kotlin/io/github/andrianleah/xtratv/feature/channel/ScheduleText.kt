package io.github.andrianleah.xtratv.feature.channel

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A schedule row's day and time in the TV's [zone] and [locale] (mockup "Channel — Schedule, the next streams"):
 * "Today · 09:30 – 13:30", "Fri, 19 Dec · 14:00 – 21:00" in British English, or "… · from 20:00" with no end. The day
 * is [today] when the stream starts on the day [now] is in [zone].
 */
@Composable
internal fun scheduleTime(segment: ScheduleSegment, now: Instant, zone: ZoneId, locale: Locale, today: String): String {
    val start = segment.startAt.atZone(zone)
    val day = if (start.toLocalDate() == now.atZone(zone).toLocalDate()) today else start.format(formatter(locale, DAY))
    val time = formatter(locale, TIME)
    val end = segment.endAt ?: return stringResource(R.string.channel_schedule_from, day, start.format(time))
    return stringResource(R.string.channel_schedule_time, day, start.format(time), end.atZone(zone).format(time))
}

/** The stream is on now: it has started and not ended (or gave no end), and was not cancelled. */
internal fun underWay(segment: ScheduleSegment, now: Instant): Boolean =
    !segment.cancelled && !segment.startAt.isAfter(now) && segment.endAt.let { it == null || now.isBefore(it) }

/** The locale's own order and words for [skeleton]: "Fri, 19 Dec" or "ven 19 dic", "14:00" or "2:00 PM". */
private fun formatter(locale: Locale, skeleton: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

/** The weekday, the day and the month, short; the hour (12 or 24 as the locale has it) and the minutes. */
private const val DAY = "EEEdMMM"
private const val TIME = "jm"
