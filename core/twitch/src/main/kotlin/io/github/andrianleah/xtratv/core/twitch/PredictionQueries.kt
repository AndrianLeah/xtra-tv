package io.github.andrianleah.xtratv.core.twitch

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The prediction running on a channel, through Twitch's ChannelPointsPredictionContext, as the original Xtra asks for it. */
class PredictionQueries(private val gql: GqlClient) : PredictionEventSource {
    override suspend fun current(login: String): JsonObject? {
        val variables = buildJsonObject {
            put("count", 1)
            put("channelLogin", login)
        }
        val channel = gql.persistedQuery("ChannelPointsPredictionContext", HASH, variables) { data: JsonObject -> data.obj("community").obj("channel") }
            ?: throw TwitchGqlException("no channel in the answer")
        return (channel.events("activePredictionEvents") + channel.events("lockedPredictionEvents")).firstOrNull()
    }

    /** A list as an array, as `nodes`, or as `edges[].node`, as the original reads it. */
    private fun JsonObject.events(key: String): List<JsonObject> = when (val list = this[key]) {
        is JsonArray -> list.mapNotNull { it as? JsonObject }
        is JsonObject -> (list["nodes"] as? JsonArray)?.mapNotNull { it as? JsonObject }
            ?: (list["edges"] as? JsonArray)?.mapNotNull { it.obj("node") }.orEmpty()
        else -> emptyList()
    }

    private companion object {
        const val HASH = "beb846598256b75bd7c1fe54a80431335996153e358ca9c7837ce7bb83d7d383"
    }
}
