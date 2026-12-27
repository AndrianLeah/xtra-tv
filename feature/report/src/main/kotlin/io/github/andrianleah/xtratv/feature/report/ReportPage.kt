package io.github.andrianleah.xtratv.feature.report

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.QrCode
import io.github.andrianleah.xtratv.core.designsystem.Steps
import io.github.andrianleah.xtratv.core.designsystem.XtraMark
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.clockFormatter
import io.github.andrianleah.xtratv.core.designsystem.skeletonFormatter
import io.github.andrianleah.xtratv.core.report.Report
import io.github.andrianleah.xtratv.core.report.Reports
import java.time.ZoneId

/**
 * The code that takes a [report] to a phone, right [afterCrash] or from Settings (mockups "Crash reports"); [onShown] when
 * it is on the screen, [onLeave] when it isn't wanted any more.
 */
@Composable
internal fun ReportPage(report: Report, afterCrash: Boolean, onShown: () -> Unit, onLeave: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val space = XtraTheme.space
    val leave = remember { FocusRequester() }
    LaunchedEffect(Unit) { leave.requestFocus() }
    BackHandler(onBack = onLeave)

    Row(Modifier.fillMaxSize().padding(horizontal = space.page), Arrangement.spacedBy(space.reportColumns), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(space.reportGap)) {
            XtraMark(XtraTheme.size.mark)
            Text(stringResource(if (afterCrash) R.string.report_crashed else R.string.report_name), style = type.displayMedium, color = colors.onSurface)
            Steps(stringResource(R.string.report_scan), stringResource(if (report.crashedAt == null) R.string.report_write else R.string.report_send))
            Text(note(report, afterCrash), style = type.bodyMedium, color = colors.onSurfaceVariant)
            PillButton(stringResource(if (afterCrash) R.string.report_continue else R.string.report_done), onLeave, Modifier.focusRequester(leave))
        }
        QrCode(report.link, XtraTheme.size.qrReport, Modifier.testTag("code"), compact = true, onShown = onShown)
    }
}

/** What the report has, and what it never has. */
@Composable
private fun note(report: Report, afterCrash: Boolean): String {
    val at = report.crashedAt?.atZone(ZoneId.systemDefault())
    val locale = LocalConfiguration.current.locales[0]
    return when {
        afterCrash -> stringResource(R.string.report_note_crashed)
        at != null -> stringResource(
            R.string.report_note_last,
            skeletonFormatter(locale, "dMMMM").format(at), clockFormatter(locale, DateFormat.is24HourFormat(LocalContext.current)).format(at),
        )
        else -> stringResource(R.string.report_note_none)
    }
}

/** From Settings: the last crash, or, without one, what can be said for any other problem. */
@Composable
internal fun FromSettings(reports: Reports, onLeave: () -> Unit) {
    val last by reports.last.collectAsStateWithLifecycle()
    val none by produceState<Report?>(null) { value = reports.now() }
    val crash = last
    val report = crash ?: none ?: return
    key(report) {
        ReportPage(report, afterCrash = false, onShown = { if (crash != null) reports.shown(crash) }, onLeave)
    }
}
