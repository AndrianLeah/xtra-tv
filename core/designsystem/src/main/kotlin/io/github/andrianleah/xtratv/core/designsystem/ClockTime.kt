package io.github.andrianleah.xtratv.core.designsystem

import android.text.format.DateFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The locale's own order and words for [skeleton]: "Fri, 19 Dec" or "ven 19 dic" for `EEEdMMM`. */
fun skeletonFormatter(locale: Locale, skeleton: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

/**
 * A time of day: 0 to 23 when the TV's clock is set to 24 hours ([use24Hour], `DateFormat.is24HourFormat`), whatever
 * its language's habit, else the locale's 12 hour one: "21:05" or "9:05 PM" in American English.
 */
fun clockFormatter(locale: Locale, use24Hour: Boolean): DateTimeFormatter = skeletonFormatter(locale, if (use24Hour) "Hm" else "hm")
