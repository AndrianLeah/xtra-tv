package io.github.andrianleah.xtratv.core.watch

import io.github.andrianleah.xtratv.core.model.quietly
import io.github.andrianleah.xtratv.core.model.toInstantOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Lenient reading of Twitch's live messages, whose fields vary between topics and between Hermes and GraphQL. */
internal fun parseObject(text: String): JsonObject? = quietly { Json.parseToJsonElement(text) as? JsonObject }

internal fun JsonObject.obj(vararg keys: String): JsonObject? = keys.firstNotNullOfOrNull { this[it] as? JsonObject }

/** The first of [keys] that holds a string or a number, as text. */
internal fun JsonObject.text(vararg keys: String): String? =
    keys.firstNotNullOfOrNull { (this[it] as? JsonPrimitive)?.takeIf { p -> p.isString || p.longOrNull != null }?.content }

internal fun JsonObject.long(vararg keys: String): Long? = keys.firstNotNullOfOrNull { this[it].asLong() }

internal fun JsonElement?.asLong(): Long? = (this as? JsonPrimitive)?.let { it.longOrNull ?: it.content.toDoubleOrNull()?.toLong() }

/** An ISO-8601 time as epoch milliseconds. */
internal fun JsonObject.time(vararg keys: String): Long? =
    text(*keys).toInstantOrNull()?.toEpochMilli()
