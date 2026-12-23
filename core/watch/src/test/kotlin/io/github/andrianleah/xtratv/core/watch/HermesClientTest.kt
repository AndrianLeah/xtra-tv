package io.github.andrianleah.xtratv.core.watch

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Hermes as Twitch runs it (frames as the original Xtra reads them), served by MockWebServer. Real time: sockets do not run on virtual time. */
class HermesClientTest {
    private val server = MockWebServer()

    /** One fake Hermes connection: says welcome, answers authenticate with [authResult], records what the app sends. */
    private inner class Hermes(private val keepaliveSec: Int = 10, private val authResult: String = "ok") : WebSocketListener() {
        val frames = LinkedBlockingQueue<JsonObject>()
        lateinit var socket: WebSocket
        val subscriptions = mutableMapOf<String, String>()

        override fun onOpen(webSocket: WebSocket, response: Response) {
            socket = webSocket
            webSocket.send("""{"id":"w-${System.nanoTime()}","type":"welcome","welcome":{"keepaliveSec":$keepaliveSec,"sessionId":"s1"},"timestamp":"2026-12-14T18:00:00Z"}""")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val frame = Json.parseToJsonElement(text).jsonObject
            when (frame.string("type")) {
                "authenticate" -> webSocket.send(
                    """{"id":"a-${System.nanoTime()}","type":"authenticateResponse","parentId":"${frame.string("id")}","authenticateResponse":{"result":"$authResult"}}""",
                )
                "subscribe" -> {
                    val sub = frame["subscribe"]!!.jsonObject
                    subscriptions[sub["pubsub"]!!.jsonObject.string("topic")!!] = sub.string("id")!!
                }
            }
            // Queued last: a test that sees a subscribe frame can notify its topic at once.
            frames.add(frame)
        }

        fun next(): JsonObject = requireNotNull(frames.poll(5, TimeUnit.SECONDS)) { "the app sent nothing" }

        /** Frames the app sends within [ms]. */
        fun sentWithin(ms: Long): List<JsonObject> {
            Thread.sleep(ms)
            return generateSequence { frames.poll() }.toList()
        }

        /** Waits for the subscribe frame of [topic] and returns its topics so far. */
        fun awaitTopic(topic: String): List<String> {
            val seen = mutableListOf<String>()
            while (topic !in seen) next().topic()?.let { seen += it }
            return seen
        }

        fun notify(topic: String, pubsub: String, id: String = "n-${System.nanoTime()}") {
            val frame = buildJsonObject {
                put("id", id)
                put("type", "notification")
                putJsonObject("notification") {
                    putJsonObject("subscription") { put("id", subscriptions.getValue(topic)) }
                    put("type", "pubsub")
                    put("pubsub", pubsub)
                }
                put("timestamp", "2026-12-14T18:00:01Z")
            }
            socket.send(frame.toString())
        }
    }

    private fun JsonObject.string(key: String) = this[key]?.jsonPrimitive?.content

    private fun JsonObject.topic(): String? =
        if (string("type") == "subscribe") this["subscribe"]!!.jsonObject["pubsub"]!!.jsonObject.string("topic") else null

    private fun connect(hermes: Hermes): Hermes = hermes.also { server.enqueue(MockResponse().withWebSocketUpgrade(it)) }

    private val client by lazy { HermesClient(OkHttpClient(), clientId = "tvclient", url = server.url("/v1").toString(), delay = {}) }

    private val scope = CoroutineScope(Dispatchers.IO)

    private fun collect(userId: String? = "7", token: String? = "secret-token", topics: Set<HermesTopic> = HermesTopic.entries.toSet(), channelId: String = "42"): Pair<Job, Channel<HermesEvent>> {
        val events = Channel<HermesEvent>(Channel.UNLIMITED)
        val job = scope.launch { client.events(channelId, userId, token, topics).collect { events.send(it) } }
        return job to events
    }

    private fun Channel<HermesEvent>.await(): HermesEvent = runBlocking { withTimeout(5_000) { receive() } }

    @Before fun setUp() = server.start()

    @After
    fun tearDown() {
        scope.coroutineContext[Job]?.cancel()
        server.shutdown()
    }

    @Test
    fun subscribesToTheChannelTopics() {
        val hermes = connect(Hermes())
        collect(token = null, topics = setOf(HermesTopic.Polls, HermesTopic.Predictions))
        val subscribes = listOf(hermes.next(), hermes.next())

        assertEquals(setOf("polls.42", "predictions-channel-v1.42"), subscribes.mapNotNull { it.topic() }.toSet())
        val ids = subscribes.flatMap { listOf(it.string("id"), it["subscribe"]!!.jsonObject.string("id")) }
        assertEquals("every request and subscription has its own id", 4, ids.toSet().size)
        assertTrue(ids.all { it!!.length == 21 })
    }

