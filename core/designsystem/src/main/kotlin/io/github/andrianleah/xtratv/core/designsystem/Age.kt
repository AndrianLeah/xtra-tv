package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import io.github.andrianleah.xtratv.core.model.toInstantOrNull
import java.time.Duration
import java.time.Instant

enum class AgeUnit { Minutes, Hours, Days, Weeks, Months, Years }

/** How long ago [from] was, in the largest unit that fits: 5 hours, 2 days, 3 weeks, 1 month. */
fun relativeAge(from: Instant, now: Instant): Pair<AgeUnit, Long> {
    val minutes = Duration.between(from, now).toMinutes().coerceAtLeast(1)
    val days = minutes / (60 * 24)
    return when {
        minutes < 60 -> AgeUnit.Minutes to minutes
        days < 1 -> AgeUnit.Hours to minutes / 60
        days < 7 -> AgeUnit.Days to days
        days < 30 -> AgeUnit.Weeks to days / 7
        days < 365 -> AgeUnit.Months to days / 30
        else -> AgeUnit.Years to days / 365
    }
}

/** "2 days ago" ("2 giorni fa") for an ISO time; null when there is none. */
@Composable
fun ageText(createdAt: String?, now: Instant): String? {
    val from = createdAt.toInstantOrNull() ?: return null
    val (unit, count) = relativeAge(from, now)
    val plural = when (unit) {
        AgeUnit.Minutes -> R.plurals.designsystem_minutes_ago
        AgeUnit.Hours -> R.plurals.designsystem_hours_ago
        AgeUnit.Days -> R.plurals.designsystem_days_ago
        AgeUnit.Weeks -> R.plurals.designsystem_weeks_ago
        AgeUnit.Months -> R.plurals.designsystem_months_ago
        AgeUnit.Years -> R.plurals.designsystem_years_ago
    }
    return pluralStringResource(plural, count.toInt(), count.toInt())
}
