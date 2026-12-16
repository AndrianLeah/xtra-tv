package io.github.andrianleah.xtratv.core.navigation

import io.github.andrianleah.xtratv.core.model.LiveStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ZapListTest {
    private fun stream(login: String) = LiveStream("id-$login", login, login.uppercase(), "https://cdn/$login.png", "title", "cat", 10, null, null)
    private val abc = ZapList.of(listOf(stream("a"), stream("b"), stream("c")), opened = "b")

    @Test
    fun previousAndNextAroundTheCurrent() {
        assertEquals(ZapEntry("a", "A", "https://cdn/a.png", "cat", 10), abc.previous())
        assertEquals(ZapEntry("c", "C", "https://cdn/c.png", "cat", 10), abc.next())
    }

    @Test
    fun theFirstHasNoPrevious() {
        assertNull(abc.movedTo("a").previous())
        assertEquals("b", abc.movedTo("a").next()?.login)
    }

    @Test
    fun theLastStreamHasNoNextArrow() {
        assertNull(abc.movedTo("c").next())
        assertEquals("b", abc.movedTo("c").previous()?.login)
    }

    @Test
    fun aSingleStreamHasNeither() {
        val one = ZapList.of(listOf(stream("a")), opened = "a")
        assertNull(one.previous())
        assertNull(one.next())
    }

    @Test
    fun movedToKeepsTheList() {
        val moved = abc.movedTo("c")
        assertEquals(abc.entries, moved.entries)
        assertEquals("c", moved.current)
    }

    @Test
    fun encodeDecodeRoundTrip() {
        assertEquals(abc, ZapList.decode(abc.encode()))
    }

    @Test
    fun aBrokenSnapshotDecodesToNull() {
        assertNull(ZapList.decode(null))
        assertNull(ZapList.decode("not json"))
        assertNull(ZapList.decode("{\"entries\":[]}"))
    }
}
