package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

class EmoteCatalogTest {
    private fun emote(name: String, source: EmoteSource, url: String = "$source/$name") = Emote(name, url, false, false, source)

    private class FakeProvider(
        override val source: EmoteSource,
        override val priority: Int,
        private val global: List<Emote> = emptyList(),
        private val channel: List<Emote> = emptyList(),
        var fails: Boolean = false,
    ) : EmoteProvider {
        var asked = 0
        override suspend fun global(): List<Emote> { asked++; return if (fails) throw IOException("down") else global }
        override suspend fun channel(channelId: String) = if (fails) throw IOException("down") else channel
    }

    @Test
    fun channelWinsOverGlobal() = runTest {
        val catalog = EmoteCatalog(setOf(
            FakeProvider(EmoteSource.Bttv, 1, global = listOf(emote("EZ", EmoteSource.Bttv, "global"))),
            FakeProvider(EmoteSource.Ffz, 2, channel = listOf(emote("EZ", EmoteSource.Ffz, "channel"))),
        ))

        assertEquals("channel", catalog.load("1").find("EZ")?.url)
    }

    @Test
    fun priorityBreaksTies() = runTest {
        val catalog = EmoteCatalog(setOf(
            FakeProvider(EmoteSource.Ffz, 2, global = listOf(emote("LUL", EmoteSource.Ffz))),
            FakeProvider(EmoteSource.SevenTv, 0, global = listOf(emote("LUL", EmoteSource.SevenTv))),
            FakeProvider(EmoteSource.Bttv, 1, global = listOf(emote("LUL", EmoteSource.Bttv))),
        ))

        assertEquals(EmoteSource.SevenTv, catalog.load("1").find("LUL")?.source)
    }

    @Test
    fun aFailingProviderDoesNotStopTheOthers() = runTest {
        val catalog = EmoteCatalog(setOf(
            FakeProvider(EmoteSource.SevenTv, 0, fails = true),
            FakeProvider(EmoteSource.Bttv, 1, global = listOf(emote("SourPls", EmoteSource.Bttv))),
        ))

        assertEquals(EmoteSource.Bttv, catalog.load("1").find("SourPls")?.source)
    }

    /** In real time, with a real request: the slow service is left out when the limit ends, not when it answers. */
    @Test
    fun aServiceThatNeverAnswersDoesNotHoldTheOthers() = runBlocking {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE)
        }
        val http = OkHttpClient()
        val silent = object : EmoteProvider {
            override val source = EmoteSource.SevenTv
            override val priority = 0
            override suspend fun global(): List<Emote> = http.getText(server.url("/global").toString()).let { emptyList() }
            override suspend fun channel(channelId: String): List<Emote> = http.getText(server.url("/channel").toString()).let { emptyList() }
        }
        val catalog = EmoteCatalog(setOf(silent, FakeProvider(EmoteSource.Bttv, 1, global = listOf(emote("SourPls", EmoteSource.Bttv)))), limitMs = 300)

        val emotes = withTimeout(3_000) { catalog.load("1") }
        assertEquals(EmoteSource.Bttv, emotes.find("SourPls")?.source)
        server.shutdown()
    }

    /** Thousands of emotes to decode and sort: never on the thread that asks, which is the screen's. */
    @Test
    fun theEmotesAreLoadedInTheBackground() = runTest {
        val threads = mutableListOf<CoroutineContext>()
        val background = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
        }
        val provider = object : EmoteProvider {
            override val source = EmoteSource.Bttv
            override val priority = 1
            override suspend fun global(): List<Emote> { threads += currentCoroutineContext()[ContinuationInterceptor]!!; return emptyList() }
            override suspend fun channel(channelId: String): List<Emote> { threads += currentCoroutineContext()[ContinuationInterceptor]!!; return emptyList() }
        }
        EmoteCatalog(setOf(provider), background = background).load("1")
        assertEquals(listOf<CoroutineContext>(background, background), threads)
    }

    /** The same for every channel: from one stream to the next only the channel's own are asked for. */
    @Test
    fun theGlobalEmotesAreKeptForTwoHours() = runTest {
        val bttv = FakeProvider(EmoteSource.Bttv, 1, global = listOf(emote("SourPls", EmoteSource.Bttv)))
        var passed = 0L
        val catalog = EmoteCatalog(setOf(bttv), background = EmptyCoroutineContext, elapsedMs = { passed })
        repeat(3) { assertEquals(EmoteSource.Bttv, catalog.load("$it").find("SourPls")?.source) }
        assertEquals(1, bttv.asked)

        passed = 2 * 3_600_000L
        val _ = catalog.load("1")
        assertEquals(2, bttv.asked)
    }

    @Test
    fun aServiceThatWasDownIsAskedAgain() = runTest {
        val bttv = FakeProvider(EmoteSource.Bttv, 1, global = listOf(emote("SourPls", EmoteSource.Bttv)), fails = true)
        val catalog = EmoteCatalog(setOf(bttv), background = EmptyCoroutineContext)
        assertEquals(null, catalog.load("1").find("SourPls"))
        bttv.fails = false
        assertEquals(EmoteSource.Bttv, catalog.load("2").find("SourPls")?.source)
    }
}
