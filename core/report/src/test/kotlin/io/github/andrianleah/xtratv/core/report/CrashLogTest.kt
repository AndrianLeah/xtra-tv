package io.github.andrianleah.xtratv.core.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Android's own log of crashes, as two emulators wrote it. */
class CrashLogTest {
    private fun log(name: String) = javaClass.getResource("/$name")!!.readText()
    private val eight = log("crash-log-8.txt")

    @Test
    fun anErrorInNativeCodeIsItsSignalAndItsLibrariesWithoutTheirFolders() {
        val lines = nativeTrace(eight, pid = 3448)!!.lines
        assertEquals(listOf(
                "SIGSEGV",
                "at [vdso] __kernel_vsyscall+14",
                "at libc.so syscall+40",
                "at libc.so pthread_cond_wait+100",
                "at libhwui.so _ZN7android10uirenderer12renderthread11RenderProxy11postAndWaitEPNS1_22MethodInvokeRenderTaskE+171",
            ), lines.take(5))
        assertEquals("at boot-framework.oat android.view.ViewRootImpl.performDraw+776", lines[8])
        assertEquals("at app_process32 _start+97", lines[lines.lastIndex - 1])
        assertEquals("at an unknown place 00000004", lines.last())
        assertEquals(37, lines.size)
    }

    @Test
    fun ofTheProcessThatIsAskedForWhicheverWroteLast() {
        assertEquals("whose lines Android could not get", listOf("SIGSYS"), nativeTrace(eight, pid = 3080)?.lines)
        assertNull(nativeTrace(eight, pid = 348))
        assertNull(nativeTrace("", pid = 3448))
    }

    @Test
    fun newerAndroidNamesTheBuildOfEachLibraryWhichGoes() {
        val lines = (nativeTrace(log("crash-log-11.txt"), pid = 3045))!!.lines
        assertEquals("SIGSEGV", lines.first())
        assertEquals("at libart.so MterpInvokeStatic+1860", lines[2])
        assertEquals("at framework.jar android.view.Choreographer\$CallbackRecord.run+24", lines[16])
        assertEquals("at classes21.dex androidx.compose.ui.platform.AndroidUiFrameClock\$withFrameNanos\$2\$callback\$1.doFrame+34", lines[4])
        assertEquals("at its first line", "at classes21.dex androidx.compose.ui.platform.AndroidUiDispatcher.access\$performFrameDispatch", lines[10])
        assertNull(lines.find { "BuildId" in it || "/" in it })
    }

    @Test
    fun whatTheCodeSaidAsItGaveUpIsDroppedAndSoIsWhereTheAppLives() {
        val log = """
            12-27 09:05:47.983  3448  3470 F libc    : Fatal signal 6 (SIGABRT), code -6 in tid 3470 (OkHttp https://)
            12-27 09:05:47.994  3508  3508 F DEBUG   : *** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***
            12-27 09:05:47.995  3508  3508 F DEBUG   : pid: 3448, tid: 3470, name: OkHttp https://  >>> io.github.andrianleah.xtratv <<<
            12-27 09:05:47.995  3508  3508 F DEBUG   : signal 6 (SIGABRT), code -6 (SI_TKILL), fault addr --------
            12-27 09:05:47.995  3508  3508 F DEBUG   : Abort message: 'no value for "Ten hours on an empty beach"'
            12-27 09:05:48.116  3508  3508 F DEBUG   : backtrace:
            12-27 09:05:48.116  3508  3508 F DEBUG   :     #00 pc 0001a2b4  /data/app/io.example-kPq3==/lib/arm/libplayer.so
            12-27 09:05:48.116  3508  3508 F DEBUG   :     #01 pc 0001a2b8  /data/app/~~kPq3==/io.example-aa==/base.apk!libplayer.so (offset 0x1000) (Player::open(char const*, int)+12)
            12-27 09:05:48.116  3508  3508 F DEBUG   :     #02 pc 0001a2bc  <anonymous:b1de3000>
        """.trimIndent()
        assertEquals(listOf("SIGABRT", "at libplayer.so 0001a2b4", "at libplayer.so Player::open(char const*, int)+12", "at an unknown place 0001a2bc"), nativeTrace(log, pid = 3448)?.lines)
    }

    /** Android 8 and 9 give the memory it is in a name of its own, sometimes of several words. */
    @Test
    fun whatAndroidCompiledAsItRanKeepsItsPlaceWhateverItCallsTheFile() {
        fun place(it: String) = nativeTrace(
            "12-27 09:05:47.983  3448  3470 F libc    : Fatal signal 6 (SIGABRT), code -6 in tid 3470 (main)\n" +
                "12-27 09:05:47.995  3508  3508 F DEBUG   : pid: 3448, tid: 3470, name: main  >>> io.example <<<\n" +
                "12-27 09:05:48.116  3508  3508 F DEBUG   :     #00 pc 0001a2b4  $it",
            pid = 3448,
        )!!.lines.drop(1)
        assertEquals(listOf("at dalvik-jit-code-cache com.example.Card.draw+100"), place("/dev/ashmem/dalvik-jit-code-cache (deleted) (com.example.Card.draw+100)"))
        assertEquals(listOf("at base.apk com.example.Card.draw+12"), place("/dev/ashmem/dalvik-classes.dex extracted in memory from /data/app/io.example-kPq3==/base.apk (deleted) (com.example.Card.draw+12)"))
        assertEquals(listOf("at an unknown place 0001a2b4"), place("/dev/ashmem/dalvik-main space (region space) (deleted)"))
        assertEquals("the page knows only files that end in something", listOf("at an unknown place 0001a2b4"), place("/dev/mali0"))
    }

    @Test
    fun aLogThatStopsHalfWayGivesWhatItHas() {
        assertEquals(listOf("SIGSEGV"), nativeTrace(eight.lines().take(3).joinToString("\n"), pid = 3448)?.lines)
        assertEquals(listOf("SIGSEGV"), nativeTrace(eight.lines().take(8).joinToString("\n"), pid = 3448)?.lines)
        val cut = eight.take(eight.indexOf("libc.so (syscall") + 12)
        assertEquals(listOf("SIGSEGV", "at [vdso] __kernel_vsyscall+14"), nativeTrace(cut, pid = 3448)?.lines)
    }
}
