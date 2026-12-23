package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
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
    private val tokens: PlaybackTokens,
    private val http: OkHttpClient,
    private val codecs: String = "h264",
    private val usherBase: HttpUrl = UsherUrls.DEFAULT_BASE,
    private val random: () -> Int = { Random.nextInt(9_999_999) },
) : VodResolver {
    override suspend fun resolve(videoId: String): VodResult = try {
        val token = tokens.video(videoId)
        if (token.forbidden) {
            VodResult.SubscribersOnly
        } else {
            val url = UsherUrls.vod(videoId, token, random(), codecs, usherBase)
            val refusal = http.usherRefusal(url)
            when {
                refusal == null -> VodResult.Ready(url)
                refusal.code == 403 -> VodResult.SubscribersOnly
                else -> VodResult.Failed(refusal)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        VodResult.Failed(e)
    }
}