    @Test
    fun authenticatesBeforePrivateTopics() {
        val hermes = connect(Hermes())
        collect()

        val auth = hermes.next()
        assertEquals("authenticate", auth.string("type"))
        assertEquals("secret-token", auth["authenticate"]!!.jsonObject.string("token"))
        val topics = hermes.awaitTopic("community-points-user-v1.7")
        assertEquals("the private topic comes after the channel's, once signed in", "community-points-user-v1.7", topics.last())
    }

    @Test
    fun aRejectedSignInSendsNoPrivateTopic() {
        val hermes = connect(Hermes(authResult = "error"))
        collect(topics = setOf(HermesTopic.Polls, HermesTopic.Predictions, HermesTopic.Points))

        val sent = hermes.sentWithin(1_000).mapNotNull { it.topic() }
        assertEquals(setOf("polls.42", "predictions-channel-v1.42"), sent.toSet())
    }

    @Test
    fun aClaimIsAnEvent() {
        val hermes = connect(Hermes())
        val (_, events) = collect()
        hermes.awaitTopic("community-points-user-v1.7")

        hermes.notify("community-points-user-v1.7", """{"type":"claim-available","data":{"claim":{"id":"c1","channel_id":"42","user_id":"7"}}}""")
        assertEquals(HermesEvent.ClaimAvailable("c1", "42", "7"), events.await())

        hermes.notify(
            "community-points-user-v1.7",
            """{"type":"points-earned","data":{"channel_id":"42","point_gain":{"user_id":"7","channel_id":"42","total_points":60,"reason_code":"CLAIM"}}}""",
        )
        assertEquals(HermesEvent.PointsEarned(60, "42"), events.await())
    }

    @Test
    fun pollsAndPredictionsAreParsed() {
        val hermes = connect(Hermes())
        val (_, events) = collect(token = null, topics = setOf(HermesTopic.Polls, HermesTopic.Predictions))
        hermes.awaitTopic("predictions-channel-v1.42").let { if ("polls.42" !in it) hermes.awaitTopic("polls.42") }

        hermes.notify("polls.42", """{"type":"POLL_CREATE","data":{"poll":{"poll_id":"p1","title":"Next game?","status":"ACTIVE","choices":[{"choice_id":"c1","title":"Chess","votes":{"total":2}}]}}}""")
        val poll = (events.await() as HermesEvent.PollUpdate).poll
        assertEquals("p1", poll.id)
        assertEquals("the channel comes from the topic when the message has none", "42", poll.channelId)

        hermes.notify("predictions-channel-v1.42", """{"type":"event-created","data":{"event":{"id":"e1","channel_id":"42","title":"Win?","status":"ACTIVE","outcomes":[]}}}""")
        assertEquals("e1", (events.await() as HermesEvent.PredictionUpdate).prediction.id)
    }

    @Test
    fun duplicateFramesAreDropped() {
        val hermes = connect(Hermes())
        val (_, events) = collect()
        hermes.awaitTopic("community-points-user-v1.7")
        val claim = """{"type":"claim-available","data":{"claim":{"id":"c1","channel_id":"42","user_id":"7"}}}"""

        hermes.notify("community-points-user-v1.7", claim, id = "same")
        hermes.notify("community-points-user-v1.7", claim, id = "same")
        hermes.notify("community-points-user-v1.7", claim.replace("c1", "c2"), id = "other")

        assertEquals("c1", (events.await() as HermesEvent.ClaimAvailable).claimId)
        assertEquals("c2", (events.await() as HermesEvent.ClaimAvailable).claimId)
    }

