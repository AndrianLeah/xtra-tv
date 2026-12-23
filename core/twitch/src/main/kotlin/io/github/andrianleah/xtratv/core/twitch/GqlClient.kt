package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.network.HttpReply
import io.github.andrianleah.xtratv.core.network.fetch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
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
) {
    /**
     * Sends a plain [query] and gives what [read] finds in the answer's data; null when that is not there.
     *
     * Twitch sends its own failures with code 200: no data, or errors and null in place of what was asked. Those throw a
     * [TwitchGqlException]. Errors beside what [read] finds do not, when that is [sure]: an empty list may be what the errors
     * are about, and throws too. [sure] can ask the answer which field failed: a channel without its stream is in doubt only
     * when that is the stream.
     */
    internal suspend inline fun <reified D, T : Any> query(
        query: String, variables: JsonObject, withAuth: Boolean = true, operationName: String? = null,
        noinline sure: GqlAnswer<*>.(T) -> Boolean = { true }, noinline read: (D) -> T?,
    ): T? = found(send(plain(query, variables, operationName), withAuth), serializer<GqlAnswer<D>>(), read, sure)

    /** [query], for a page of a list: an empty one, the last, when there is no list; empty beside errors, it throws. */
    internal suspend inline fun <reified D, T> page(
        query: String, variables: JsonObject, withAuth: Boolean = true, noinline read: (D) -> Page<T>?,
    ): Page<T> = query(query, variables, withAuth, sure = { it.items.isNotEmpty() }, read = read).orEmpty()

    /** [query], for [operation], one of Twitch's own queries: sent by its [hash]. */
    internal suspend inline fun <reified D, T : Any> persistedQuery(
        operation: String, hash: String, variables: JsonObject, withAuth: Boolean = true, deviceId: String = this.deviceId, noinline read: (D) -> T?,
    ): T? = found(send(persisted(operation, hash, variables), withAuth, deviceId), serializer<GqlAnswer<D>>(), read)

    /** [query], sent with [token] itself, not the app's current one: no refresh and no second try, and null when Twitch refuses it. */
    internal suspend inline fun <reified D, T : Any> queryAs(token: AuthToken, query: String, variables: JsonObject, noinline read: (D) -> T?): T? {
        val reply = post(plain(query, variables), token, deviceId)
        return if (reply.code == 401) null else found(reply.orThrow(), serializer<GqlAnswer<D>>(), read)
    }

    /** Sends a plain [mutation] with its [input]; its own answer, [result], or null when Twitch refused it. */
    internal suspend fun mutation(operationName: String, mutation: String, input: JsonObject, result: String): JsonObject? =
        done(send(plain(mutation, buildJsonObject { put("input", input) }, operationName), withAuth = true), result)

    /** [mutation], for [operation], one of Twitch's own: sent by its [hash]. */
    internal suspend fun persistedMutation(operation: String, hash: String, input: JsonObject, result: String): JsonObject? =
        done(send(persisted(operation, hash, buildJsonObject { put("input", input) }), withAuth = true), result)

    private suspend fun <D, T : Any> found(
        text: String, answers: KSerializer<GqlAnswer<D>>, read: (D) -> T?, sure: GqlAnswer<*>.(T) -> Boolean = { true },
    ): T? = withContext(background) {
        val answer = gqlJson.decodeFromString(answers, text)
        val found = answer.data?.let(read)
        if (answer.failed && (found == null || !answer.sure(found))) throw answer.failure()
        found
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

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
