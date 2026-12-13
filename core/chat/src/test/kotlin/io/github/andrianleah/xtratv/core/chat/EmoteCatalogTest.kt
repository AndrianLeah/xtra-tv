package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class EmoteCatalogTest {
    private fun emote(name: String, source: EmoteSource, url: String = "$source/$name") = Emote(name, url, false, false, source)

    private class FakeProvider(
        override val source: EmoteSource,
        override val priority: Int,
        private val global: List<Emote> = emptyList(),
        private val channel: List<Emote> = emptyList(),
        private val fails: Boolean = false,
    ) : EmoteProvider {
        override suspend fun global() = if (fails) throw IOException("down") else global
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
}
