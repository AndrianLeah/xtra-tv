package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout

/** Third-party emotes for one channel: the channel's sets first, then the global ones. */
class Emotes(val channel: Map<String, Emote>, val global: Map<String, Emote>) {
    fun find(word: String): Emote? = channel[word] ?: global[word]

    companion object {
        val None = Emotes(emptyMap(), emptyMap())
    }
}

/** Loads every provider in parallel; one that fails or times out (5 s) is skipped, never the others. */
class EmoteCatalog(private val providers: Set<EmoteProvider>) {
    suspend fun load(channelId: String): Emotes = coroutineScope {
        val loaded = providers.sortedBy { it.priority }.map { provider ->
            async { safe { provider.global() } to safe { provider.channel(channelId) } }
        }.awaitAll()
        val channel = LinkedHashMap<String, Emote>()
        val global = LinkedHashMap<String, Emote>()
        // Sorted by priority: the first provider to name an emote keeps it.
        loaded.forEach { (globals, channels) ->
            globals.forEach { global.putIfAbsent(it.name, it) }
            channels.forEach { channel.putIfAbsent(it.name, it) }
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
