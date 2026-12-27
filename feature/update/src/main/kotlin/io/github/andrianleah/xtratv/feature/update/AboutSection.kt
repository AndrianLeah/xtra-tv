package io.github.andrianleah.xtratv.feature.update

import io.github.andrianleah.xtratv.core.designsystem.clockFormatter
import io.github.andrianleah.xtratv.core.designsystem.skeletonFormatter
import io.github.andrianleah.xtratv.core.navigation.ReportRoute
import io.github.andrianleah.xtratv.core.navigation.UpdateRoute
import io.github.andrianleah.xtratv.core.report.Reports
import io.github.andrianleah.xtratv.core.settings.AppStrings
import io.github.andrianleah.xtratv.core.settings.SectionShape
import io.github.andrianleah.xtratv.core.settings.SettingItem
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.update.CheckStatus
import io.github.andrianleah.xtratv.core.update.InstalledVersion
import io.github.andrianleah.xtratv.core.update.UpdateChecker
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * Settings → About (mockup "Settings — About"): the version, a check for updates now (which opens the update dialog
 * when it finds one), the automatic check, a problem to report (the last crash, if there is one), the licence and the
 * credits.
 */
fun aboutSection(
    strings: AppStrings,
    checker: UpdateChecker,
    installed: InstalledVersion,
    reports: Reports,
    use24Hour: () -> Boolean,
    now: () -> Instant = Instant::now,
    zone: ZoneId = ZoneId.systemDefault(),
): SettingsSection {
    fun day(at: ZonedDateTime, locale: Locale) = skeletonFormatter(locale, "dMMM").format(at)
    fun time(at: ZonedDateTime, locale: Locale) = clockFormatter(locale, use24Hour()).format(at)
    fun upToDate(at: Instant, locale: Locale): String {
        val checked = at.atZone(zone)
        val time = time(checked, locale)
        return if (checked.toLocalDate() == now().atZone(zone).toLocalDate()) {
            strings.get(R.string.about_up_to_date, time)
        } else {
            strings.get(R.string.about_up_to_date_on, day(checked, locale), time)
        }
    }
    fun status(status: CheckStatus, locale: Locale): String? = when (status) {
        CheckStatus.NotChecked -> null
        CheckStatus.Checking -> strings.get(R.string.about_checking)
        is CheckStatus.UpToDate -> upToDate(Instant.ofEpochMilli(status.at), locale)
        is CheckStatus.Available -> strings.get(R.string.about_available, status.release.version.toString())
        is CheckStatus.Failed -> strings.get(R.string.about_failed)
    }
    fun crash(at: Instant, locale: Locale): String = at.atZone(zone).let { strings.get(R.string.about_last_crash, day(it, locale), time(it, locale)) }
    return SettingsSection(
        id = "about",
        title = R.string.about_title,
        icon = DesignR.drawable.ic_info,
        order = 90,
        colour = 3,
        shape = SectionShape.Cookie9,
        items = listOf(
            SettingItem.Action(R.string.about_version, detail = flowOf(installed.get().toString())) { },
            SettingItem.Action(R.string.about_check_now, detail = combine(checker.status, strings.locale) { status, locale -> status(status, locale) }) {
                // Asked for here, a newer release is offered even after "Later".
                if (checker.check() is CheckStatus.Available) navigate(UpdateRoute, clearBackStack = false)
            },
            SettingItem.Switch(UpdateSettings.auto),
            SettingItem.Action(R.string.about_report, detail = combine(reports.last, strings.locale) { last, locale -> last?.crashedAt?.let { crash(it, locale) } }) {
                navigate(ReportRoute, clearBackStack = false)
            },
            SettingItem.Action(R.string.about_licence, detail = strings.locale.map { strings.get(R.string.about_licence_value) }) { },
            SettingItem.Action(R.string.about_credits, detail = strings.locale.map { strings.get(R.string.about_credits_value) }) { },
        ),
    )
}
