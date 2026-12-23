package io.github.andrianleah.xtratv.core.chat

import io.github.andrianleah.xtratv.core.twitch.CommentFragment
import io.github.andrianleah.xtratv.core.twitch.CommentsFrom
import io.github.andrianleah.xtratv.core.twitch.VodComment
import io.github.andrianleah.xtratv.core.twitch.VodCommentPage
import io.github.andrianleah.xtratv.core.twitch.VodCommentsSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReplayChatSourceTest {
    private fun comment(id: String, at: Int) = VodComment(id, at, "2026-12-13T14:00:00Z", "luna", "Luna", "#FF4500", emptyList(), listOf(CommentFragment("hi $id", null)))
    private val all = listOf(comment("a", 5), comment("b", 10), comment("c", 20))
    private val source = pages(all, size = 100, before = 0)

    /** As Twitch: [size] comments a page, a page asked by time starting up to [before] seconds early, and a cursor to the next. */
    private fun pages(all: List<VodComment>, size: Int, before: Int = 10, asked: MutableList<CommentsFrom> = mutableListOf()) = VodCommentsSource { _, from ->
        asked += from
        val start = when (from) {
            is CommentsFrom.Offset -> all.indexOfFirst { it.offsetSeconds >= from.seconds - before }.let { if (it < 0) all.size else it }
            is CommentsFrom.Cursor -> from.value.toInt()
        }
        val end = minOf(start + size, all.size)
        VodCommentPage(all.subList(start, end), CommentsFrom.Cursor("$end").takeIf { end < all.size })
    }

    private fun messages(events: List<ChatEvent>) = events.filterIsInstance<ChatEvent.Message>().map { it.id }

    @Test
    fun emitsCommentsAsThePlayheadPassesThem() = runTest {
        var position = 0L
        val got = mutableListOf<ChatEvent>()
        backgroundScope.launch { ReplayChatSource("v", source, { position }).events("luna").collect { got += it } }
        advanceTimeBy(600)

        position = 12_000
        advanceTimeBy(600)

        assertEquals(listOf("a", "b"), messages(got))
    }

    /** Review Focus 1: back from 20 s to 3 s, the chat clears and starts again from there, with nothing repeated. */
    @Test
    fun seekingBackRestartsTheReplay() = runTest {
        var position = 0L
        val got = mutableListOf<ChatEvent>()
        backgroundScope.launch { ReplayChatSource("v", source, { position }).events("luna").collect { got += it } }
        advanceTimeBy(600)
        position = 20_000
        advanceTimeBy(600)
        assertEquals(listOf("a", "b", "c"), messages(got))

        got.clear()
        position = 3_000
        advanceTimeBy(600)
        assertEquals(listOf<ChatEvent>(ChatEvent.Cleared), got)

        position = 6_000
        advanceTimeBy(600)
        assertEquals(listOf("a"), messages(got))
    }

    /**
     * Twitch starts a page up to 10 s before the offset asked for (seen 2026-12-13): the next page repeats comments
     * already shown, which must not show again (on the emulator, a repeated id crashed the chat list).
     */
    @Test
    fun overlappingPagesDoNotRepeatComments() = runTest {
        val all = listOf(comment("a", 5), comment("b", 10), comment("c", 20), comment("d", 40))
        val pages = pages(all, size = 2)
        var position = 0L
        val got = mutableListOf<ChatEvent>()
        backgroundScope.launch { ReplayChatSource("v", pages, { position }).events("luna").collect { got += it } }
        advanceTimeBy(600)
        position = 12_000
        advanceTimeBy(1_100)
        position = 25_000
        advanceTimeBy(1_100)
        position = 45_000
        advanceTimeBy(1_100)

        assertEquals(listOf("a", "b", "c", "d"), messages(got))
    }

    /** Review Focus 2: emote positions count code points, as Twitch's live tags do. */
    @Test
    fun fragmentsBecomeCodePointRanges() {
        val message = VodComment("x", 1, null, "luna", "Luna", null, emptyList(), listOf(CommentFragment("\uD83D\uDE00 ", null), CommentFragment("Kappa", "25"))).toMessage()
        assertEquals("\uD83D\uDE00 Kappa", message.text)
        assertEquals(listOf(TwitchEmoteRange("25", 2, 6)), message.twitchEmotes)
    }

    /** Plays the video second by second from the start of [video] to its end, going to [jumpTo] halfway. */
    private fun replay(video: ClosedRange<Int>, source: VodCommentsSource, speed: Int = 1, jumpTo: Int? = null): List<ChatEvent> {
        val got = mutableListOf<ChatEvent>()
        runTest {
            var position = video.start * 1_000L
            backgroundScope.launch { ReplayChatSource("v", source, { position }).events("luna").collect { got += it } }
            runCurrent()
            val halfway = (video.start + video.endInclusive) / 2
            var jumped = jumpTo == null
            while (position < video.endInclusive * 1_000L) {
                position += 500L * speed
                if (!jumped && position >= halfway * 1_000L) {
                    position = jumpTo!! * 1_000L
                    jumped = true
                }
                advanceTimeBy(500); runCurrent()
            }
        }
        return got
    }

    /** Ten comments a second, a page holds five seconds of them: the pages follow one another and nothing is missed. */
    @Test
    fun aBusyChatIsFollowedPageAfterPage() {
        val busy = (0 until 1_200).map { comment("$it", it / 10) }
        for (speed in listOf(1, 2)) {
            val got = messages(replay(20..80, pages(busy, size = 50), speed))
            assertEquals("no comment twice at ${speed}x", got.distinct(), got)
            assertEquals("none missed at ${speed}x", (200 until 800).map { "$it" }, got.filter { it.toInt() in 200 until 800 })
        }
    }

    @Test
    fun aJumpAheadStartsAgainFromThere() {
        val busy = (0 until 3_000).map { comment("$it", it / 10) }
        val asked = mutableListOf<CommentsFrom>()
        val got = replay(20..220, pages(busy, size = 50, asked = asked), jumpTo = 200)
        assertEquals(1, got.count { it == ChatEvent.Cleared })
        assertEquals("by time only at the start and after the jump", listOf(20, 200), asked.filterIsInstance<CommentsFrom.Offset>().map { it.seconds })
        assertEquals((2_000 until 2_200).map { "$it" }, messages(got).filter { it.toInt() in 2_000 until 2_200 })
    }

    /** A page lost: ten seconds later the chat goes on from where the video is. */
    @Test
    fun aPageThatFailsIsNotTheEnd() {
        val busy = (0 until 1_200).map { comment("$it", it / 10) }
        val asked = mutableListOf<CommentsFrom>()
        val whole = pages(busy, size = 50, asked = asked)
        val source = VodCommentsSource { video, from -> whole.comments(video, from).also { if (asked.size == 3) throw java.io.IOException("lost") } }
        val got = messages(replay(20..80, source))
        assertEquals(got.distinct(), got)
        assertTrue("goes on", got.containsAll((600 until 800).map { "$it" }))
        assertTrue("$asked", asked.size < 25)
    }
}
