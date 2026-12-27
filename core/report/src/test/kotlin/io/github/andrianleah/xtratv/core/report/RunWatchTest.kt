package io.github.andrianleah.xtratv.core.report

import android.app.Activity
import android.app.Application
import android.content.ComponentCallbacks2
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The notes follow Xtra TV as it comes, shows its pages and goes. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class RunWatchTest {
    @get:Rule val folder = TemporaryFolder()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val there = Thread.getDefaultUncaughtExceptionHandler()
    private val background = TestScope()
    private var free = 300

    private fun notes() = RunNotes(folder.root, now = { 0 }, elapsed = { 0 }).also { it.begin(1, "0.10.0") }

    /** What a start after this moment would read. */
    private fun written(): LastRun? {
        background.runCurrent()
        return notes().before
    }

    private lateinit var run: RunWatch

    @Before
    fun itFollows() {
        run = RunWatch(notes(), freeMb = { free }, background.backgroundScope).also { it.follow(app) }
    }

    @After fun asItWas() = Thread.setDefaultUncaughtExceptionHandler(there)

    @Test
    fun itIsThereFromTheFirstActivityBeforeAnyPage() {
        assertNull(written())
        Robolectric.buildActivity(Activity::class.java).create()
        assertTrue(written()!!.onScreen)
    }

    @Test
    fun aPageIsWrittenDownWithTheMemoryThereIs() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        run.page("Following")
        assertEquals("Following" to 300, written()!!.run { page to freeMb })
        free = 200
        run.page("Channel")
        assertEquals("Channel" to 200, written()!!.run { page to freeMb })
        activity.pause().stop().destroy()
    }

    @Test
    fun theMemoryIsAskedForAgainEveryHalfMinuteAndWhenAndroidRunsShort() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        written()
        free = 200
        background.advanceTimeBy(29_000)
        assertEquals(300, written()!!.freeMb)
        background.advanceTimeBy(1_001)
        assertEquals(200, written()!!.freeMb)
        free = 60
        app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        assertEquals(60, written()!!.freeMb)
        activity.pause().stop().destroy()
    }

    @Test
    fun onceOffTheScreenItSaysSoAndAsksNoMore() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        run.page("Following")
        activity.pause().stop()
        assertFalse(written()!!.onScreen)
        free = 10
        background.advanceTimeBy(120_000)
        assertEquals(300, written()!!.freeMb)
        activity.restart().start().resume()
        assertTrue(written()!!.onScreen)
        activity.pause().stop().destroy()
    }

    @Test
    fun fromOneActivityToAnotherItStaysOnTheScreen() {
        val pages = Robolectric.buildActivity(Activity::class.java).setup()
        pages.pause()
        val player = Robolectric.buildActivity(Activity::class.java).setup()
        pages.stop()
        assertTrue(written()!!.onScreen)
        player.pause().stop().destroy()
        assertFalse(written()!!.onScreen)
    }

    @Test
    fun oneThatClosesBeforeItShowsLeavesNothingOnTheScreen() {
        Robolectric.buildActivity(Activity::class.java).create().destroy()
        assertFalse(written()!!.onScreen)
    }

    @Test
    fun anAppThatIsWatchedWritesDownItsErrorsWithThisVersionAndProcess() {
        Thread.setDefaultUncaughtExceptionHandler { _, _ -> }
        watchRun(app, "0.10.0")
        Thread { throw IllegalStateException("a title") }.apply { start() }.join()
        val kept = RunNotes(File(app.noBackupFilesDir, "report"), now = { 0 }, elapsed = { 0 }).also { it.begin(1, "0.10.0") }.before!!
        assertEquals("java.lang.IllegalStateException", kept.trace?.lines?.first())
        assertEquals(android.os.Process.myPid() to "0.10.0", kept.run { pid to version })
    }
}
