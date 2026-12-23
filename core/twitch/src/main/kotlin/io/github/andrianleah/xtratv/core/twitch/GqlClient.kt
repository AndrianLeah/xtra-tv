package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.Badge
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import io.github.andrianleah.xtratv.core.network.HttpReply
import io.github.andrianleah.xtratv.core.network.fetch
import kotlinx.serialization.Serializable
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
) : FollowedLiveSource, StreamInfoSource, BadgeSource, CurrentUserSource, IdentitySource {
    /** Every followed channel that is live now, all pages, with each channel's colour. */
    override suspend fun followedLive(): List<LiveStream> {
        var streams = emptyList<LiveStream>()
        var cursor: String? = null
        do {
            val text = send(plain(FOLLOWED_LIVE_QUERY, buildJsonObject { put("cursor", cursor) }), withAuth = true)
            val users = gqlJson.decodeFromString<FollowedResponse>(text).data?.currentUser?.followedLiveUsers
                ?: throw TwitchHttpException(200, "no followed channels in the answer: $text")
            streams = streams.plusNew(users.edges.mapNotNull { it.node?.toLiveStream() }) { it.login }
            cursor = users.next(cursor)
        } while (cursor != null)
        return streams
    }

    /** The channel's stream details, or null when it is offline or does not exist. */
    override suspend fun streamInfo(login: String): LiveStream? {
        val text = send(plain(STREAM_INFO_QUERY, buildJsonObject { put("login", login) }), withAuth = true)
        return gqlJson.decodeFromString<StreamInfoResponse>(text).data?.user?.toLiveStream()
    }

    /** Sent with [token] itself, not the app's current one: no refresh and no second try. */
    override suspend fun identity(token: AuthToken): TwitchIdentity? {
        val reply = post(plain(IDENTITY_QUERY, buildJsonObject { }), token, deviceId)
        if (reply.code == 401) return null
        val me = gqlJson.decodeFromString<IdentityResponse>(reply.orThrow()).data?.currentUser ?: return null
        val id = me.id ?: return null
        val login = me.login ?: return null
        return TwitchIdentity(id, login, me.displayName ?: login, me.profileImageURL)
    }

    override suspend fun currentUser(): String? = try {
        val text = send(plain(CURRENT_USER_QUERY, buildJsonObject { }), withAuth = true)
        gqlJson.decodeFromString<MeResponse>(text).data?.currentUser?.displayName
    } catch (e: TwitchHttpException) {
        if (e.code == 401) null else throw e
    }

    override suspend fun badges(channelLogin: String): List<Badge> {
        val text = send(plain(BADGES_QUERY, buildJsonObject { put("login", channelLogin) }), withAuth = false)
        val data = gqlJson.decodeFromString<BadgesResponse>(text).data
        fun List<BadgeJson>?.mapped() = orEmpty().mapNotNull { b ->
            val set = b.setID ?: return@mapNotNull null
            val version = b.version ?: return@mapNotNull null
            val url = b.imageURL ?: return@mapNotNull null
            Badge(set, version, url, b.title.orEmpty())
        }
        val merged = LinkedHashMap<String, Badge>()
        (data?.badges.mapped() + data?.user?.broadcastBadges.mapped()).forEach { merged["${it.setId}/${it.version}"] = it }
        return merged.values.toList()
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
        val token = gqlJson.decodeFromString<PlaybackTokenResponse>(text).data?.streamPlaybackAccessToken
            ?: throw TwitchHttpException(200, "no playback token in the answer: $text")
        return PlaybackToken(token.value, token.signature)
    }

    /** Sends a plain [query]: for the query classes built on this client ([BrowseQueries], [ChannelQueries]). */
    internal suspend fun query(query: String, variables: JsonObject, withAuth: Boolean = true, operationName: String? = null): String =
        send(plain(query, variables, operationName), withAuth)

    /** A past broadcast's playback token (the persisted query, as a VOD); forbidden for subscriber-only videos. */
    internal suspend fun vodPlaybackToken(videoId: String): PlaybackToken {
        val text = send(
            persisted("PlaybackAccessToken", PLAYBACK_ACCESS_TOKEN_HASH, buildJsonObject {
                put("isLive", false)
                put("login", "")
                put("isVod", true)
                put("vodID", videoId)
                put("platform", "web")
                put("playerType", "site")
            }),
            withAuth = true,
        )
        val token = gqlJson.decodeFromString<VodTokenResponse>(text).data?.videoPlaybackAccessToken
            ?: throw TwitchHttpException(200, "no VOD playback token in the answer")
        return PlaybackToken(token.value, token.signature)
    }

    /** Sends [operation]'s persisted query: for the query classes that use Twitch's own ([PointsQueries], [PredictionQueries]). */
    internal suspend fun persistedQuery(operation: String, hash: String, variables: JsonObject, withAuth: Boolean = true): String =
        send(persisted(operation, hash, variables), withAuth)

    private fun plain(query: String, variables: JsonObject, operationName: String? = null): String = buildJsonObject {
        if (operationName != null) put("operationName", operationName)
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

    /**
     * Sends [body]; on 401 asks once for the token to use instead of the refused one, and retries once: without an
     * account when there is none left, which is how the next request goes too.
     */
    private suspend fun send(body: String, withAuth: Boolean, deviceId: String = this.deviceId): String {
        val token = if (withAuth) tokens.current() else null
        val reply = post(body, token, deviceId)
        return (if (reply.code == 401 && token != null) post(body, tokens.refreshed(token), deviceId) else reply).orThrow()
    }

    private fun HttpReply.orThrow(): String = if (ok) text else throw TwitchHttpException(code, text)

    private suspend fun post(body: String, token: AuthToken?, deviceId: String): HttpReply {
        val request = Request.Builder()
            .url(endpoint)
            .header("Client-Id", clientId)
            .header("X-Device-Id", deviceId)
            .apply { token?.let { header("Authorization", "OAuth ${it.accessToken}") } }
            .post(body.toRequestBody(JSON))
            .build()
        return http.fetch(request)
    }

    @Serializable private class MeResponse(val data: MeData? = null)
    @Serializable private class MeData(val currentUser: Me? = null)
    @Serializable private class IdentityResponse(val data: IdentityData? = null)
    @Serializable private class IdentityData(val currentUser: IdentityUser? = null)
    @Serializable private class IdentityUser(val id: String? = null, val login: String? = null, val displayName: String? = null, val profileImageURL: String? = null)
    @Serializable private class Me(val displayName: String? = null)
    @Serializable private class FollowedResponse(val data: FollowedData? = null)
    @Serializable private class FollowedData(val currentUser: CurrentUser? = null)
    @Serializable private class CurrentUser(val followedLiveUsers: NodeEdgesJson<CasterJson>? = null)
    @Serializable private class BadgesResponse(val data: BadgesData? = null)
    @Serializable private class BadgesData(val badges: List<BadgeJson>? = null, val user: BadgesUser? = null)
    @Serializable private class BadgesUser(val broadcastBadges: List<BadgeJson>? = null)
    @Serializable private class BadgeJson(val setID: String? = null, val version: String? = null, val imageURL: String? = null, val title: String? = null)
    @Serializable private class StreamInfoResponse(val data: StreamInfoData? = null)
    @Serializable private class StreamInfoData(val user: CasterJson? = null)

    @Serializable private class PlaybackTokenResponse(val data: PlaybackTokenData? = null)
    @Serializable private class PlaybackTokenData(val streamPlaybackAccessToken: PlaybackTokenValue? = null)
    @Serializable private class PlaybackTokenValue(val value: String, val signature: String)
    @Serializable private class VodTokenResponse(val data: VodTokenData? = null)
    @Serializable private class VodTokenData(val videoPlaybackAccessToken: PlaybackTokenValue? = null)

    companion object {
        private const val CHANNEL_FIELDS = "id login displayName profileImageURL(width: 70) primaryColorHex " +
            "stream { id title viewersCount createdAt game { id displayName } previewImageURL(width: 640, height: 360) }"
        // Plain queries, checked against Twitch with the TV client id on 2026-12-13.
        const val FOLLOWED_LIVE_QUERY = "query FollowedLive(\$cursor: Cursor) { currentUser { followedLiveUsers(first: 100, " +
            "after: \$cursor) { edges { cursor node { $CHANNEL_FIELDS } } pageInfo { hasNextPage } } } }"
        const val BADGES_QUERY = "query Badges(\$login: String!) { badges { setID version imageURL(size: DOUBLE) title } " +
            "user(login: \$login) { broadcastBadges { setID version imageURL(size: DOUBLE) title } } }"
        const val CURRENT_USER_QUERY = "query { currentUser { displayName } }"
        const val IDENTITY_QUERY = "query { currentUser { id login displayName profileImageURL(width: 150) } }"
        const val STREAM_INFO_QUERY = "query StreamInfo(\$login: String!) { user(login: \$login) { $CHANNEL_FIELDS } }"
        const val PLAYBACK_ACCESS_TOKEN_HASH = "ed230aa1e33e07eebb8928504583da78a5173989fadfb1ac94be06a04f3cdbe9"
        private val JSON = "application/json".toMediaType()
    }
}
