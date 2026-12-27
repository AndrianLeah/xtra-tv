package io.github.andrianleah.xtratv.core.report

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import io.github.andrianleah.xtratv.core.model.quietly
import java.io.InputStream

/** How a run ended, as far as anybody can say. */
internal sealed interface Ending {
    /** [at] the time Android gives it, if it does. */
    data class Crash(val trace: Trace, val at: Long?) : Ending

    /** Somebody closed it, or it closed itself. */
    data object Meant : Ending

    /** A TV that was unplugged looks like one that had no memory left. */
    data object Unknown : Ending
}

/**
 * Asks Android how a run ended: from version 11 its list of how each process did, and before that, or for more of an error in
 * native code, its log of crashes, which lasts until the TV restarts. By the process: a TV's clock may be wrong until the
 * network sets it, so the time only leaves out what ended before the run began, when another process had its number.
 */
internal class AndroidEndings(private val context: Context, private val readLog: () -> String = ::crashLog) {
    fun of(run: LastRun): Ending {
        run.trace?.let { return Ending.Crash(it, run.at) }
        return listed(run) ?: nativeTrace(readLog(), run.pid)?.let { Ending.Crash(it, at = null) } ?: Ending.Unknown
    }

    /** What Android's list says for certain, or null. */
    private fun listed(run: LastRun): Ending? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val info = context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, run.pid, 1).firstOrNull()
            ?.takeIf { it.timestamp > run.at - (run.seconds + MOMENT) * 1000L } ?: return null
        val trace = when (info.reason) {
            ApplicationExitInfo.REASON_CRASH_NATIVE -> nativeTrace(readLog(), run.pid) ?: Trace(listOf(signal(info.status)))
            ApplicationExitInfo.REASON_ANR -> Trace(listOf("Not answering") + mainThread(info::getTraceInputStream))
            ApplicationExitInfo.REASON_LOW_MEMORY -> Trace(listOf("Closed for lack of memory"))
            in MEANT -> return Ending.Meant
            else -> return null
        }
        return Ending.Crash(trace, info.timestamp)
    }

    private fun mainThread(open: () -> InputStream?): List<String> = quietly {
        open()?.bufferedReader()?.useLines { lines ->
            lines.dropWhile { !it.startsWith("\"main\"") }.drop(1).takeWhile(String::isNotBlank).mapNotNull(::placeOf).toList()
        }
    }.orEmpty()

    private companion object {
        /** Seconds that Android's time and the run's own may differ by. */
        const val MOMENT = 60

        val MEANT = setOf(
            ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED, ApplicationExitInfo.REASON_EXIT_SELF,
            ApplicationExitInfo.REASON_PERMISSION_CHANGE, ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE,
            ApplicationExitInfo.REASON_PACKAGE_UPDATED,
        )
    }
}

private val PLACE = Regex("""\s+at ([\w.$<>-]+)\((Native method|[^:()]*)(?::(\d+))?\)""")

/** `at a.b.C.m(File.java:12)` as every other place of a report is written. */
private fun placeOf(line: String): String? {
    val (place, file, number) = PLACE.matchEntire(line)?.destructured ?: return null
    return "at $place" + if (file == "Native method") ":native" else if (number.isEmpty()) "" else ":$number"
}

private fun signal(number: Int) = when (number) {
    4 -> "SIGILL"
    5 -> "SIGTRAP"
    6 -> "SIGABRT"
    7 -> "SIGBUS"
    8 -> "SIGFPE"
    11 -> "SIGSEGV"
    31 -> "SIGSYS"
    else -> "Signal $number"
}

/** What Android lets an app read of its log of crashes: its own. */
private fun crashLog(): String = quietly {
    val logcat = ProcessBuilder("logcat", "-b", "crash", "-d", "-v", "threadtime").redirectErrorStream(true).start()
    logcat.outputStream.close()
    logcat.inputStream.bufferedReader().use { it.readText() }
}.orEmpty()
