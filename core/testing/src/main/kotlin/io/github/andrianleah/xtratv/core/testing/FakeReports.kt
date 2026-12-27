package io.github.andrianleah.xtratv.core.testing

import io.github.andrianleah.xtratv.core.report.Report
import io.github.andrianleah.xtratv.core.report.Reports
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** Reports that stand where a test puts them, and remember which were shown and left. */
class FakeReports(override var waiting: Boolean = false, last: Report? = null) : Reports {
    override val last = MutableStateFlow(last)

    /** What a start finds, once it has. */
    val found = CompletableDeferred<Report?>()
    val shown = mutableSetOf<Report>()
    val left = mutableListOf<Report>()

    override suspend fun toShow(): Report? = found.await()

    override fun shown(report: Report) {
        shown += report
    }

    override fun left(report: Report) {
        left += report
    }

    override suspend fun now() = NOTHING_CRASHED

    companion object {
        /** The links of the drawings: a crash, and none. */
        val CRASHED = Report("https://andrianleah.github.io/xtra-tv/report/#" + "7".repeat(780), java.time.Instant.parse("2026-12-27T07:16:00Z"))
        val NOTHING_CRASHED = Report("https://andrianleah.github.io/xtra-tv/report/#" + "7".repeat(120), crashedAt = null)
    }
}
