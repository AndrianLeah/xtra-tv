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

    /** Review Focus 2: emote positions count code points, as Twitch's live tags do. */
    @Test
    fun fragmentsBecomeCodePointRanges() {
        val message = VodComment("x", 1, null, "luna", "Luna", null, emptyList(), listOf("\uD83D\uDE00 " to null, "Kappa" to "25")).toMessage()
        assertEquals("\uD83D\uDE00 Kappa", message.text)
        assertEquals(listOf(TwitchEmoteRange("25", 2, 6)), message.twitchEmotes)
    }
}
