package io.github.andrianleah.xtratv.core.chat

import io.github.andrianleah.xtratv.core.twitch.VodComment
import io.github.andrianleah.xtratv.core.twitch.VodCommentsSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReplayChatSourceTest {
    private fun comment(id: String, at: Int) = VodComment(id, at, "2026-12-13T14:00:00Z", "luna", "Luna", "#FF4500", emptyList(), listOf("hi $id" to null))
    private val all = listOf(comment("a", 5), comment("b", 10), comment("c", 20))
    private val source = VodCommentsSource { _, offset -> all.filter { it.offsetSeconds >= offset } }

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
        val pages = VodCommentsSource { _, offset -> all.filter { it.offsetSeconds >= offset - 10 }.take(2) }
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
        val message = VodComment("x", 1, null, "luna", "Luna", null, emptyList(), listOf("\uD83D\uDE00 " to null, "Kappa" to "25")).toMessage()
        assertEquals("\uD83D\uDE00 Kappa", message.text)
        assertEquals(listOf(TwitchEmoteRange("25", 2, 6)), message.twitchEmotes)
    }
}
