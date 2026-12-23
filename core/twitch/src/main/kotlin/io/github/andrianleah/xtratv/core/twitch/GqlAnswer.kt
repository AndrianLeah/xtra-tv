package io.github.andrianleah.xtratv.core.twitch

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/** Twitch's answer to a GraphQL request: its [data], and the [errors] it met, which can come beside good data. */
@Serializable
internal class GqlAnswer<T>(val data: T? = null, val errors: List<GqlError>? = null) {
    val failed: Boolean get() = data == null || !errors.isNullOrEmpty()

    /** Twitch's own words for what went wrong. */
    fun failure() = TwitchGqlException(errors.orEmpty().mapNotNull { it.message }.ifEmpty { listOf("no data in the answer") }.joinToString())
}

@Serializable
internal class GqlError(val message: String? = null)

/** Whether [this] has [name] with a value (`null` is none). */
internal fun JsonObject.present(name: String): Boolean = this[name].let { it != null && it !is JsonNull }

/** The object [this] holds as [name]; null when it holds none, or is none itself. */
internal fun JsonElement?.obj(name: String): JsonObject? = (this as? JsonObject)?.get(name) as? JsonObject
