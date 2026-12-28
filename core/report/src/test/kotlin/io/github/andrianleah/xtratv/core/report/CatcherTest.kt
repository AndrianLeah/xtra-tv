package io.github.andrianleah.xtratv.core.report

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.concurrent.thread

/** An error nobody caught is written down, and goes on to whoever closed the app until now. */
class CatcherTest {
    @get:Rule val folder = TemporaryFolder()
    private val there = Thread.getDefaultUncaughtExceptionHandler()
    private val closed = mutableListOf<Throwable>()

    @Before fun aHandlerIsThere() = Thread.setDefaultUncaughtExceptionHandler { _, error -> closed += error }
    @After fun asItWas() = Thread.setDefaultUncaughtExceptionHandler(there)

    private fun notes() = RunNotes(folder.root, now = { 0 }, elapsed = { 0 }).also { it.begin(1, "0.10.0") }

    @Test
    fun itIsWrittenDownThenClosesTheAppAsBefore() {
        Catcher(notes(), freeMb = { 90 }).install()
        val error = IllegalStateException("a title")
        thread { throw error }.join()
        assertEquals(listOf<Throwable>(error), closed)
        val before = notes().before
        assertEquals("java.lang.IllegalStateException", before?.trace?.lines?.first())
        assertEquals(90, before?.freeMb)
    }

    @Test
    fun whenNobodyCanSayHowMuchMemoryIsFreeTheErrorIsWrittenDownAllTheSame() {
        Catcher(notes(), freeMb = { throw OutOfMemoryError() }).install()
        thread { throw IllegalStateException() }.join()
        assertEquals("java.lang.IllegalStateException", notes().before?.trace?.lines?.first())
    }

    /** As after an endless recursion. */
    @Test
    fun whenItsPlacesAreMoreThanTheMemoryHoldsItsNameIsWrittenDown() {
        Catcher(notes(), freeMb = { 90 }).install()
        thread { throw Endless() }.join()
        assertEquals(listOf(Endless::class.java.name), notes().before?.trace?.lines)
    }

    @Test
    fun whenItCantBeTheAppClosesAllTheSame() {
        var now = { 0L }
        val notes = RunNotes(folder.root, now = { now() }, elapsed = { 0 }).also { it.begin(1, "0.10.0") }
        Catcher(notes, freeMb = { 90 }).install()
        now = { throw OutOfMemoryError() }
        val error = IllegalStateException()
        thread { throw error }.join()
        assertEquals(listOf<Throwable>(error), closed)
    }

    private class Endless : StackOverflowError() {
        override fun getStackTrace() = throw OutOfMemoryError()
    }
}
