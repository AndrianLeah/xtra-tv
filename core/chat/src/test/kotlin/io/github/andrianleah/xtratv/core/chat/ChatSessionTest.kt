package io.github.andrianleah.xtratv.core.chat

import io.github.andrianleah.xtratv.core.model.Badge
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatSessionTest {
    private val sourPls = Emote("SourPls", "bttv/SourPls", true, false, EmoteSource.Bttv)
    private val events = Channel<ChatEvent>(Channel.UNLIMITED)
    private val source = ChatEventSource { events.receiveAsFlow() }
    private val badges = BadgeSource { listOf(Badge("subscriber", "0", "badge/sub0", "Subscriber")) }

    private class Provider(
        private val gate: CompletableDeferred<Unit>? = null,
        private val list: List<Emote>,
        override val source: EmoteSource = EmoteSource.Bttv,
        override val priority: Int = 1,
    ) : EmoteProvider {
        override suspend fun global(): List<Emote> { gate?.await(); return list }
        override suspend fun channel(channelId: String) = emptyList<Emote>()
    }

    private fun message(id: String, text: String, badges: List<Pair<String, String>> = emptyList()) =
        ChatEvent.Message(id, "luna", "Luna", "#FF4500", badges, text, emptyList(), false)

    @Test
    fun messagesBecomeLinesWithEmotesAndBadges() = runTest {
        val session = ChatSession(source, EmoteCatalog(setOf(Provider(list = listOf(sourPls)))), badges, backgroundScope)
        session.open("luna", "1")
        runCurrent()

        events.send(message("1", "SourPls", badges = listOf("subscriber" to "0")))
        advanceTimeBy(151)

        val line = session.lines.value.single()
        assertEquals(listOf("badge/sub0"), line.badges)
        assertEquals(listOf(Part.EmoteImage(sourPls, emptyList())), line.parts)
        assertEquals("Luna", line.name)
    }

    @Test
    fun noticeTextGetsEmotesToo() = runTest {
        val session = ChatSession(source, EmoteCatalog(setOf(Provider(list = listOf(sourPls)))), badges, backgroundScope)
        session.open("luna", "1")
        runCurrent()

        events.send(ChatEvent.Notice(NoticeKind.Resub, "Luna subscribed", "love Kappa SourPls", listOf(TwitchEmoteRange("25", 5, 9))))
        advanceTimeBy(151)

        val parts = session.lines.value.single().parts
        assertEquals(Part.Text("love "), parts[0])
        assertEquals("Kappa", (parts[1] as Part.EmoteImage).emote.name)
        assertEquals(Part.EmoteImage(sourPls, emptyList()), parts[3])
    }

    @Test
    fun keepsAtMost150AndBatches() = runTest {
        val session = ChatSession(source, EmoteCatalog(emptySet()), badges, backgroundScope)
        val updates = mutableListOf<Int>()
        backgroundScope.launch { session.lines.collect { updates += it.size } }
        session.open("luna", "1")
        runCurrent()

        repeat(500) { events.send(message("m$it", "m$it")) }
        advanceTimeBy(151)

        assertEquals(150, session.lines.value.size)
        assertEquals("m499", (session.lines.value.last().parts.single() as Part.Text).text)
        assertEquals("one screen update for the batch: $updates", listOf(0, 150), updates)
    }

    /** Kept and marked, so the chat can show "message deleted" when that option is on. */
    @Test
    fun deletedLinesAreMarkedNotDropped() = runTest {
        val session = ChatSession(source, EmoteCatalog(emptySet()), badges, backgroundScope)
        session.open("luna", "1")
        runCurrent()
        events.send(message("a", "one")); events.send(message("b", "two")); events.send(ChatEvent.Deleted("a"))
        advanceTimeBy(151)
        assertEquals(listOf("a" to true, "b" to false), session.lines.value.map { it.id to it.deleted })

        events.send(ChatEvent.Cleared)
        advanceTimeBy(151)
        assertEquals(emptyList<ChatLine>(), session.lines.value)
    }

    /** The chat list keys lines by id: the same message twice would crash it (seen on the emulator, 2026-12-13). */
    @Test
    fun aRepeatedMessageIsShownOnce() = runTest {
        val session = ChatSession(source, EmoteCatalog(emptySet()), badges, backgroundScope)
        session.open("luna", "1")
        runCurrent()
        events.send(message("a", "one")); events.send(message("b", "two")); events.send(message("a", "one"))
        advanceTimeBy(151)
        assertEquals(listOf("a", "b"), session.lines.value.map { it.id })

        events.send(ChatEvent.Cleared); events.send(message("a", "one"))
        advanceTimeBy(151)
        assertEquals(listOf("a"), session.lines.value.map { it.id })
    }

    /** KEKW is on 7TV and BetterTTV: with 7TV switched off, lines already on screen show BetterTTV's. */
    @Test
    fun switchingAServiceOffFallsBackToTheNextOne() = runTest {
        val kekw7tv = Emote("KEKW", "7tv/KEKW", false, false, EmoteSource.SevenTv)
        val kekwBttv = Emote("KEKW", "bttv/KEKW", false, false, EmoteSource.Bttv)
        val catalog = EmoteCatalog(setOf(Provider(list = listOf(kekw7tv), source = EmoteSource.SevenTv, priority = 0), Provider(list = listOf(kekwBttv))))
        val session = ChatSession(source, catalog, badges, backgroundScope)
        session.open("luna", "1")
        runCurrent()
        events.send(message("1", "KEKW"))
        advanceTimeBy(151)
        assertEquals(kekw7tv, (session.lines.value.single().parts.single() as Part.EmoteImage).emote)

        session.setEmoteSources(setOf(EmoteSource.Twitch, EmoteSource.Bttv, EmoteSource.Ffz))
        runCurrent()

        assertEquals(kekwBttv, (session.lines.value.single().parts.single() as Part.EmoteImage).emote)
    }

    @Test
    fun emotesOffLeavesText() = runTest {
        val session = ChatSession(source, EmoteCatalog(setOf(Provider(list = listOf(sourPls)))), badges, backgroundScope)
        session.open("luna", "1")
        runCurrent()
        events.send(ChatEvent.Message("1", "luna", "Luna", null, emptyList(), "Kappa SourPls", listOf(TwitchEmoteRange("25", 0, 4)), false))
        advanceTimeBy(151)

        session.setEmoteSources(emptySet())
        runCurrent()

        assertEquals(listOf(Part.Text("Kappa SourPls")), session.lines.value.single().parts)
    }

    @Test
    fun chatStartsBeforeEmotesLoad() = runTest {
        val gate = CompletableDeferred<Unit>()
        val session = ChatSession(source, EmoteCatalog(setOf(Provider(gate, listOf(sourPls)))), badges, backgroundScope)
        session.open("luna", "1")
        runCurrent()

        events.send(message("1", "SourPls"))
        advanceTimeBy(151)
        assertEquals(listOf(Part.Text("SourPls")), session.lines.value.single().parts)

        gate.complete(Unit)
        runCurrent()
        events.send(message("2", "SourPls"))
        advanceTimeBy(151)
        assertEquals(listOf(Part.EmoteImage(sourPls, emptyList())), session.lines.value.last().parts)
    }
}
