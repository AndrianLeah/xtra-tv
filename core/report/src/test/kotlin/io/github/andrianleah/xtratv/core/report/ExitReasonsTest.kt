package io.github.andrianleah.xtratv.core.report

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.app.ApplicationExitInfo.REASON_ANR
import android.app.ApplicationExitInfo.REASON_CRASH
import android.app.ApplicationExitInfo.REASON_CRASH_NATIVE
import android.app.ApplicationExitInfo.REASON_EXIT_SELF
import android.app.ApplicationExitInfo.REASON_LOW_MEMORY
import android.app.ApplicationExitInfo.REASON_OTHER
import android.app.ApplicationExitInfo.REASON_SIGNALED
import android.app.ApplicationExitInfo.REASON_USER_REQUESTED
import android.app.ApplicationExitInfo.REASON_USER_STOPPED
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivityManager.ApplicationExitInfoBuilder

/** What Android 11 and later say of how a process ended, and what is left before it. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [30])
class ExitReasonsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val last = LastRun(7, "0.10.0", "Following", seconds = 13, freeMb = 214, at = 1_000, onScreen = true, trace = null)
    private var log = ""

    private fun ended(reason: Int, status: Int = 0, pid: Int = 7, trace: String? = null, at: Long = 9_000) {
        val info = ApplicationExitInfoBuilder.newBuilder().setPid(pid).setReason(reason).setStatus(status).setTimestamp(at)
            .setProcessName(app.packageName).setTraceInputStream(trace?.byteInputStream()).build()
        shadowOf(app.getSystemService(ActivityManager::class.java)).addApplicationExitInfo(info)
    }

    private fun ending(run: LastRun = last) = AndroidEndings(app, readLog = { log }).of(run)
    private fun Ending.crash() = (this as Ending.Crash).run { trace.lines to at }

    private val nativeLog = """
        12-27 09:05:47.983     7     7 F libc    : Fatal signal 11 (SIGSEGV), code 0, fault addr 0xd70 in tid 7 (ianleah.xtratv)
        12-27 09:05:47.995  3508  3508 F DEBUG   : pid: 7, tid: 7, name: ianleah.xtratv  >>> io.github.andrianleah.xtratv <<<
        12-27 09:05:47.995  3508  3508 F DEBUG   : signal 11 (SIGSEGV), code 0 (SI_USER), fault addr --------
        12-27 09:05:48.116  3508  3508 F DEBUG   :     #00 pc 0001ef88  /system/lib/libc.so (syscall+40)
    """.trimIndent()

    @Test
    fun anErrorInNativeCodeHasItsLinesFromTheLogOrAtLeastItsSignal() {
        ended(REASON_CRASH_NATIVE, status = 11)
        assertEquals(listOf("SIGSEGV") to 9_000L, ending().crash())
        log = nativeLog
        assertEquals(listOf("SIGSEGV", "at libc.so syscall+40") to 9_000L, ending().crash())
    }

    @Test
    fun noAnswerHasTheLinesTheMainThreadWasAt() {
        ended(REASON_ANR, trace = ANSWERLESS)
        assertEquals(listOf(
                "Not answering", "at android.os.BinderProxy.transactNative:native", "at android.os.BinderProxy.transact:540",
                "at com.example.Card\$Look.draw", "at android.os.Looper.loop:223",
            ) to 9_000L, ending().crash())
    }

    @Test
    fun noAnswerWithoutLinesIsStillOne() {
        ended(REASON_ANR)
        assertEquals(listOf("Not answering") to 9_000L, ending().crash())
    }

    @Test
    fun noMemoryLeftIsOneWhereTheTVSaysSo() {
        ended(REASON_LOW_MEMORY)
        assertEquals(listOf("Closed for lack of memory") to 9_000L, ending().crash())
    }

    /** The list outlives a restart of the TV, after which another process can have the same number. */
    @Test
    fun whatEndedBeforeTheRunBeganIsOfAnother() {
        val began = 10_000_000L
        val run = last.copy(at = began + last.seconds * 1_000)
        ended(REASON_LOW_MEMORY, at = began - 3_600_000)
        assertEquals(Ending.Unknown, ending(run))
        ended(REASON_LOW_MEMORY, at = began + 20_000)
        assertEquals(listOf("Closed for lack of memory") to began + 20_000, ending(run).crash())
    }

    @Test
    fun closedByAPersonOrByItselfIsNone() {
        for (reason in listOf(REASON_USER_REQUESTED, REASON_USER_STOPPED, REASON_EXIT_SELF)) {
            ended(reason, pid = 100 + reason)
            assertEquals(Ending.Meant, ending(last.copy(pid = 100 + reason)))
        }
    }

    @Test
    fun whatMayBeAnythingIsNotKnown() {
        for (reason in listOf(REASON_SIGNALED, REASON_OTHER, REASON_CRASH)) {
            ended(reason, status = 9, pid = 100 + reason)
            assertEquals(Ending.Unknown, ending(last.copy(pid = 100 + reason)))
        }
    }

    @Test
    fun onlyTheLastRunsProcessCounts() {
        ended(REASON_LOW_MEMORY, pid = 8)
        assertEquals(Ending.Unknown, ending())
    }

    @Test
    fun aLogIsEnoughWhereAndroidsListSaysNothing() {
        log = nativeLog
        assertEquals(listOf("SIGSEGV", "at libc.so syscall+40") to null, ending().crash())
    }

    @Test
    @Config(sdk = [28])
    fun beforeAndroid11ThereIsOnlyTheLog() {
        assertEquals(Ending.Unknown, ending())
        log = nativeLog
        assertEquals(listOf("SIGSEGV", "at libc.so syscall+40") to null, ending().crash())
    }

    @Test
    fun anErrorOfKotlinsWhichWasWrittenDownNeedsNobody() {
        val trace = Trace(listOf("java.lang.Error"))
        assertEquals(listOf("java.lang.Error") to 1_000L, ending(last.copy(trace = trace)).crash())
    }

    private companion object {
        val ANSWERLESS = """
            ----- pid 7 at 2026-12-27 09:05:47 -----
            Cmd line: io.github.andrianleah.xtratv

            suspend all histogram:	Sum: 161us 99% C.I. 1us-43us Avg: 10.062us Max: 43us
            DALVIK THREADS (31):
            "Signal Catcher" daemon prio=10 tid=6 Runnable
              at com.example.Wrong.one(Wrong.java:1)

            "main" prio=5 tid=1 Native
              | group="main" sCount=1 dsCount=0 flags=1 obj=0x72c5e7d8 self=0xe7105410
              | held mutexes=
              native: #00 pc 000b2a75  /apex/com.android.runtime/lib/bionic/libc.so (__ioctl+37)
              at android.os.BinderProxy.transactNative(Native method)
              at android.os.BinderProxy.transact(BinderProxy.java:540)
              - waiting to lock <0x0a> (a java.lang.Object) held by thread 12
              at com.example.Card${'$'}Look.draw(Unknown Source)
              at android.os.Looper.loop(Looper.java:223)

            "OkHttp https://service.example/..." prio=5 tid=12 Native
              at com.example.Wrong.two(Wrong.java:2)
        """.trimIndent()
    }
}
