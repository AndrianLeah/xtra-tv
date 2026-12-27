package io.github.andrianleah.xtratv.core.report

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps [notes] as Xtra TV comes, shows its pages and goes, with the memory that is free on the TV. That is asked for and
 * written down in the [background], one thing after another: on the main thread a page may be moving.
 */
class RunWatch(
    internal val notes: RunNotes,
    private val freeMb: () -> Int,
    private val background: CoroutineScope,
) {
    /** Whether the last run may have crashed. Then [reportsOf] has to look before anything of this run shows and is written down. */
    val lastMayHaveCrashed get() = notes.before?.endedBadly == true

    private var showing = 0
    private var asking: Job? = null

    fun follow(app: Application) {
        app.registerActivityLifecycleCallbacks(Comings())
        app.registerComponentCallbacks(Shortages())
    }

    /** A page shows, by its [name] alone: never whose channel, or what was searched for. */
    fun page(name: String) {
        notes.page(name)
        keep()
    }

    private fun keep() = background.launch { keepNow() }

    private fun keepNow() {
        notes.memory(freeMb())
        notes.save()
    }

    private fun came() {
        showing++
        notes.shown()
        keep()
        if (asking == null) {
            asking = background.launch {
                while (isActive) {
                    delay(BETWEEN)
                    keepNow()
                }
            }
        }
    }

    private fun wentIfLast() {
        if (showing > 0) return
        asking?.cancel()
        asking = null
        notes.left()
        keep()
    }

    private inner class Comings : Application.ActivityLifecycleCallbacks {
        // From here on it can fail before anybody sees it.
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            notes.shown()
            keep()
        }

        override fun onActivityStarted(activity: Activity) = came()

        override fun onActivityStopped(activity: Activity) {
            showing--
            wentIfLast()
        }

        // One that closed before it showed never stopped.
        override fun onActivityDestroyed(activity: Activity) = wentIfLast()

        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    }

    private inner class Shortages : ComponentCallbacks2 {
        override fun onTrimMemory(level: Int) {
            keep()
        }

        override fun onConfigurationChanged(newConfig: Configuration) = Unit

        @Deprecated("Android asks for it, and says the same in onTrimMemory")
        override fun onLowMemory() = Unit
    }

    private companion object {
        val BETWEEN = 30.seconds
    }
}

/**
 * Reads how the last run went, and has this one written down for the next, its errors too. To be called before anything else
 * of [app], in its main process, with the [version] that runs.
 */
fun watchRun(app: Application, version: String): RunWatch {
    val notes = RunNotes(reportFolder(app), System::currentTimeMillis, SystemClock::elapsedRealtime)
    notes.begin(Process.myPid(), version)
    val freeMb = { memoryOf(app).availMem.inMb() }
    Catcher(notes, freeMb).install()
    return RunWatch(notes, freeMb, CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))).also { it.follow(app) }
}

/** What Xtra TV keeps of how it ran: it stays on this TV. */
internal fun reportFolder(context: Context) = File(context.noBackupFilesDir, "report")

/** The TV's memory, not this app's share of it. */
internal fun memoryOf(context: Context) =
    ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }

internal fun Long.inMb() = (this shr 20).toInt()
