package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext

/**
 * Third-party emotes for one channel. Each name keeps every service's emote in priority order, so switching a
 * service off falls back to the next one that has the name: the channel's sets first, then the global ones.
 */
class Emotes(val channel: Map<String, List<Emote>>, val global: Map<String, List<Emote>>) {
    fun find(word: String, sources: Set<EmoteSource> = AllEmoteSources): Emote? =
        channel[word]?.firstOrNull { it.source in sources } ?: global[word]?.firstOrNull { it.source in sources }

    companion object {
        val None = Emotes(emptyMap(), emptyMap())

        /** One emote per name, for tests and simple cases. */
        fun of(channel: Map<String, Emote>, global: Map<String, Emote>) =
            Emotes(channel.mapValues { listOf(it.value) }, global.mapValues { listOf(it.value) })
    }
}

/**
 * Loads every provider in parallel, its global and its channel emotes too; one that fails or takes over [limitMs] is
 * skipped, never the others: the chat's history waits for the emotes. Thousands of emotes are decoded and sorted by name
 * in [background], as the caller is the screen's thread; the global ones are the same for every channel, so they are kept for
 * [GLOBAL_KEPT_MS] ([elapsedMs]: time passing).
 */
class EmoteCatalog(
    private val providers: Set<EmoteProvider>,
    private val limitMs: Long = 5_000,
    private val background: CoroutineContext = Dispatchers.Default,
    private val elapsedMs: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    private class Kept(val emotes: List<Emote>, val atMs: Long)

    private val globals = ConcurrentHashMap<EmoteSource, Kept>()

    suspend fun load(channelId: String): Emotes = withContext(background) {
        val loaded = providers.sortedBy { it.priority }.map { provider ->
            async { safe { global(provider) } } to async { safe { provider.channel(channelId) } }
        }.map { (global, channel) -> global.await() to channel.await() }
        val channel = LinkedHashMap<String, MutableList<Emote>>()
        val global = LinkedHashMap<String, MutableList<Emote>>()
        // Sorted by priority: each name lists its emotes from the first provider to the last.
        loaded.forEach { (globals, channels) ->
            globals.forEach { global.getOrPut(it.name) { mutableListOf() } += it }
            channels.forEach { channel.getOrPut(it.name) { mutableListOf() } += it }
        }
        Emotes(channel, global)
    }

    /** A failure is not kept: the next channel asks again. */
    private suspend fun global(provider: EmoteProvider): List<Emote> {
        globals[provider.source]?.takeIf { elapsedMs() - it.atMs < GLOBAL_KEPT_MS }?.let { return it.emotes }
        return provider.global().also { globals[provider.source] = Kept(it, elapsedMs()) }
    }

    private suspend fun safe(block: suspend () -> List<Emote>): List<Emote> = try {
        withTimeout(limitMs) { block() }
    } catch (e: CancellationException) {
        if (e is TimeoutCancellationException) emptyList() else throw e
    } catch (e: Exception) {
        emptyList()
    }

    private companion object {
        const val GLOBAL_KEPT_MS = 2 * 3_600_000L
    }
}
