package io.github.andrianleah.xtratv.feature.channel

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.clockFormatter
import io.github.andrianleah.xtratv.core.designsystem.skeletonFormatter
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * A schedule row's day and time in the TV's [zone] and [locale] (mockup "Channel — Schedule, the next streams"):
 * "Today · 09:30 – 13:30", "Fri, 19 Dec · 14:00 – 21:00" in British English, or "… · from 20:00" with no end. The day
 * is [today] when the stream starts on the day [now] is in [zone]. The hours are 0 to 23 when the TV's clock is set to
 * 24 hours ([use24Hour], `DateFormat.is24HourFormat`), whatever its language's habit: "21:00" or "9:00 PM" in American
 * English.
 */
@Composable
internal fun scheduleTime(segment: ScheduleSegment, now: Instant, zone: ZoneId, locale: Locale, today: String, use24Hour: Boolean): String {
    val start = segment.startAt.atZone(zone)
    val day = if (start.toLocalDate() == now.atZone(zone).toLocalDate()) today else start.format(skeletonFormatter(locale, DAY))
    val time = clockFormatter(locale, use24Hour)
    val end = segment.endAt ?: return stringResource(R.string.channel_schedule_from, day, start.format(time))
    return stringResource(R.string.channel_schedule_time, day, start.format(time), end.atZone(zone).format(time))
}

/** The stream is on now: it has started and not ended (or gave no end), and was not cancelled. */
internal fun underWay(segment: ScheduleSegment, now: Instant): Boolean =
    !segment.cancelled && !segment.startAt.isAfter(now) && segment.endAt.let { it == null || now.isBefore(it) }

/** The weekday, the day and the month, short. */
private const val DAY = "EEEdMMM"
