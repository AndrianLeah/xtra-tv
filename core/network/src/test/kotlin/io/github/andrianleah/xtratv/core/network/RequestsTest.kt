package io.github.andrianleah.xtratv.core.network

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** In real time: a test clock would say nothing of a thread that blocks. */
class RequestsTest {
    private val server = MockWebServer()
    private val http = OkHttpClient()
    private val request by lazy { Request.Builder().url(server.url("/")).build() }

    @Before fun setUp() = server.start()
    @After fun tearDown() = server.shutdown()

    @Test
    fun anAnswerIsReadWholeWhateverItsCode() = runBlocking {
        server.enqueue(MockResponse().setBody("hello"))
        server.enqueue(MockResponse().setResponseCode(404).setBody("gone"))

        val found = http.fetch(request)
        assertEquals(200 to "hello", found.code to found.text)
        assertTrue(found.ok)
        val missing = http.fetch(request)
        assertEquals(404 to "gone", missing.code to missing.text)
        assertFalse(missing.ok)
    }

    @Test
    fun aRequestThatFailsThrows() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertThrows(IOException::class.java) { runBlocking { http.fetch(request) } }
    }

    /** `execute()` would keep the coroutine for OkHttp's 10 s. */
    @Test
    fun aCancelledRequestEndsAtOnce() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val asking = launch(Dispatchers.IO) { val _ = http.fetch(request) }
        val _ = server.takeRequest()

        withTimeout(2_000) { asking.cancelAndJoin() }
        assertEquals("the call is given up too", 0, http.dispatcher.runningCalls().filterNot { it.isCanceled() }.size)
    }

    @Test
    fun aCancelledDownloadLetsGoOfTheReadThatWaits() = runBlocking {
        server.enqueue(MockResponse().setBody("x".repeat(100_000)).throttleBody(1_000, 30, TimeUnit.SECONDS))
        val reading = CountDownLatch(1)
        val download = launch(Dispatchers.IO) {
            http.stream(request) { response ->
                val input = response.body.byteStream()
                while (input.read() >= 0) reading.countDown()
            }
        }
        assertTrue(reading.await(5, TimeUnit.SECONDS))

        withTimeout(2_000) { download.cancelAndJoin() }
    }

    /** In an ad break every player type is asked for at once: none may wait for a place behind a slow one. */
    @Test
    fun manyRequestsToOneHostGoTogether() = runBlocking {
        val together = 16
        val arrived = CountDownLatch(together)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                arrived.countDown()
                return MockResponse().setBody(if (arrived.await(5, TimeUnit.SECONDS)) "all" else "alone")
            }
        }
        val app = appHttpClient()
        val answers = List(together) { async(Dispatchers.IO, CoroutineStart.UNDISPATCHED) { app.fetch(request).text } }.awaitAll()
        assertEquals(List(together) { "all" }, answers)
    }
}
