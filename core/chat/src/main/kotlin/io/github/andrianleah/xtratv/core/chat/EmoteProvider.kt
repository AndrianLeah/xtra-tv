package io.github.andrianleah.xtratv.core.chat

import io.github.andrianleah.xtratv.core.network.fetch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * One emote service. A new service is its [EmoteSource], a provider in the Hilt set (`ChatModule`) and its switch in the
 * player's `ChatSettings.emoteServices`: the row and what the chat draws come from there. Lower [priority] wins when two
 * services have an emote with the same name in the same scope.
 */
interface EmoteProvider {
    val source: EmoteSource
    val priority: Int

    suspend fun global(): List<Emote>

    /** The channel's emotes; empty when the channel has no account on this service. */
    suspend fun channel(channelId: String): List<Emote>
}

internal val emoteJson = Json { ignoreUnknownKeys = true }

/** GET [url]; null on 404 (no account), an exception on other errors. */
internal suspend fun OkHttpClient.getText(url: String): String? {
    val reply = fetch(Request.Builder().url(url).header("User-Agent", "XtraTV").build())
    return when {
        reply.code == 404 -> null
        !reply.ok -> throw IOException("HTTP ${reply.code} for $url")
        else -> reply.text
    }
}
