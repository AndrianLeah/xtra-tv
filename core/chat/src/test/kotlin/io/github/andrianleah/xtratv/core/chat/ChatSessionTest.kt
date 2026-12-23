package io.github.andrianleah.xtratv.core.chat

import io.github.andrianleah.xtratv.core.model.Badge
import io.github.andrianleah.xtratv.core.twitch.BadgeRef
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
import kotlin.coroutines.EmptyCoroutineContext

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

    /** On the test's own thread, in its virtual time. */
    private fun catalog(vararg providers: EmoteProvider) = EmoteCatalog(providers.toSet(), background = EmptyCoroutineContext)

    private fun message(id: String, text: String, badges: List<BadgeRef> = emptyList()) =
        ChatEvent.Message(id, "luna", "Luna", "#FF4500", badges, text, emptyList(), false)

    @Test
    fun messagesBecomeLinesWithEmotesAndBadges() = runTest {
        val session = ChatSession(source, catalog(Provider(list = listOf(sourPls))), badges, backgroundScope)
        session.open("luna", "1")
        runCurrent()

        events.send(message("1", "SourPls", badges = listOf(BadgeRef("subscriber", "0"))))
        advanceTimeBy(151)

        val line = session.lines.value.single()
        assertEquals(listOf("badge/sub0"), line.badges)
        assertEquals(listOf(Part.EmoteImage(sourPls, emptyList())), line.parts)
        assertEquals("Luna", line.name)
    }

    @Test
    fun noticeTextGetsEmotesToo() = runTest {
        val session = ChatSession(source, catalog(Provider(list = listOf(sourPls))), badges, backgroundScope)
        session.open("luna", "1")
        runCurrent()

        events.send(ChatEvent.Notice("Luna subscribed", "love Kappa SourPls", listOf(TwitchEmoteRange("25", 5, 9))))
        advanceTimeBy(151)

        val parts = session.lines.value.single().parts
        assertEquals(Part.Text("love "), parts[0])
        assertEquals("Kappa", (parts[1] as Part.EmoteImage).emote.name)
        assertEquals(Part.EmoteImage(sourPls, emptyList()), parts[3])
    }

    @Test
    fun keepsAtMost150AndBatches() = runTest {
        val session = ChatSession(source, catalog(), badges, backgroundScope)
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
        val session = ChatSession(source, catalog(), badges, backgroundScope)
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
        val session = ChatSession(source, catalog(), badges, backgroundScope)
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
        val catalog = catalog(Provider(list = listOf(kekw7tv), source = EmoteSource.SevenTv, priority = 0), Provider(list = listOf(kekwBttv)))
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
        val session = ChatSession(source, catalog(Provider(list = listOf(sourPls))), badges, backgroundScope)
        session.open("luna", "1")
        runCurrent()
        events.send(ChatEvent.Message("1", "luna", "Luna", null, emptyList(), "Kappa SourPls", listOf(TwitchEmoteRange("25", 0, 4)), false))
        advanceTimeBy(151)

        session.setEmoteSources(emptySet())
        runCurrent()

        assertEquals(listOf(Part.Text("Kappa SourPls")), session.lines.value.single().parts)
    }

    /** Twitch sends no history: the last messages come from [ChatHistorySource], above the live lines that came first. */
    @Test
    fun historyComesBeforeLiveLines() = runTest {
        val asked = mutableListOf<String>()
        val earlier = CompletableDeferred<List<ChatEvent>>()
        val session = ChatSession(source, catalog(), badges, backgroundScope, maxLines = 5, history = { login ->
            asked += login
            earlier.await()
        })
        session.open("luna", "1")
        runCurrent()
        events.send(message("live1", "now"))
        advanceTimeBy(151)

        earlier.complete(
            listOf(
                message("old0", "too old for 5 lines"), message("old1", "one"), ChatEvent.Deleted("old1"), ChatEvent.Cleared,
                ChatEvent.Notice("Leo subscribed", null), message("old2", "two"), message("old3", "three"),
            ),
        )
        runCurrent()

        assertEquals(listOf("luna"), asked)
        // Only messages and notices are kept, and only the newest that fit beside the line on screen.
        assertEquals(listOf("old1", "Leo subscribed", "old2", "old3", "live1"), session.lines.value.map { it.notice?.systemText ?: it.id })
        assertEquals(false, session.lines.value.first().deleted)

        events.send(message("live2", "later"))
        advanceTimeBy(151)
        assertEquals(listOf("Leo subscribed", "old2", "old3", "live1", "live2"), session.lines.value.map { it.notice?.systemText ?: it.id })
    }

    /** Live lines and the history overlap: a message in both shows once, where the live chat put it. */
    @Test
    fun aMessageInBothShowsOnce() = runTest {
        val earlier = CompletableDeferred<List<ChatEvent>>()
        val session = ChatSession(source, catalog(), badges, backgroundScope, history = { earlier.await() })
        session.open("luna", "1")
        runCurrent()
        events.send(message("b", "two"))
        advanceTimeBy(151)
        // "c" has come in live but waits for the next batch when the history lands.
        events.send(message("c", "three"))
        runCurrent()

        earlier.complete(listOf(message("a", "one"), message("b", "two"), message("c", "three")))
        runCurrent()
        advanceTimeBy(151)

        assertEquals(listOf("a", "b", "c"), session.lines.value.map { it.id })
    }

    /** A history that lands after the chat closed, or after it opened another channel, is dropped. */
    @Test
    fun historyAfterCloseIsDropped() = runTest {
        val answers = mapOf("luna" to CompletableDeferred<List<ChatEvent>>(), "leo" to CompletableDeferred())
        val session = ChatSession(source, catalog(), badges, backgroundScope, history = { answers.getValue(it).await() })
        session.open("luna", "1")
        runCurrent()
        session.open("leo", "2")
        runCurrent()
        events.send(message("leo-live", "hi"))
        advanceTimeBy(151)

        answers.getValue("luna").complete(listOf(message("luna-old", "from luna's chat")))
        runCurrent()
        assertEquals(listOf("leo-live"), session.lines.value.map { it.id })

        session.close()
        answers.getValue("leo").complete(listOf(message("leo-old", "from leo's chat")))
        runCurrent()
        assertEquals(emptyList<ChatLine>(), session.lines.value)
    }

    /** Rows alternate by `seq % 2`: the history's lines count on below the first live line, never below 0. */
    @Test
    fun seqRisesTopToBottom() = runTest {
        val earlier = CompletableDeferred<List<ChatEvent>>()
        val session = ChatSession(source, catalog(), badges, backgroundScope, history = { earlier.await() })
        session.open("luna", "1")
        runCurrent()
        events.send(message("live1", "now")); events.send(message("live2", "now"))
        advanceTimeBy(151)

        earlier.complete((1..150).map { message("old$it", "old") })
        runCurrent()
        events.send(message("live3", "later"))
        advanceTimeBy(151)

        val seqs = session.lines.value.map { it.seq }
        assertEquals(150, seqs.size)
        assertEquals("old4", session.lines.value.first().id)
        assertEquals((seqs.first()..seqs.first() + 149).toList(), seqs)
        assertEquals(true, seqs.first() >= 0)
    }

    /** The history waits for the channel's emotes and badges, so its lines look like the live ones. */
    @Test
    fun historyGetsTheChannelsEmotesAndBadges() = runTest {
        val gate = CompletableDeferred<Unit>()
        val session = ChatSession(source, catalog(Provider(gate, listOf(sourPls))), badges, backgroundScope, history = {
            listOf(message("old", "SourPls", badges = listOf(BadgeRef("subscriber", "0"))))
        })
        session.open("luna", "1")
        runCurrent()
        assertEquals(emptyList<ChatLine>(), session.lines.value)

        gate.complete(Unit)
        runCurrent()

        val line = session.lines.value.single()
        assertEquals(listOf(Part.EmoteImage(sourPls, emptyList())), line.parts)
        assertEquals(listOf("badge/sub0"), line.badges)
    }

    @Test
    fun chatStartsBeforeEmotesLoad() = runTest {
        val gate = CompletableDeferred<Unit>()
        val session = ChatSession(source, catalog(Provider(gate, listOf(sourPls))), badges, backgroundScope)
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

    /** A sub that came live and is in the history too (same notice, same time) shows once, where the live chat put it. */
    @Test
    fun aNoticeInBothShowsOnce() = runTest {
        val earlier = CompletableDeferred<List<ChatEvent>>()
        val session = ChatSession(source, catalog(), badges, backgroundScope, history = { earlier.await() })
        val sub = ChatEvent.Notice("Leo subscribed", null, sentAt = 1_000)
        session.open("luna", "1")
        runCurrent()
        events.send(sub)
        advanceTimeBy(151)

        earlier.complete(listOf(message("a", "one"), sub))
        runCurrent()

        assertEquals(listOf("a", "Leo subscribed"), session.lines.value.map { it.notice?.systemText ?: it.id })
    }

    /** The same, the history having landed first: the live notice that follows is the one already shown. */
    @Test
    fun aNoticeInBothShowsOnceWhenTheHistoryLandsFirst() = runTest {
        val earlier = CompletableDeferred<List<ChatEvent>>()
        val session = ChatSession(source, catalog(), badges, backgroundScope, history = { earlier.await() })
        val sub = ChatEvent.Notice("Leo subscribed", null, sentAt = 1_000)
        session.open("luna", "1")
        runCurrent()

        earlier.complete(listOf(message("a", "one"), sub))
        runCurrent()
        events.send(sub)
        events.send(message("c", "three"))
        advanceTimeBy(151)

        assertEquals(listOf("a", "Leo subscribed", "c"), session.lines.value.map { it.notice?.systemText ?: it.id })
    }

    /** The history lands on an empty chat; the next live line's seq follows the history's last. */
    @Test
    fun historyBeforeAnyLiveLine() = runTest {
        val session = ChatSession(source, catalog(), badges, backgroundScope, history = {
            listOf(message("old1", "one"), message("old2", "two"))
        })
        session.open("luna", "1")
        runCurrent()
        assertEquals(listOf("old1", "old2"), session.lines.value.map { it.id })

        events.send(message("live1", "now"))
        advanceTimeBy(151)

        val seqs = session.lines.value.map { it.seq }
        assertEquals(listOf("old1", "old2", "live1"), session.lines.value.map { it.id })
        assertEquals((seqs.first()..seqs.first() + 2).toList(), seqs)
    }

    /** A history that fails (the service is down) is no history: the live chat goes on. */
    @Test
    fun aFailingHistoryKeepsTheLiveChat() = runTest {
        val session = ChatSession(source, catalog(), badges, backgroundScope, history = { throw java.io.IOException("down") })
        session.open("luna", "1")
        runCurrent()

        events.send(message("live1", "now"))
        advanceTimeBy(151)

        assertEquals(listOf("live1"), session.lines.value.map { it.id })
    }

    /** The history waits for the emotes and badges; the live lines do not wait for it. */
    @Test
    fun liveLinesFlowWhileHistoryWaits() = runTest {
        val gate = CompletableDeferred<Unit>()
        val session = ChatSession(source, catalog(Provider(gate, listOf(sourPls))), badges, backgroundScope, history = {
            listOf(message("old", "before"))
        })
        session.open("luna", "1")
        runCurrent()

        events.send(message("live1", "now"))
        advanceTimeBy(151)
        assertEquals(listOf("live1"), session.lines.value.map { it.id })

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("old", "live1"), session.lines.value.map { it.id })
    }

    /** The switch of an emote service rebuilds the lines there are: a closed chat has none. */
    @Test
    fun aClosedChatStaysEmptyWhenTheEmotesChange() = runTest {
        val session = ChatSession(source, catalog(Provider(list = listOf(sourPls))), badges, backgroundScope)
        assertEquals(false, session.isOpen)
        session.open("luna", "1")
        runCurrent()
        assertEquals(true, session.isOpen)
        events.send(message("1", "SourPls"))
        advanceTimeBy(151)
        assertEquals(1, session.lines.value.size)

        session.close()
        assertEquals(false, session.isOpen)
        session.setEmoteSources(emptySet())
        runCurrent()
        assertEquals(emptyList<ChatLine>(), session.lines.value)
    }
}
