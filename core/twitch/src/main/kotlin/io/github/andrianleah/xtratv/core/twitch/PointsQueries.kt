package io.github.andrianleah.xtratv.core.twitch

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** Channel points through Twitch's own persisted queries, as the original Xtra sends them. */
class PointsQueries(private val gql: GqlClient) : PointsSource {
    override suspend fun availableClaim(login: String): String? {
        val variables = buildJsonObject {
            put("channelLogin", login)
            putJsonArray("includeGoalTypes") { add("CREATOR"); add("BOOST") }
        }
        return gql.persistedQuery("ChannelPointsContext", CONTEXT_HASH, variables) { data: ContextData ->
            data.community?.channel?.self?.communityPoints?.availableClaim?.id
        }
    }

    override suspend fun claim(channelId: String, claimId: String): Int? {
        val input = buildJsonObject {
            put("channelID", channelId)
            put("claimID", claimId)
        }
        val claimed = gql.persistedMutation("ClaimCommunityPoints", CLAIM_HASH, input, "claimCommunityPoints") ?: return null
        return (claimed.obj("claim")?.get("pointsEarnedTotal") as? JsonPrimitive)?.intOrNull ?: BASE_BONUS
    }

    @Serializable private class ContextData(val community: Community? = null)
    @Serializable private class Community(val channel: CommunityChannel? = null)
    @Serializable private class CommunityChannel(val self: ChannelSelf? = null)
    @Serializable private class ChannelSelf(val communityPoints: CommunityPoints? = null)
    @Serializable private class CommunityPoints(val availableClaim: AvailableClaim? = null)
    @Serializable private class AvailableClaim(val id: String? = null)

    private companion object {
        const val CONTEXT_HASH = "7fe050e3761eb2cf258d70ee1a21cbd76fa8cf3d7e7b12fc437e7029d446b5e3"
        const val CLAIM_HASH = "46aaeebe02c99afdf4fc97c7c0cba964124bf6b0af229395f1f6d1feed05b3d0"
        /** Twitch's bonus before multipliers, shown when the answer does not say. */
        const val BASE_BONUS = 50
    }
}
