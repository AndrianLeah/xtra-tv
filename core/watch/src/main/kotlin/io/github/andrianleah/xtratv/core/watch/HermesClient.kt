package io.github.andrianleah.xtratv.core.watch

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.time.Instant
import java.util.UUID

/**
 * Twitch's Hermes socket, ported from the original Xtra (`util/chat/HermesWebSocket.kt` and its reconnect loop): the
 * channel's polls and predictions, and the person's channel points topic once their token is accepted. The token goes
 * in the authenticate frame only, never in the address.
 */
class HermesClient(
    private val http: OkHttpClient,
    private val clientId: String,
    private val url: String = "wss://hermes.twitch.tv/v1",
    private val delay: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) },
    /** Twitch's answers (connections, sign-in, subscriptions), for logcat; never the token. */
    private val log: (String) -> Unit = {},
) : HermesEvents {
    /** Cold: collecting opens the socket and keeps it open (reconnecting as Twitch asks); cancelling closes it. */
    override fun events(channelId: String, userId: String?, token: String?, topics: Set<HermesTopic>): Flow<HermesEvent> {
        val public = buildList {
            if (HermesTopic.Polls in topics) add("polls.$channelId")
            if (HermesTopic.Predictions in topics) add("predictions-channel-v1.$channelId")
            if (HermesTopic.Raid in topics) add("raid.$channelId")
        }
        val signedIn = !userId.isNullOrBlank() && !token.isNullOrBlank()
        val private = if (HermesTopic.Points in topics && signedIn) listOf("community-points-user-v1.$userId") else emptyList()
        if (public.isEmpty() && private.isEmpty()) return emptyFlow()
        return channelFlow {
            val session = Session(channelId, public, private, token)
            var failures = 0
            var everWelcomed = false
            while (isActive) {
                val end = session.run(this, reconnected = everWelcomed)
                // A socket that opens and closes with no welcome is a refusal too.
                if (end.welcomed) {
                    failures = 0
                    everWelcomed = true
                } else {
                    failures++
                }
                // Twitch refusing too often, or twenty failures in a row: a slow poll, never a stop (a success starts over).
                delay(if (end.httpCode == 429 || failures >= MAX_ATTEMPTS) SLOW_RETRY_MS else 1_000)
            }
        }
    }

    private class End(val welcomed: Boolean, val httpCode: Int? = null)

    private sealed interface Frame {
        data object Opened : Frame
        data class Text(val text: String) : Frame
        data class Closed(val httpCode: Int?, val cause: String? = null) : Frame
    }

    private inner class Session(private val channelId: String, private val public: List<String>, private val private: List<String>, private val token: String?) {
        /** Frame ids seen lately, to drop repeats. */
        private val seen = LinkedHashSet<String>()

        /** One socket, from opening until it closes, goes silent or Twitch asks for a new one. */
        suspend fun run(out: ProducerScope<HermesEvent>, reconnected: Boolean): End {
            val incoming = Channel<Frame>(Channel.UNLIMITED)
            val socket = http.newWebSocket(Request.Builder().url("$url?clientId=$clientId").build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) { incoming.trySend(Frame.Opened) }
                override fun onMessage(webSocket: WebSocket, text: String) { incoming.trySend(Frame.Text(text)) }
                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { incoming.trySend(Frame.Closed(null)) }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { incoming.trySend(Frame.Closed(response?.code, t.toString())) }
            })
            val topics = mutableMapOf<String, String>()
            var welcomed = false
            var timeoutMs = FIRST_TIMEOUT_MS
            try {
                while (true) {
                    val frame = withTimeoutOrNull(timeoutMs) { incoming.receive() } ?: return End(welcomed).also { log("silent for $timeoutMs ms") }
                    when (frame) {
                        Frame.Opened -> log("connected")
                        is Frame.Closed -> return End(welcomed, frame.httpCode).also { log("closed (${listOfNotNull(frame.httpCode, frame.cause).joinToString().ifEmpty { "by Twitch" }})") }
                        is Frame.Text -> {
                            val message = parseObject(frame.text) ?: continue
                            val id = message.text("id")
                            if (id != null && !seen.add(id)) continue
                            if (seen.size > MAX_SEEN) seen.remove(seen.first())
                            when (message.text("type")) {
                                "welcome" -> {
                                    welcomed = true
                                    message.obj("welcome")?.long("keepaliveSec")?.takeIf { it > 0 }?.let { timeoutMs = it * 1_000 }
                                    if (reconnected) out.send(HermesEvent.Reconnected)
                                    if (private.isNotEmpty()) socket.send(authenticate(token!!))
                                    public.forEach { socket.send(subscribe(it, topics)) }
                                }
                                "authenticateResponse" -> {
                                    val answer = message.obj("authenticateResponse")
                                    val result = answer?.text("result")
                                    log("authenticate: $result ${answer?.text("errorCode", "error").orEmpty()}".trim())
                                    if (result.equals("ok", ignoreCase = true)) private.forEach { if (it !in topics.values) socket.send(subscribe(it, topics)) }
                                }
                                "subscribeResponse" -> {
                                    val answer = message.obj("subscribeResponse")
                                    val topic = (answer?.obj("subscription")?.text("id") ?: message.text("parentId"))?.let(topics::get)
                                    log("subscribe ${topic ?: "?"}: ${answer?.text("result")} ${answer?.text("errorCode", "error").orEmpty()}".trim())
                                }
                                "authenticated" -> private.forEach { if (it !in topics.values) socket.send(subscribe(it, topics)) }
                                "notification" -> {
                                    val notification = message.obj("notification") ?: continue
                                    val topic = notification.obj("subscription")?.text("id")?.let(topics::get) ?: continue
                                    val pubsub = notification.text("pubsub") ?: continue
                                    event(topic, pubsub)?.let { out.send(it) }
                                }
                                "reconnect" -> return End(welcomed).also { log("asked to reconnect") }
                            }
                        }
                    }
                }
            } finally {
                socket.cancel()
                incoming.close()
            }
        }

        private fun event(topic: String, pubsub: String): HermesEvent? = when {
            topic.startsWith("polls.") -> PollParser.fromHermes(pubsub)?.let { HermesEvent.PollUpdate(it.copy(channelId = it.channelId ?: channelId)) }
            topic.startsWith("predictions-channel-v1.") ->
                PredictionParser.fromHermes(pubsub)?.let { HermesEvent.PredictionUpdate(it.copy(channelId = it.channelId ?: channelId)) }
            topic.startsWith("raid.") -> RaidParser.fromHermes(pubsub)
            topic.startsWith("community-points-user-v1.") -> points(pubsub)
            else -> null
        }

        /** `claim-available` and `points-earned`, with the field paths the original reads (`PubSubUtils`). */
        private fun points(pubsub: String): HermesEvent? {
            val root = parseObject(pubsub) ?: return null
            val data = root.obj("data") ?: root
            return when (root.text("type")?.lowercase()) {
                "claim-available" -> {
                    val claim = data.obj("claim") ?: root.obj("claim") ?: return null
                    HermesEvent.ClaimAvailable(claim.text("id") ?: return null, claim.text("channel_id", "channelId"), claim.text("user_id", "userId"))
                }
                "points-earned" -> {
                    val gain = data.obj("point_gain", "pointGain", "points_earned") ?: data
                    val points = gain.long("total_points", "points", "amount", "points_earned", "points_gained", "value") ?: return null
                    HermesEvent.PointsEarned(points.toInt(), data.text("channel_id", "channelId") ?: gain.text("channel_id", "channelId"))
                }
                else -> null
            }
        }
    }

    private fun authenticate(token: String): String = buildJsonObject {
        put("id", newId())
        put("type", "authenticate")
        putJsonObject("authenticate") { put("token", token) }
        put("timestamp", Instant.now().toString())
    }.toString()

    private fun subscribe(topic: String, topics: MutableMap<String, String>): String {
        val subscription = newId()
        topics[subscription] = topic
        return buildJsonObject {
            put("type", "subscribe")
            put("id", newId())
            putJsonObject("subscribe") {
                put("id", subscription)
                put("type", "pubsub")
                putJsonObject("pubsub") { put("topic", topic) }
            }
            put("timestamp", Instant.now().toString())
        }.toString()
    }

    private fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(21)

    private companion object {
        /** Until Twitch says welcome (and its keepalive), as the original waits. */
        const val FIRST_TIMEOUT_MS = 15_000L
        const val MAX_ATTEMPTS = 20
        const val SLOW_RETRY_MS = 60_000L
        const val MAX_SEEN = 200
    }
}
