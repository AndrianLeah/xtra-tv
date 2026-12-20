package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class ProvidersTest {
    private fun fixture(name: String) = javaClass.getResource("/emotes/$name")!!.readText()

    private val server = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when (request.path) {
                "/3/cached/emotes/global" -> MockResponse().setBody(fixture("bttv_global.json"))
                "/3/cached/users/twitch/26490481" -> MockResponse().setBody(fixture("bttv_user.json"))
                "/v3/emote-sets/global" -> MockResponse().setBody(fixture("7tv_global.json"))
                "/v3/users/twitch/71092938" -> MockResponse().setBody(fixture("7tv_user.json"))
                "/v1/set/global" -> MockResponse().setBody(fixture("ffz_global.json"))
                "/v1/room/id/71092938" -> MockResponse().setBody(fixture("ffz_room.json"))
                else -> MockResponse().setResponseCode(404).setBody("""{"message":"not found"}""")
            }
        }
        start()
    }
    private val http = OkHttpClient()

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun bttvParsesGlobalAndChannel() = runTest {
        val bttv = BttvProvider(http, server.url("/"))

        val global = bttv.global()
        assertEquals(
            Emote(":tf:", "https://cdn.betterttv.net/emote/54fa8f1401e468494b85b537/2x", false, false, EmoteSource.Bttv),
            global.first { it.name == ":tf:" },
        )
        assertEquals(true, global.first { it.name == "SourPls" }.animated)
        assertEquals(true, global.first { it.name == "cvHazmat" }.zeroWidth)
        assertEquals(listOf("sumClap", "sumHYPERSmash", "EZ"), bttv.channel("26490481").map { it.name })
    }

    @Test
    fun sevenTvParsesSets() = runTest {
        val stv = SevenTvProvider(http, server.url("/"))

        val global = stv.global()
        assertEquals(
            Emote("gachiGASM", "https://cdn.7tv.app/emote/01FAKVAFMR0002EV4FV3363QF2/2x.webp", false, false, EmoteSource.SevenTv),
            global.first { it.name == "gachiGASM" },
        )
        assertEquals(true, global.first { it.name == "GuitarTime" }.animated)
        assertEquals(true, global.first { it.name == "SteerR" }.zeroWidth)
        assertEquals(listOf("peepoClap", "D:"), stv.channel("71092938").map { it.name })
    }

    @Test
    fun ffzParsesSets() = runTest {
        val ffz = FfzProvider(http, server.url("/"))

        val global = ffz.global()
        assertEquals(listOf("ZrehplaR", "YooHoo", "ffzW", "ffzX", "ffzY", "ffzCursed", "ffzNoFlags", "ffzZeroFlags"), global.map { it.name })
        assertEquals("https://cdn.frankerfacez.com/emote/9/2", global.first().url)
        assertEquals(listOf("https://cdn.frankerfacez.com/emote/246878/2"), ffz.channel("71092938").map { it.url })
    }

    @Test
    fun theEffectsSetGivesModifiers() = runTest {
        val global = FfzProvider(http, server.url("/")).global().associateBy { it.name }

        assertEquals(3, global.getValue("ffzX").modifierFlags)
        assertEquals(9, global.getValue("ffzW").modifierFlags)
        assertEquals(5, global.getValue("ffzY").modifierFlags)
        assertEquals(16385, global.getValue("ffzCursed").modifierFlags)
        assertEquals(0, global.getValue("YooHoo").modifierFlags)
    }

    /**
     * A modifier with no flags (missing or 0) still changes the emote before it, so it is HIDDEN, never drawn as a picture.
     * thiscallnet draws it; the spec says never.
     */
    @Test
    fun aModifierWithoutFlagsIsHiddenNotDrawn() = runTest {
        val global = FfzProvider(http, server.url("/")).global().associateBy { it.name }

        assertEquals(FfzEffects.HIDDEN, global.getValue("ffzNoFlags").modifierFlags)
        assertEquals(FfzEffects.HIDDEN, global.getValue("ffzZeroFlags").modifierFlags)
    }

    @Test
    fun channelWithoutAccountIsEmpty() = runTest {
        assertEquals(emptyList<Emote>(), BttvProvider(http, server.url("/")).channel("1"))
        assertEquals(emptyList<Emote>(), SevenTvProvider(http, server.url("/")).channel("1"))
        assertEquals(emptyList<Emote>(), FfzProvider(http, server.url("/")).channel("1"))
    }
}
