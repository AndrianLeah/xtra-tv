package io.github.andrianleah.xtratv.core.report

import java.time.Instant
import kotlinx.coroutines.flow.StateFlow

/** What Xtra TV can say of a crash or of itself, for a person to send. Nothing leaves the TV by itself. */
interface Reports {
    /** Whether [toShow] may have one, known at once: a start after a run that ended as it should waits for nothing. Once it is [left], no more. */
    val waiting: Boolean

    /** The last crash, until another takes its place or the version changes. */
    val last: StateFlow<Report?>

    /** The crash to show before all else, until it is [left]: one that hasn't been, of a kind that hasn't been. It takes a second at most. */
    suspend fun toShow(): Report?

    /** It is on the screen: at the next start this kind isn't shown by itself again. Said twice it is as once. */
    fun shown(report: Report)

    /** Whoever watches went on to the app, even before it was [shown]. */
    fun left(report: Report)

    /** One with no crash in it, for any other problem. */
    suspend fun now(): Report
}

/** A [link] that carries a report to a phone, and when what it tells of happened, if that is a crash. */
class Report(val link: String, val crashedAt: Instant?)
