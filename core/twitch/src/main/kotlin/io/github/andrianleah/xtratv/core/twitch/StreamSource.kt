package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import kotlin.random.Random

/** Resolves a channel to its multivariant playlist URL for one Twitch player type. */
class StreamSource(
    private val tokens: PlaybackTokens,
    private val http: OkHttpClient,
    private val usherBase: HttpUrl = UsherUrls.DEFAULT_BASE,
    private val random: () -> Int = { Random.nextInt(9_999_999) },
    /** The codecs this TV plays (`av1,h265,h264`, …): usher offers 1440p and 4K only in HEVC or AV1. */
    private val codecs: String = "h264",
) : MasterResolver {
    /**
     * The channel's stream, with the user's account (subscriptions and Turbo come without ads) and, as Xtra does by
     * default, a new random device id for each stream: in tests on 2026-12-13 Twitch put pre-rolls on requests
     * without a device id and none on requests with a fresh one.
     */
    override suspend fun resolve(login: String, playerType: String): MasterResult = master(login) {
        val deviceId = newDeviceId()
        val token = tokens.stream(login, playerType, deviceId)
        // Same fallback as Xtra: a token refused for this account may work anonymously.
        if (token.forbidden) tokens.stream(login, playerType, deviceId, withAuth = false) else token
    }

    /**
     * A candidate for the ad splicer: anonymous, as [deviceId], like thiscallnet's splicer. With the app's own
     * device id Twitch can put the same ad break on every player type.
     */
    suspend fun resolveAnonymously(login: String, playerType: String, deviceId: String): MasterResult = master(login) {
        tokens.stream(login, playerType, deviceId, withAuth = false)
    }

    private suspend fun master(login: String, token: suspend () -> PlaybackToken): MasterResult = try {
        val url = UsherUrls.live(login, token(), random(), supportedCodecs = codecs, base = usherBase)
        val refusal = http.usherRefusal(url)
        when {
            refusal == null -> MasterResult.Ready(url)
            refusal.code == 404 -> MasterResult.Offline
            else -> MasterResult.Failed(refusal)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        MasterResult.Failed(e)
    }
}
