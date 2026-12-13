package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * One emote service. A new service is a new provider in the Hilt set: nothing else changes. Lower [priority] wins
 * when two services have an emote with the same name in the same scope.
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
internal suspend fun OkHttpClient.getText(url: String): String? = withContext(Dispatchers.IO) {
    newCall(Request.Builder().url(url).header("User-Agent", "XtraTV").build()).execute().use { response ->
        when {
            response.code == 404 -> null
            !response.isSuccessful -> throw java.io.IOException("HTTP ${response.code} for $url")
            else -> response.body.string()
        }
    }
}
