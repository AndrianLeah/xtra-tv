package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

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
        /** While it is up, this server reads nothing more, and so answers no ping: a router that restarted. */
        @Volatile var deaf: CountDownLatch? = null
        override fun onMessage(webSocket: WebSocket, text: String) { frames += text; deaf?.await() }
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

    /** No close and no failure: only the ping left without an answer says that the connection is gone. */
    @Test
    fun aConnectionThatDiesInSilenceIsMadeAgain() = runBlocking {
        val gone = CountDownLatch(1)
        val first = FakeIrc().apply { deaf = gone }
        val second = FakeIrc()
        listOf(first, second).forEach { server.enqueue(MockResponse().withWebSocketUpgrade(it)) }
        val connection = ChatConnection(OkHttpClient(), url, backoffMs = { 10L }, pingMs = 200)

        val job = launch(Dispatchers.IO) { connection.events("luna").collect { } }
        try {
            repeat(2) { second.next() }
            assertEquals("JOIN #luna", second.next().trim())
        } finally {
            gone.countDown()
            job.cancelAndJoin()
        }
    }

    /** By the time that passes, not by the clock, which a TV may set hours ahead while it plays. */
    @Test
    fun aConnectionThatLastedAMinuteStartsTheWaitsOver() = runBlocking {
        val fakes = List(4) { FakeIrc() }
        fakes.forEach { server.enqueue(MockResponse().withWebSocketUpgrade(it)) }
        val passed = AtomicLong()
        val waits = CopyOnWriteArrayList<Int>()
        val connection = ChatConnection(OkHttpClient(), url, backoffMs = { waits += it; 10L }, elapsedMs = passed::get)

        val job = launch(Dispatchers.IO) { connection.events("luna").collect { } }
        fakes.forEachIndexed { i, irc ->
            repeat(3) { irc.next() }
            if (i == 2) passed.addAndGet(60_001)
            if (i < 3) irc.socket!!.close(1001, "going away")
        }
        job.cancelAndJoin()
        assertEquals(listOf(0, 1, 0), waits)
    }
}
