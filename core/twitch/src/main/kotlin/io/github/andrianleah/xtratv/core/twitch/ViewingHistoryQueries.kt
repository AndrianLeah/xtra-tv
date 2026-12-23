package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.quietly
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.time.Instant

/** Where a past broadcast was left as Twitch keeps it, and when Twitch was told (ms since the epoch; 0 when it gave no time). */
data class TwitchPosition(val ms: Long, val updatedAtMs: Long)

/** The signed-in person's position in each past broadcast, kept by Twitch for every device they watch on. */
interface ViewingHistorySource {
    /** Null when the person never watched [videoId]. */
    suspend fun position(videoId: String): TwitchPosition?

    /** Tells Twitch that [userId] left [videoId] at [seconds]; whether Twitch took it. */
    suspend fun save(userId: String, videoId: String, seconds: Int): Boolean
}

/**
 * Twitch's viewing history, with the account's token (checked on 2026-12-19 with the TV token): named operations, as
 * Twitch requires with a token, and Xtra's queries.
 */
class ViewingHistoryQueries(private val gql: GqlClient) : ViewingHistorySource {
    override suspend fun position(videoId: String): TwitchPosition? {
        val text = gql.query(HISTORY_QUERY, buildJsonObject { put("id", videoId) }, operationName = "VideoViewingHistory")
        val video = gqlJson.decodeFromString<HistoryResponse>(text).data?.video
            ?: throw TwitchHttpException(200, "no video in the answer: $text")
        val history = video.self?.viewingHistory ?: return null
        val seconds = history.position?.takeIf { it >= 0 } ?: return null
        val updatedAt = history.updatedAt?.let { quietly { Instant.parse(it).toEpochMilli() } } ?: 0L
        return TwitchPosition(seconds * 1_000L, updatedAt)
    }

    override suspend fun save(userId: String, videoId: String, seconds: Int): Boolean {
        val variables = buildJsonObject {
            putJsonObject("input") {
                put("userID", userId)
                put("position", seconds)
                put("videoID", videoId)
                put("videoType", "VOD")
            }
        }
        val answer = gqlJson.decodeFromString<MutationResponse>(gql.query(SAVE_MUTATION, variables, operationName = "updateUserViewedVideo"))
        return answer.errors.isNullOrEmpty() && answer.result("updateUserViewedVideo") != null
    }

    @Serializable private class HistoryResponse(val data: HistoryData? = null)
    @Serializable private class HistoryData(val video: HistoryVideo? = null)
    @Serializable private class HistoryVideo(val self: HistorySelf? = null)
    @Serializable private class HistorySelf(val viewingHistory: History? = null)
    @Serializable private class History(val position: Int? = null, val updatedAt: String? = null)

    companion object {
        const val HISTORY_QUERY = "query VideoViewingHistory(\$id: ID!) { video(id: \$id) { self { viewingHistory { position updatedAt } } } }"
        const val SAVE_MUTATION = "mutation updateUserViewedVideo(\$input: UpdateUserViewedVideoInput!) { " +
            "updateUserViewedVideo(input: \$input) { video { id } } }"
    }
}