    @Test
    fun aReconnectSubscribesAgain() {
        val first = connect(Hermes())
        val second = connect(Hermes())
        val (_, events) = collect()
        first.awaitTopic("community-points-user-v1.7")

        first.socket.send("""{"id":"r1","type":"reconnect","reconnect":{"url":"wss://elsewhere"}}""")

        assertEquals(HermesEvent.Reconnected, events.await())
        assertEquals("authenticate", second.next().string("type"))
        assertTrue(second.awaitTopic("community-points-user-v1.7").isNotEmpty())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun silenceReconnects() {
        val first = connect(Hermes(keepaliveSec = 1))
        val second = connect(Hermes())
        val (_, events) = collect(token = null, topics = setOf(HermesTopic.Polls))
        first.awaitTopic("polls.42")

        assertEquals("no frame for a keepalive's time: a new socket", HermesEvent.Reconnected, events.await())
        assertEquals("polls.42", second.next().topic())
    }

    @Test
    fun subscribesToTheRaidTopicWithoutSigningIn() {
        val hermes = connect(Hermes())
        collect(userId = null, token = null, topics = setOf(HermesTopic.Raid), channelId = "1001")

        val sent = hermes.sentWithin(1_000)
        assertEquals(setOf("raid.1001"), sent.mapNotNull { it.topic() }.toSet())
        assertFalse(sent.any { it.string("type") == "authenticate" })
    }

    @Test
    fun raidMessagesBecomeEvents() {
        val hermes = connect(Hermes())
        val (_, events) = collect(userId = null, token = null, topics = setOf(HermesTopic.Raid), channelId = "1001")
        hermes.awaitTopic("raid.1001")

        hermes.notify("raid.1001", fixture("raid_update.json"))
        assertTrue(events.await() is HermesEvent.RaidUpdate)
        hermes.notify("raid.1001", fixture("raid_go.json"))
        assertTrue(events.await() is HermesEvent.RaidGo)
        hermes.notify("raid.1001", fixture("raid_cancel.json"))
        assertEquals(HermesEvent.RaidCancel("6f1d2c3a-0000-4000-8000-00000000r001"), events.await())
    }

    @Test
    fun noTopicNoPrivateWithoutAToken() {
        val hermes = connect(Hermes())
        collect(token = null, topics = setOf(HermesTopic.Polls, HermesTopic.Predictions, HermesTopic.Points))

        val sent = hermes.sentWithin(1_000)
        assertFalse(sent.any { it.string("type") == "authenticate" })
        assertEquals(setOf("polls.42", "predictions-channel-v1.42"), sent.mapNotNull { it.topic() }.toSet())
    }

    @Test
    fun answersAreLoggedWithoutTheToken() {
        val logs = java.util.concurrent.CopyOnWriteArrayList<String>()
        val hermes = connect(Hermes(authResult = "error"))
        val logged = HermesClient(OkHttpClient(), clientId = "tvclient", url = server.url("/v1").toString(), delay = {}, log = { logs += it })
        scope.launch { logged.events("42", "7", "secret-token", HermesTopic.entries.toSet()).collect {} }
        hermes.sentWithin(1_000)

        assertTrue(logs.toString(), logs.any { it.contains("authenticate") && it.contains("error") })
        assertFalse(logs.toString(), logs.any { it.contains("secret-token") })
    }

    @Test
    fun aFailedConnectionIsLoggedWithItsCause() {
        val logs = java.util.concurrent.CopyOnWriteArrayList<String>()
        val url = server.url("/v1").toString()
        server.shutdown()
        val logged = HermesClient(OkHttpClient(), clientId = "tvclient", url = url, delay = {}, log = { logs += it })
        scope.launch { logged.events("42", null, null, setOf(HermesTopic.Polls)).collect {} }
        fun logged() = logs.any { it.startsWith("closed") && it.contains("Exception") }
        val until = System.currentTimeMillis() + 10_000
        while (!logged() && System.currentTimeMillis() < until) Thread.sleep(10)

        assertTrue(logs.toString(), logged())
    }

    @Test
    fun theTokenIsNeverInTheUrl() {
        connect(Hermes())
        collect()

        val request = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertEquals("/v1?clientId=tvclient", request.path)
        assertNull(request.getHeader("Authorization"))
        assertNotEquals(-1, request.path!!.indexOf("clientId"))
        assertFalse(request.path!!.contains("secret-token"))
    }

    /** The wait before each new attempt, as the client asks for it (the test's delay answers at once: virtual time). */
    private fun waitsOf(failures: Int, thenOpens: Boolean): Pair<List<Long>, Job> {
        repeat(failures) { server.enqueue(MockResponse().setResponseCode(500)) }
        if (thenOpens) server.enqueue(closesAfter { it.send("""{"id":"w-1","type":"welcome","welcome":{"keepaliveSec":10}}""") })
        return waitsUntil(failures + if (thenOpens) 1 else 0)
    }

    /** A connection that opens, does [first] and closes. */
    private fun closesAfter(first: (WebSocket) -> Unit) = MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) { first(webSocket); webSocket.close(1000, null) }
    })

    private fun waitsUntil(wanted: Int): Pair<List<Long>, Job> {
        val waits = java.util.concurrent.CopyOnWriteArrayList<Long>()
        val patient = HermesClient(OkHttpClient(), clientId = "tvclient", url = server.url("/v1").toString(), delay = { waits += it })
        val job = scope.launch { patient.events("42", null, null, setOf(HermesTopic.Polls)).collect {} }
        val until = System.currentTimeMillis() + 10_000
        while (waits.size < wanted && System.currentTimeMillis() < until) Thread.sleep(10)
        return waits to job
    }

    @Test
    fun afterTwentyFailuresItKeepsTryingEveryMinute() {
        val (waits, job) = waitsOf(failures = 23, thenOpens = false)

        assertTrue("still trying after twenty failures", job.isActive)
        assertEquals(List(19) { 1_000L } + List(4) { 60_000L }, waits.take(23))
    }

    @Test
    fun aSuccessAfterTheLongWaitsGoesBackToTheNormalSchedule() {
        val (waits, job) = waitsOf(failures = 22, thenOpens = true)

        assertTrue(job.isActive)
        assertEquals(List(19) { 1_000L } + List(3) { 60_000L } + 1_000L, waits.take(23))
    }

    /** A server that takes the socket and closes it without its welcome refuses, as one that answers 500: not once a second for ever. */
    @Test
    fun aSocketWithoutAWelcomeIsAFailure() {
        repeat(22) { server.enqueue(closesAfter { }) }
        val (waits, job) = waitsUntil(22)

        assertTrue(job.isActive)
        assertEquals(List(19) { 1_000L } + List(3) { 60_000L }, waits.take(22))
    }
}
