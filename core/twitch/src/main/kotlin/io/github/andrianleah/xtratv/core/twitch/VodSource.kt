package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.random.Random

sealed interface VodResult {
    data class Ready(val url: String) : VodResult
    data object SubscribersOnly : VodResult
    data class Failed(val error: Throwable) : VodResult
}

/** Turns a past broadcast into its playlist URL. */
fun interface VodResolver {
    suspend fun resolve(videoId: String): VodResult
}

/**
 * Past broadcasts through usher, with the account's token. VOD playlists carry no ad markers (checked 2026-12-13), so
 * no splicer is involved. Subscriber-only videos come back as [VodResult.SubscribersOnly].
 */
class VodSource(
    private val gql: GqlClient,
    private val http: OkHttpClient,
    private val codecs: String = "h264",
    private val usherBase: HttpUrl = UsherUrls.DEFAULT_BASE,
    private val random: () -> Int = { Random.nextInt(9_999_999) },
) : VodResolver {
    override suspend fun resolve(videoId: String): VodResult = try {
        val token = gql.vodPlaybackToken(videoId)
        if (token.forbidden) {
            VodResult.SubscribersOnly
        } else {
            val url = UsherUrls.vod(videoId, token, random(), codecs, usherBase)
            val code = withContext(Dispatchers.IO) { http.newCall(Request.Builder().url(url).get().build()).execute().use { it.code } }
            when (code) {
                in 200..299 -> VodResult.Ready(url)
                403 -> VodResult.SubscribersOnly
                else -> VodResult.Failed(TwitchHttpException(code, "usher refused VOD $videoId"))
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        VodResult.Failed(e)
    }
}
