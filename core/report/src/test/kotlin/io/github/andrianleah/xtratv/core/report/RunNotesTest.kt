package io.github.andrianleah.xtratv.core.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** What one run writes down for the next. */
class RunNotesTest {
    @get:Rule val folder = TemporaryFolder()

    private var clock = 1_798_355_760_000L
    private var up = 5_000L
    private val notes get() = File(folder.root, "report")

    private fun start(pid: Int = 1, version: String = "0.10.0", into: File = notes) =
        RunNotes(into, now = { clock }, elapsed = { up }).also { it.begin(pid, version) }

    private fun pass(seconds: Int) {
        clock += seconds * 1000
        up += seconds * 1000
    }

    @Test
    fun theFirstRunHasNoneBeforeIt() = assertNull(start().before)

    @Test
    fun itSaysWhoRanOnWhichPageForHowLongAndWithHowMuchMemory() {
        start(pid = 7).apply {
            pass(2)
            page("Following")
            pass(11)
            memory(freeMb = 214)
            save()
        }
        val left = clock
        pass(60)
        assertEquals(LastRun(7, "0.10.0", "Following", seconds = 13, freeMb = 214, at = left, onScreen = true, trace = null), start(pid = 8).before)
    }

    @Test
    fun oneThatLeftTheScreenSaysSoUntilItIsBack() {
        start().apply {
            page("Following")
            left()
            save()
        }
        assertFalse(start().apply { page("Following"); left(); page("Player"); save() }.before!!.onScreen)
        assertTrue(start().before!!.onScreen)
    }

    @Test
    fun oneThatIsStartingHasNoPageYet() {
        start().apply {
            shown()
            save()
        }
        val before = start().before!!
        assertNull(before.page)
        assertTrue(before.onScreen)
    }

    /** Android starts Xtra TV for its own work too, between the one that crashed and the one a person opens. */
    @Test
    fun oneThatShowsNothingLeavesWhatTheOneBeforeItWrote() {
        start(pid = 7).apply {
            page("Following")
            save()
        }
        start(pid = 8).apply {
            memory(freeMb = 100)
            left()
            save()
        }
        assertEquals(7, start(pid = 9).before?.pid)
    }

    @Test
    fun anErrorStaysWithWhatWasKnownAsItCame() {
        start().apply {
            page("Player")
            pass(5)
            crashed(Trace(listOf("java.lang.Error", "at com.example.Card.draw:12")), freeMb = 90)
            memory(freeMb = 500) // Another thread may still be at it.
            left()
            save()
        }
        val before = (start().apply { page("Following"); save() }.before)!!
        assertEquals(listOf("java.lang.Error", "at com.example.Card.draw:12"), before.trace?.lines)
        assertEquals(90, before.freeMb)
        assertTrue(before.onScreen)
        assertNull("and is the last run's alone", start().before?.trace)
    }

    /** A folder on a disk that takes its time, until [go]; [busy] once it is asked for. */
    private inner class SlowFolder : File(notes.path) {
        val busy = CountDownLatch(1)
        val go = CountDownLatch(1)

        override fun mkdirs(): Boolean {
            busy.countDown()
            go.await(10, TimeUnit.SECONDS)
            return super.mkdirs()
        }
    }

    /** The main thread says what shows, and it may be moving a page. */
    @Test
    fun whatShowsNeverWaitsForTheDisk() {
        val slow = SlowFolder()
        val run = start(into = slow).apply { page("Following") }
        val saving = thread { run.save() }
        slow.busy.await()
        val showing = thread { run.page("Player") }
        showing.join(2_000)
        val waits = showing.isAlive
        slow.go.countDown()
        listOf(saving, showing).forEach(Thread::join)
        assertFalse(waits)
        run.save()
        assertEquals("Player", start().before?.page)
    }

    @Test
    fun anErrorThatComesWhileSomethingIsBeingWrittenStays() {
        val slow = SlowFolder()
        val run = start(into = slow).apply { page("Following") }
        val saving = thread { run.save() }
        slow.busy.await()
        val crashing = thread { run.crashed(Trace(listOf("java.lang.Error")), 90) }
        slow.go.countDown()
        listOf(saving, crashing).forEach(Thread::join)
        assertEquals(listOf("java.lang.Error"), start().before?.trace?.lines)
    }

    @Test
    fun anErrorBeforeAnythingShowsIsWrittenDownToo() {
        start().crashed(Trace(listOf("java.lang.Error")), 90)
        val before = start().before!!
        assertEquals(listOf("java.lang.Error"), before.trace?.lines)
        assertFalse(before.onScreen)
    }

    @Test
    fun ofTwoErrorsTheFirstCounts() {
        start().apply {
            crashed(Trace(listOf("java.lang.Error")), 90)
            crashed(Trace(listOf("java.lang.IllegalStateException")), 80)
        }
        assertEquals(listOf("java.lang.Error"), start().before?.trace?.lines)
    }

    @Test
    fun aFileThatIsEmptyCutOrOfAnotherKindIsAsNone() {
        start().apply {
            page("Following")
            memory(300)
            save()
        }
        val file = notes.listFiles()!!.single()
        val whole = file.readText()
        for (text in listOf("", "\n", whole.take(whole.length / 2), "9\n" + whole.substringAfter('\n'), "\u0000".repeat(200), whole.replace("300", "much"))) {
            file.writeText(text)
            assertNull(text, start().apply { page("Following"); save() }.before)
            start().before!!
        }
    }

    @Test
    fun whereNothingCanBeWrittenNothingBreaks() {
        val taken = folder.newFile("taken") // A file where the folder should be.
        start(into = taken).apply {
            page("Following")
            save()
            crashed(Trace(listOf("java.lang.Error")), 90)
        }
        assertNull(start(into = taken).before)
    }
}
