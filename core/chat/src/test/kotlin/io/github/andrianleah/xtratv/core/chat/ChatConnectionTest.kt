package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class ChatConnectionTest {
    private val server = MockWebServer().apply { start() }
    private val url = server.url("/").toString().replace("http", "ws")

    /** A fake Twitch chat server: records frames per connection, sends what the test asks. */
    private val fakes = mutableListOf<FakeIrc>()

    private inner class FakeIrc(private val onOpen: (WebSocket) -> Unit = {}) : WebSocketListener() {
        init { fakes += this }
        val frames = LinkedBlockingQueue<String>()
        @Volatile var socket: WebSocket? = null
        override fun onOpen(webSocket: WebSocket, response: Response) { socket = webSocket; onOpen(webSocket) }
        override fun onMessage(webSocket: WebSocket, text: String) { frames += text }
        fun next(): String = frames.poll(5, TimeUnit.SECONDS) ?: error("no frame")
    }

    /** The fake server's sockets must close first, or MockWebServer waits for them on shutdown. */
    @After
    fun tearDown() {
        fakes.forEach { val _ = runCatching { it.socket?.close(1000, null) } }
        server.shutdown()
    }

    @Test
    fun handshakeAndPong() = runBlocking {
        val irc = FakeIrc { it.send("PING :tmi.twitch.tv\r\n") }
        server.enqueue(MockResponse().withWebSocketUpgrade(irc))
        val connection = ChatConnection(OkHttpClient(), url)

        val job = async(Dispatchers.IO) { withTimeout(5_000) { connection.events("luna").first() } }
        assertEquals("CAP REQ :twitch.tv/tags twitch.tv/commands", irc.next().trim())
        assertTrue(Regex("NICK justinfan\\d{4}").matches(irc.next().trim()))
        assertEquals("JOIN #luna", irc.next().trim())
        assertEquals("PONG :tmi.twitch.tv", irc.next().trim())
        irc.socket!!.send("@id=1 :u!u@u PRIVMSG #luna :hello\r\n")
        assertEquals("hello", (job.await() as ChatEvent.Message).text)
    }

    @Test
    fun reconnectsAfterDropAndOnReconnect() = runBlocking {
        val first = FakeIrc()
        val second = FakeIrc()
        val third = FakeIrc()
        listOf(first, second, third).forEach { server.enqueue(MockResponse().withWebSocketUpgrade(it)) }
        val connection = ChatConnection(OkHttpClient(), url, backoffMs = { 10L })

        val job = async(Dispatchers.IO) { withTimeout(10_000) { connection.events("luna").take(2).toList() } }
        repeat(3) { first.next() }
        first.socket!!.close(1001, "going away")
        repeat(2) { second.next() }
        assertEquals("JOIN #luna", second.next().trim())
        second.socket!!.send(":tmi.twitch.tv RECONNECT\r\n")
        repeat(2) { third.next() }
        assertEquals("JOIN #luna", third.next().trim())
        third.socket!!.send("@id=1 :u!u@u PRIVMSG #luna :one\r\n@id=2 :u!u@u PRIVMSG #luna :two\r\n")

        assertEquals(listOf("one", "two"), job.await().map { (it as ChatEvent.Message).text })
        assertEquals(null, second.frames.poll(200, TimeUnit.MILLISECONDS))
    }
}
