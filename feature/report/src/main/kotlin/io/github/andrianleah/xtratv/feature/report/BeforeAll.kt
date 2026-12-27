package io.github.andrianleah.xtratv.feature.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.report.Report
import io.github.andrianleah.xtratv.core.report.Reports
import io.github.andrianleah.xtratv.core.settings.WithLanguage
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * The [app], and before it, where that is [wanted] and one is waiting, the report of a crash that hasn't been shown, in
 * [language]. Until it is left nothing of the app begins: what crashed may be what comes first. With nothing to look for
 * the app is there at once. [onApp] is said once, as the app takes its place, unless it was there from the first.
 */
@Composable
fun BeforeAll(reports: Reports, wanted: Boolean, language: StateFlow<Locale>, onApp: () -> Unit, app: @Composable () -> Unit) {
    var looking by remember { mutableStateOf(wanted) }
    var report by remember { mutableStateOf<Report?>(null) }
    if (looking) {
        LaunchedEffect(Unit) {
            report = reports.toShow()
            if (report == null) onApp()
            looking = false
        }
        return // The window still has the opening that Android shows.
    }
    when (val crash = report) {
        null -> app()
        else -> {
            val locale by language.collectAsStateWithLifecycle()
            XtraTvTheme {
                WithLanguage(locale) {
                    Box(Modifier.background(MaterialTheme.colorScheme.background)) {
                        ReportPage(
                            crash, afterCrash = true, onShown = { reports.shown(crash) },
                            onLeave = {
                                reports.shown(crash) // Its code may not be there yet.
                                report = null
                                onApp()
                            },
                        )
                    }
                }
            }
        }
    }
}
