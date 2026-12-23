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

    /** The route a list opens: the stream, and the list with it as the current one. */
    @Test
    fun theRouteFromAListCarriesIt() {
        val streams = listOf(stream("a"), stream("b"), stream("c"))
        val route = playerRoute(streams[1], streams)
        assertEquals("b", route.login)
        assertEquals(abc, ZapList.decode(route.zap))
    }

    @Test
    fun aBrokenSnapshotDecodesToNull() {
        assertNull(ZapList.decode(null))
        assertNull(ZapList.decode("not json"))
        assertNull(ZapList.decode("{\"entries\":[]}"))
    }

    @Test
    fun aLongListKeeps50OnEachSide() {
        val all = (0 until 300).map { stream("s$it") }
        val zap = ZapList.of(all, opened = "s120")
        assertEquals(101, zap.entries.size)
        assertEquals("s70", zap.entries.first().login)
        assertEquals("s170", zap.entries.last().login)
        assertEquals("s119", zap.previous()?.login)
        assertEquals("s121", zap.next()?.login)
    }

    @Test
    fun aListNearItsEdgeKeepsWhatIsThere() {
        val all = (0 until 300).map { stream("s$it") }
        val zap = ZapList.of(all, opened = "s10")
        assertEquals("s0", zap.entries.first().login)
        assertEquals("s60", zap.entries.last().login)
    }
}
