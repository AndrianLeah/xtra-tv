package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.random.Random

/** Resolves a channel to its multivariant playlist URL for one Twitch player type. */
class StreamSource(
    private val gql: GqlClient,
    private val http: OkHttpClient,
    private val usherBase: HttpUrl = UsherUrls.DEFAULT_BASE,
    private val random: () -> Int = { Random.nextInt(9_999_999) },
) : MasterResolver {
    override suspend fun resolve(login: String, playerType: String): MasterResult = master(login) {
        val token = gql.playbackToken(login, playerType)
        // Same fallback as Xtra: a token refused for this account may work anonymously.
        if (token.forbidden) gql.playbackToken(login, playerType, withAuth = false) else token
    }

    /**
     * A candidate for the ad splicer: anonymous, as [deviceId], like thiscallnet's splicer. With the app's own
     * device id Twitch can put the same ad break on every player type.
     */
    suspend fun resolveAnonymously(login: String, playerType: String, deviceId: String): MasterResult = master(login) {
        gql.playbackToken(login, playerType, withAuth = false, deviceId = deviceId)
    }

    private suspend fun master(login: String, token: suspend () -> PlaybackToken): MasterResult = try {
        val url = UsherUrls.live(login, token(), random(), base = usherBase)
        val code = withContext(Dispatchers.IO) {
            http.newCall(Request.Builder().url(url).get().build()).execute().use { it.code }
        }
        when (code) {
            in 200..299 -> MasterResult.Ready(url)
            404 -> MasterResult.Offline
            else -> MasterResult.Failed(TwitchHttpException(code, "usher refused $login"))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        MasterResult.Failed(e)
    }
}
