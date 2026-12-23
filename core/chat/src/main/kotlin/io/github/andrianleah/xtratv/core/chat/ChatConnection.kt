package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Read-only Twitch chat over IRC WebSocket, logged in anonymously as Xtra's `ChatReadWebSocket` does. The flow is
 * cold: it connects when collected, reconnects with backoff when the socket drops or Twitch sends RECONNECT, and
 * closes when the collector stops. A connection that dies without a word (the router restarted) is found by asking:
 * Twitch answers a WebSocket ping, sent every [pingMs], and one left unanswered until the next is a dropped socket.
 */
class ChatConnection(
    http: OkHttpClient,
    private val url: String = "wss://irc-ws.chat.twitch.tv",
    private val backoffMs: (attempt: Int) -> Long = { minOf(30_000L, 1_000L shl minOf(it, 5)) },
    private val nick: () -> String = { "justinfan" + Random.nextInt(1000, 10000) },
    pingMs: Long = 30_000,
    /** Time passing, which setting the clock does not change. */
    private val elapsedMs: () -> Long = { System.nanoTime() / 1_000_000 },
) : ChatEventSource {
    private val http = http.newBuilder().pingInterval(pingMs, TimeUnit.MILLISECONDS).build()

    override fun events(channelLogin: String): Flow<ChatEvent> = channelFlow {
        var attempt = 0
        while (isActive) {
            val openedAt = elapsedMs()
            val ended = CompletableDeferred<Unit>()
            val socket = http.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send("CAP REQ :twitch.tv/tags twitch.tv/commands")
                    webSocket.send("NICK ${nick()}")
                    webSocket.send("JOIN #$channelLogin")
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    for (raw in text.split("\r\n")) {
                        val line = IrcParser.parse(raw) ?: continue
                        when (line.command) {
                            "PING" -> webSocket.send("PONG" + raw.trimEnd('\r', '\n').removePrefix("PING"))
                            "RECONNECT" -> {
                                webSocket.close(1000, null)
                                ended.complete(Unit)
                            }
                            else -> IrcParser.event(line)?.let { trySend(it) }
                        }
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                    ended.complete(Unit)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    ended.complete(Unit)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    ended.complete(Unit)
                }
            })
            try {
                ended.await()
            } finally {
                socket.cancel()
            }
            // A connection that lasted a minute was healthy: start the backoff over.
            if (elapsedMs() - openedAt > 60_000L) attempt = 0
            delay(backoffMs(attempt))
            attempt++
        }
    }.buffer(Channel.UNLIMITED)
}
