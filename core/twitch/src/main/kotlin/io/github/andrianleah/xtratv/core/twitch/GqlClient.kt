package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.LiveStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Twitch's GraphQL API, with the persisted queries Xtra uses. */
class GqlClient(
    private val http: OkHttpClient,
    private val tokens: TokenProvider,
    private val deviceId: String,
    private val clientId: String = TwitchClientIds.TV,
    private val endpoint: HttpUrl = "https://gql.twitch.tv/gql".toHttpUrl(),
) : FollowedLiveSource, StreamInfoSource {
    /** Every followed channel that is live now, all pages, with each channel's colour. */
    override suspend fun followedLive(): List<LiveStream> {
        val streams = mutableListOf<LiveStream>()
        var cursor: String? = null
        do {
            val text = send(plain(FOLLOWED_LIVE_QUERY, buildJsonObject { put("cursor", cursor) }), withAuth = true)
            val users = json.decodeFromString<FollowedResponse>(text).data?.currentUser?.followedLiveUsers
                ?: throw TwitchHttpException(200, "no followed channels in the answer: $text")
            users.edges.mapNotNullTo(streams) { it.node.toLiveStream() }
            cursor = users.edges.lastOrNull()?.cursor
        } while (users.pageInfo?.hasNextPage == true && cursor != null)
        return streams
    }

    /** The channel's stream details, or null when it is offline or does not exist. */
    override suspend fun streamInfo(login: String): LiveStream? {
        val text = send(plain(STREAM_INFO_QUERY, buildJsonObject { put("login", login) }), withAuth = true)
        return json.decodeFromString<StreamInfoResponse>(text).data?.user?.toLiveStream()
    }

    /** [deviceId] overrides this client's device id, as the ad splicer does for its candidate player types. */
    suspend fun playbackToken(
        login: String,
        playerType: String,
        withAuth: Boolean = true,
        deviceId: String = this.deviceId,
    ): PlaybackToken {
        val text = send(
            persisted("PlaybackAccessToken", PLAYBACK_ACCESS_TOKEN_HASH, buildJsonObject {
                put("isLive", true)
                put("login", login)
                put("isVod", false)
                put("vodID", "")
                put("platform", if (playerType.equals("autoplay", ignoreCase = true) || playerType == "mobile_feed") "android" else "web")
                put("playerType", playerType)
            }),
            withAuth = withAuth,
            deviceId = deviceId,
        )
        val token = json.decodeFromString<PlaybackTokenResponse>(text).data?.streamPlaybackAccessToken
            ?: throw TwitchHttpException(200, "no playback token in the answer: $text")
        return PlaybackToken(token.value, token.signature)
    }

    private fun plain(query: String, variables: JsonObject): String = buildJsonObject {
        put("query", query)
        put("variables", variables)
    }.toString()

    private fun persisted(operation: String, hash: String, variables: JsonObject): String = buildJsonObject {
        putJsonObject("extensions") {
            putJsonObject("persistedQuery") {
                put("sha256Hash", hash)
                put("version", 1)
            }
        }
        put("operationName", operation)
        put("variables", variables)
    }.toString()

    /** Sends [body]; on 401 asks for a refreshed token once and retries once. */
    private suspend fun send(body: String, withAuth: Boolean, deviceId: String = this.deviceId): String {
        var reply = post(body, if (withAuth) tokens.current() else null, deviceId)
        if (reply.first == 401 && withAuth) reply = post(body, tokens.refreshed(), deviceId)
        if (reply.first !in 200..299) throw TwitchHttpException(reply.first, reply.second)
        return reply.second
    }

    private suspend fun post(body: String, token: AuthToken?, deviceId: String): Pair<Int, String> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(endpoint)
            .header("Client-Id", clientId)
            .header("X-Device-Id", deviceId)
            .apply { token?.let { header("Authorization", "OAuth ${it.accessToken}") } }
            .post(body.toRequestBody(JSON))
            .build()
        http.newCall(request).execute().use { it.code to it.body.string() }
    }

    private fun FollowedUser.toLiveStream(): LiveStream? {
        val stream = stream ?: return null
        val login = login ?: return null
        return LiveStream(
            userId = id.orEmpty(),
            login = login,
            displayName = displayName ?: login,
            avatarUrl = profileImageURL,
            title = stream.title.orEmpty(),
            category = stream.game?.displayName,
            viewers = stream.viewersCount ?: 0,
            startedAt = stream.createdAt,
            previewUrl = stream.previewImageURL,
            colorHex = primaryColorHex?.takeIf { it.isNotBlank() },
        )
    }

    @Serializable private class FollowedResponse(val data: FollowedData? = null)
    @Serializable private class FollowedData(val currentUser: CurrentUser? = null)
    @Serializable private class CurrentUser(val followedLiveUsers: FollowedUsers? = null)
    @Serializable private class FollowedUsers(val edges: List<FollowedEdge> = emptyList(), val pageInfo: PageInfo? = null)
    @Serializable private class PageInfo(val hasNextPage: Boolean = false)
    @Serializable private class FollowedEdge(val node: FollowedUser, val cursor: String? = null)
    @Serializable private class FollowedUser(
        val id: String? = null,
        val login: String? = null,
        val displayName: String? = null,
        val profileImageURL: String? = null,
        val primaryColorHex: String? = null,
        val stream: FollowedStream? = null,
    )
    @Serializable private class FollowedStream(
        val title: String? = null,
        val game: Game? = null,
        val viewersCount: Int? = null,
        val createdAt: String? = null,
        val previewImageURL: String? = null,
    )
    @Serializable private class Game(val displayName: String? = null)
    @Serializable private class StreamInfoResponse(val data: StreamInfoData? = null)
    @Serializable private class StreamInfoData(val user: FollowedUser? = null)

    @Serializable private class PlaybackTokenResponse(val data: PlaybackTokenData? = null)
    @Serializable private class PlaybackTokenData(val streamPlaybackAccessToken: PlaybackTokenValue? = null)
    @Serializable private class PlaybackTokenValue(val value: String, val signature: String)

    companion object {
        private const val CHANNEL_FIELDS = "id login displayName profileImageURL(width: 70) primaryColorHex " +
            "stream { title viewersCount createdAt game { displayName } previewImageURL(width: 640, height: 360) }"
        // Plain queries, checked against Twitch with the TV client id on 2026-12-13.
        const val FOLLOWED_LIVE_QUERY = "query FollowedLive(\$cursor: Cursor) { currentUser { followedLiveUsers(first: 100, " +
            "after: \$cursor) { edges { cursor node { $CHANNEL_FIELDS } } pageInfo { hasNextPage } } } }"
        const val STREAM_INFO_QUERY = "query StreamInfo(\$login: String!) { user(login: \$login) { $CHANNEL_FIELDS } }"
        const val PLAYBACK_ACCESS_TOKEN_HASH = "ed230aa1e33e07eebb8928504583da78a5173989fadfb1ac94be06a04f3cdbe9"
        private val JSON = "application/json".toMediaType()
        private val json = Json { ignoreUnknownKeys = true }
    }
}
