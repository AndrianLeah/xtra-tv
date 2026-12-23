package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Page
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoadOnShowTest {
    private var asked = 0

    private fun TestScope.list() = LoadOnShow<String>(Pager<String>(backgroundScope, { it }) { asked++; Page(listOf("a"), null) })

    @Test
    fun nothingIsAskedBeforeItShows() = runTest {
        val list = list()
        list.ask("newest")
        list.ask("most viewed")
        runCurrent()
        assertEquals(0, asked)

        list.show()
        runCurrent()
        assertEquals(1, asked)

        list.show()
        runCurrent()
        assertEquals("the tab shown again asks nothing", 1, asked)
    }

    @Test
    fun choicesKnownLaterLoadIt() = runTest {
        val list = list()
        list.show()
        runCurrent()
        assertEquals(0, asked)

        list.ask("newest")
        runCurrent()
        assertEquals(1, asked)
    }

    @Test
    fun sameChoicesAskNothing() = runTest {
        val list = list()
        list.show()
        list.ask("newest")
        runCurrent()
        list.ask("newest")
        runCurrent()
        assertEquals(1, asked)
    }

    @Test
    fun newChoicesStartItOver() = runTest {
        val list = list()
        list.show()
        list.ask("newest")
        runCurrent()
        list.ask("most viewed")
        runCurrent()
        assertEquals(2, asked)
    }
}
