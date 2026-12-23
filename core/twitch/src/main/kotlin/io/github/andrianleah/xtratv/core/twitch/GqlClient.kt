package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.Badge
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import io.github.andrianleah.xtratv.core.network.HttpReply
import io.github.andrianleah.xtratv.core.network.fetch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.serializer
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlin.coroutines.CoroutineContext

/** Twitch's GraphQL API. Its answers are decoded in [background]: who asks is often the screen's thread. */
class GqlClient(
    private val http: OkHttpClient,
    private val tokens: TokenProvider,
    private val deviceId: String,
    private val clientId: String = TwitchClientIds.TV,
    private val endpoint: HttpUrl = "https://gql.twitch.tv/gql".toHttpUrl(),
    private val background: CoroutineContext = Dispatchers.Default,
) : FollowedLiveSource, StreamInfoSource, BadgeSource, IdentitySource {
    /** Every followed channel that is live now, all pages, with each channel's colour. */
    override suspend fun followedLive(): List<LiveStream> {
        var streams = emptyList<LiveStream>()
        var cursor: String? = null
        do {
            val asked = cursor
            val page = query(FOLLOWED_LIVE_QUERY, buildJsonObject { put("cursor", asked) }) { data: FollowedData ->
                data.currentUser?.followedLiveUsers?.page(asked) { it.toLiveStream() }
            } ?: throw TwitchGqlException("no followed channels in the answer")
            streams = streams.plusNew(page.items) { it.login }
            cursor = page.next
        } while (cursor != null)
        return streams
    }

    /** The channel's stream details, or null when it is offline or does not exist. */
    override suspend fun streamInfo(login: String): LiveStream? =
        query(STREAM_INFO_QUERY, buildJsonObject { put("login", login) }) { data: StreamInfoData -> data.user?.toLiveStream() }

    /** Sent with [token] itself, not the app's current one: no refresh and no second try. */
    override suspend fun identity(token: AuthToken): TwitchIdentity? {
        val reply = post(plain(IDENTITY_QUERY, buildJsonObject { }), token, deviceId)
        if (reply.code == 401) return null
        return found(reply.orThrow(), serializer<GqlAnswer<IdentityData>>()) { data ->
            val id = data.currentUser?.id ?: return@found null
            val login = data.currentUser.login ?: return@found null
            TwitchIdentity(id, login, data.currentUser.displayName ?: login, data.currentUser.profileImageURL)
        }
    }

    override suspend fun badges(channelLogin: String): List<Badge> {
        val variables = buildJsonObject { put("login", channelLogin) }
        // The global ones or the channel's alone are worth showing.
        val (global, own) = query(BADGES_QUERY, variables, withAuth = false) { data: BadgesData ->
            (data.badges to data.user?.broadcastBadges).takeIf { it.first != null || it.second != null }
        } ?: return emptyList()
        fun List<BadgeJson>?.mapped() = orEmpty().mapNotNull { b ->
            val set = b.setID ?: return@mapNotNull null
            val version = b.version ?: return@mapNotNull null
            val url = b.imageURL ?: return@mapNotNull null
            Badge(set, version, url, b.title.orEmpty())
        }
        val merged = LinkedHashMap<String, Badge>()
        (global.mapped() + own.mapped()).forEach { merged["${it.setId}/${it.version}"] = it }
        return merged.values.toList()
    }

    /** [deviceId] overrides this client's device id, as the ad splicer does for its candidate player types. */
    suspend fun playbackToken(
        login: String,
        playerType: String,
        withAuth: Boolean = true,
        deviceId: String = this.deviceId,
    ): PlaybackToken {
        val variables = buildJsonObject {
            put("isLive", true)
            put("login", login)
            put("isVod", false)
            put("vodID", "")
            put("platform", if (playerType.equals("autoplay", ignoreCase = true) || playerType == "mobile_feed") "android" else "web")
            put("playerType", playerType)
        }
        return persistedQuery("PlaybackAccessToken", PLAYBACK_ACCESS_TOKEN_HASH, variables, withAuth, deviceId) { data: PlaybackTokens ->
            data.streamPlaybackAccessToken?.let { PlaybackToken(it.value, it.signature) }
        } ?: throw TwitchGqlException("no playback token in the answer")
    }

    /** A past broadcast's playback token (the persisted query, as a VOD); forbidden for subscriber-only videos. */
    internal suspend fun vodPlaybackToken(videoId: String): PlaybackToken {
        val variables = buildJsonObject {
            put("isLive", false)
            put("login", "")
            put("isVod", true)
            put("vodID", videoId)
            put("platform", "web")
            put("playerType", "site")
        }
        return persistedQuery("PlaybackAccessToken", PLAYBACK_ACCESS_TOKEN_HASH, variables) { data: PlaybackTokens ->
            data.videoPlaybackAccessToken?.let { PlaybackToken(it.value, it.signature) }
        } ?: throw TwitchGqlException("no VOD playback token in the answer")
    }

    /**
     * Sends a plain [query] and gives what [read] finds in the answer's data; null when that is not there.
     *
     * Twitch sends its own failures with code 200: no data, or errors and null in place of what was asked. Those throw a
     * [TwitchGqlException]; errors beside what [read] finds do not.
     */
    internal suspend inline fun <reified D, T : Any> query(
        query: String, variables: JsonObject, withAuth: Boolean = true, operationName: String? = null, noinline read: (D) -> T?,
    ): T? = found(send(plain(query, variables, operationName), withAuth), serializer<GqlAnswer<D>>(), read)

    /** [query], for [operation], one of Twitch's own queries: sent by its [hash]. */
    internal suspend inline fun <reified D, T : Any> persistedQuery(
        operation: String, hash: String, variables: JsonObject, withAuth: Boolean = true, deviceId: String = this.deviceId, noinline read: (D) -> T?,
    ): T? = found(send(persisted(operation, hash, variables), withAuth, deviceId), serializer<GqlAnswer<D>>(), read)

    /** Sends a plain [mutation] with its [input]; its own answer, [result], or null when Twitch refused it. */
    internal suspend fun mutation(operationName: String, mutation: String, input: JsonObject, result: String): JsonObject? =
        done(send(plain(mutation, buildJsonObject { put("input", input) }, operationName), withAuth = true), result)

    /** [mutation], for [operation], one of Twitch's own: sent by its [hash]. */
    internal suspend fun persistedMutation(operation: String, hash: String, input: JsonObject, result: String): JsonObject? =
        done(send(persisted(operation, hash, buildJsonObject { put("input", input) }), withAuth = true), result)

    private suspend fun <D, T : Any> found(text: String, answers: KSerializer<GqlAnswer<D>>, read: (D) -> T?): T? = withContext(background) {
        val answer = gqlJson.decodeFromString(answers, text)
        answer.data?.let(read) ?: if (answer.failed) throw answer.failure() else null
    }

    private suspend fun done(text: String, result: String): JsonObject? = withContext(background) {
        gqlJson.decodeFromString<GqlAnswer<JsonObject>>(text).takeUnless { it.failed }?.data.obj(result)
    }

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

    @Serializable private class IdentityData(val currentUser: IdentityUser? = null)
    @Serializable private class IdentityUser(val id: String? = null, val login: String? = null, val displayName: String? = null, val profileImageURL: String? = null)
    @Serializable private class FollowedData(val currentUser: CurrentUser? = null)
    @Serializable private class CurrentUser(val followedLiveUsers: NodeEdgesJson<CasterJson>? = null)
    @Serializable private class BadgesData(val badges: List<BadgeJson>? = null, val user: BadgesUser? = null)
    @Serializable private class BadgesUser(val broadcastBadges: List<BadgeJson>? = null)
    @Serializable private class BadgeJson(val setID: String? = null, val version: String? = null, val imageURL: String? = null, val title: String? = null)
    @Serializable private class StreamInfoData(val user: CasterJson? = null)

    @Serializable private class PlaybackTokens(
        val streamPlaybackAccessToken: PlaybackTokenValue? = null, val videoPlaybackAccessToken: PlaybackTokenValue? = null,
    )
    @Serializable private class PlaybackTokenValue(val value: String, val signature: String)

    companion object {
        private const val CHANNEL_FIELDS = "id login displayName profileImageURL(width: 70) primaryColorHex " +
            "stream { id title viewersCount createdAt game { id displayName } previewImageURL(width: 640, height: 360) }"
        // Plain queries, checked against Twitch with the TV client id on 2026-12-13.
        const val FOLLOWED_LIVE_QUERY = "query FollowedLive(\$cursor: Cursor) { currentUser { followedLiveUsers(first: 100, " +
            "after: \$cursor) { edges { cursor node { $CHANNEL_FIELDS } } pageInfo { hasNextPage } } } }"
        const val BADGES_QUERY = "query Badges(\$login: String!) { badges { setID version imageURL(size: DOUBLE) title } " +
            "user(login: \$login) { broadcastBadges { setID version imageURL(size: DOUBLE) title } } }"
        const val IDENTITY_QUERY = "query Identity { currentUser { id login displayName profileImageURL(width: 150) } }"
        const val STREAM_INFO_QUERY = "query StreamInfo(\$login: String!) { user(login: \$login) { $CHANNEL_FIELDS } }"
        const val PLAYBACK_ACCESS_TOKEN_HASH = "ed230aa1e33e07eebb8928504583da78a5173989fadfb1ac94be06a04f3cdbe9"
        private val JSON = "application/json".toMediaType()
    }
}
