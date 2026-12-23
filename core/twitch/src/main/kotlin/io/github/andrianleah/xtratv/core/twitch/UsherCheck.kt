package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.network.fetch
import okhttp3.OkHttpClient
import okhttp3.Request

/** Asks usher for the playlist at [url], only to know whether it gives it: null when it does, otherwise its refusal. */
internal suspend fun OkHttpClient.usherRefusal(url: String): TwitchHttpException? {
    val reply = fetch(Request.Builder().url(url).build())
    return if (reply.ok) null else TwitchHttpException(reply.code, "usher refused the playlist")
}
