package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout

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

/** Loads every provider in parallel; one that fails or times out (5 s) is skipped, never the others. */
class EmoteCatalog(private val providers: Set<EmoteProvider>) {
    suspend fun load(channelId: String): Emotes = coroutineScope {
        val loaded = providers.sortedBy { it.priority }.map { provider ->
            async { safe { provider.global() } to safe { provider.channel(channelId) } }
        }.awaitAll()
        val channel = LinkedHashMap<String, MutableList<Emote>>()
        val global = LinkedHashMap<String, MutableList<Emote>>()
        // Sorted by priority: each name lists its emotes from the first provider to the last.
        loaded.forEach { (globals, channels) ->
            globals.forEach { global.getOrPut(it.name) { mutableListOf() } += it }
            channels.forEach { channel.getOrPut(it.name) { mutableListOf() } += it }
        }
        Emotes(channel, global)
    }

    private suspend fun safe(block: suspend () -> List<Emote>): List<Emote> = try {
        withTimeout(5_000) { block() }
    } catch (e: CancellationException) {
        if (e is kotlinx.coroutines.TimeoutCancellationException) emptyList() else throw e
    } catch (e: Exception) {
        emptyList()
    }
}
