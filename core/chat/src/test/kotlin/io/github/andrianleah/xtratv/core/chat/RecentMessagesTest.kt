package io.github.andrianleah.xtratv.core.chat

import io.github.andrianleah.xtratv.core.twitch.BadgeRef
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.coroutines.CoroutineContext

class RecentMessagesTest {
    private val server = MockWebServer().apply { start() }
    private val http = OkHttpClient()
    private val history = RecentMessages(http, server.url("/"))

    @After
    fun tearDown() = server.shutdown()

    /** The service's answer (`get_recent_messages.rs`): the raw IRC lines, and an error code when it has none. */
    private fun answer(vararg lines: String, errorCode: String? = null) = MockResponse().setBody(
        buildJsonObject {
            putJsonArray("messages") { lines.forEach { add(it) } }
            if (errorCode == null) put("error", JsonNull) else put("error", "The bot is currently not joined to this channel")
            put("error_code", errorCode)
        }.toString(),
    )

    @Test
    fun asksTheLast100WithoutModeration() = runTest {
        server.enqueue(answer())

        history.recent("luna")

        val request = server.takeRequest()
        assertEquals("/api/v2/recent-messages/luna?limit=100&hide_moderated_messages=true&hide_moderation_messages=true", request.path)
        assertEquals("GET", request.method)
        assertNull("the account's token never goes to this service", request.getHeader("Authorization"))
    }

    @Test
    fun readsMessagesAndNotices() = runTest {
        server.enqueue(
            answer(
                "@badge-info=;badges=subscriber/0;color=#FF4500;display-name=Luna;emotes=25:6-10;historical=1;id=m1;" +
                    "rm-received-ts=1765900000123;room-id=1;tmi-sent-ts=1765900000100;user-id=2 " +
                    ":luna!luna@luna.tmi.twitch.tv PRIVMSG #luna :hello Kappa",
                "@badges=;color=;display-name=Leo;emotes=;historical=1;id=n1;login=leo;msg-id=sub;rm-received-ts=1765900001123;" +
                    "room-id=1;system-msg=Leo\\ssubscribed\\sat\\sTier\\s1.;tmi-sent-ts=1765900001100;user-id=3 " +
                    ":tmi.twitch.tv USERNOTICE #luna",
                "@emote-only=0;followers-only=-1;historical=1;r9k=0;rm-received-ts=1765900002123;room-id=1;slow=0;subs-only=0 " +
                    ":tmi.twitch.tv ROOMSTATE #luna",
                "@historical=1;login=luna;rm-received-ts=1765900003123;room-id=1;target-msg-id=m1;tmi-sent-ts=1765900003100 " +
                    ":tmi.twitch.tv CLEARMSG #luna :hello Kappa",
            ),
        )

        val events = history.recent("luna")

        assertEquals(2, events.size)
        assertEquals(
            ChatEvent.Message("m1", "luna", "Luna", "#FF4500", listOf(BadgeRef("subscriber", "0")), "hello Kappa", listOf(TwitchEmoteRange("25", 6, 10)), false, 1765900000100),
            events[0],
        )
        assertEquals(ChatEvent.Notice("Leo subscribed at Tier 1.", null, emptyList(), 1765900001100), events[1])
    }

    @Test
    fun aFailureIsNoHistory() = runTest {
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"messages":[],"error":"Internal error","error_code":"internal_server_error"}"""))
        assertEquals(emptyList<ChatEvent>(), history.recent("luna"))

        server.enqueue(MockResponse().setBody("<html>not json</html>"))
        assertEquals(emptyList<ChatEvent>(), history.recent("luna"))

        server.enqueue(answer(errorCode = "channel_not_joined"))
        assertEquals(emptyList<ChatEvent>(), history.recent("luna"))
    }

    /** Decoding the answer is work for the IO pool, not the screen's thread: the answer is read on the dispatcher given. */
    @Test
    fun theAnswerIsDecodedOnTheIoDispatcher() = runTest {
        var dispatched = 0
        val counting = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched++
                block.run()
            }
        }
        server.enqueue(answer("@badge-info=;badges=;color=#FF4500;display-name=Luna;emotes=;historical=1;id=m1;rm-received-ts=1765900000123;room-id=1;tmi-sent-ts=1765900000100;user-id=2 :luna!luna@luna.tmi.twitch.tv PRIVMSG #luna :hi"))

        val events = RecentMessages(http, server.url("/"), counting).recent("luna")

        assertEquals(1, events.size)
        assertEquals(true, dispatched > 0)
    }
}
