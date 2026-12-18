package io.github.andrianleah.xtratv.core.twitch

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Twitch's answer to a mutation: [errors] when it refused, else [data] holding the mutation's own answer by its name. */
@Serializable
internal class MutationResponse(val errors: List<JsonElement>? = null, val data: JsonObject? = null) {
    /** The answer of the mutation [name]; null when it is missing or `null`. */
    fun result(name: String): JsonElement? = data?.get(name)?.takeIf { it !is JsonNull }
}

/** Sends the persisted mutation [operation] with [hash] and its [input]; each caller reads its own success from the answer. */
internal suspend fun GqlClient.mutate(operation: String, hash: String, input: JsonObject): MutationResponse {
    val variables = buildJsonObject { put("input", input) }
    return gqlJson.decodeFromString(persistedQuery(operation, hash, variables))
}

/** Whether [this] has [name] with a value (`null` is none). */
internal fun JsonObject.present(name: String): Boolean = this[name].let { it != null && it !is JsonNull }
