package io.github.andrianleah.xtratv.core.twitch

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The playback tokens of streams and past broadcasts, through Twitch's own persisted query, as the original Xtra asks for them. */
class PlaybackTokens(private val gql: GqlClient) {
    /** The token of [login]'s stream for [playerType], asked for as [deviceId]; without the account when [withAuth] is false. */
    suspend fun stream(login: String, playerType: String, deviceId: String, withAuth: Boolean = true): PlaybackToken {
        val variables = buildJsonObject {
            put("isLive", true)
            put("login", login)
            put("isVod", false)
            put("vodID", "")
            put("platform", if (playerType.equals("autoplay", ignoreCase = true) || playerType == "mobile_feed") "android" else "web")
            put("playerType", playerType)
        }
        return gql.persistedQuery(OPERATION, HASH, variables, withAuth, deviceId) { data: TokensData -> data.streamPlaybackAccessToken?.toToken() }
            ?: throw TwitchGqlException("no playback token in the answer")
    }

    /** The token of the past broadcast [videoId]; forbidden for subscriber-only videos. */
    suspend fun video(videoId: String): PlaybackToken {
        val variables = buildJsonObject {
            put("isLive", false)
            put("login", "")
            put("isVod", true)
            put("vodID", videoId)
            put("platform", "web")
            put("playerType", "site")
        }
        return gql.persistedQuery(OPERATION, HASH, variables) { data: TokensData -> data.videoPlaybackAccessToken?.toToken() }
            ?: throw TwitchGqlException("no playback token in the answer")
    }

    private fun TokenJson.toToken() = PlaybackToken(value, signature)

    @Serializable private class TokensData(val streamPlaybackAccessToken: TokenJson? = null, val videoPlaybackAccessToken: TokenJson? = null)
    @Serializable private class TokenJson(val value: String, val signature: String)

    private companion object {
        const val OPERATION = "PlaybackAccessToken"
        const val HASH = "ed230aa1e33e07eebb8928504583da78a5173989fadfb1ac94be06a04f3cdbe9"
    }
}
