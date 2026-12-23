package io.github.andrianleah.xtratv.core.designsystem

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Duration
import java.time.Instant
import java.util.Locale

/** From here on a count is written in millions: in thousands it would round to 1000K. */
internal const val FIRST_MILLION = 999_950

/** 740, 4.2K (4,2K in Italian), 12.3K, 1.3M. */
fun formatViewers(count: Int, locale: Locale): String {
    if (count < 1_000) return count.toString()
    val format = DecimalFormat("0.#", DecimalFormatSymbols.getInstance(locale)).apply { roundingMode = RoundingMode.HALF_UP }
    return if (count < FIRST_MILLION) format.format(count / 1_000.0) + "K" else format.format(count / 1_000_000.0) + "M"
}

/** How long the stream has been live: 1:12:03, or 12:03 under an hour; empty when unknown. */
fun formatUptime(startedAt: Instant?, now: Instant): String {
    if (startedAt == null) return ""
    return formatDuration(Duration.between(startedAt, now).seconds)
}

/** A length: 4:12:08, or 0:30 under an hour. */
fun formatDuration(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    val h = seconds / 3_600
    val m = seconds % 3_600 / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
