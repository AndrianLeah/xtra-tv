package io.github.andrianleah.xtratv.core.twitch

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** One stretch of a past broadcast in one category; [boxArtUrl] still has Twitch's `{width}x{height}` to fill in. */
data class Chapter(val name: String, val startMs: Long, val durationMs: Long, val boxArtUrl: String?)

/** A past broadcast's chapters in order; empty when it has one category only. */
fun interface ChapterSource {
    suspend fun chapters(videoId: String): List<Chapter>
}

/** The chapter markers (Xtra's `VideoMoments`, checked against Twitch on 2026-12-19: answers without an account). */
class ChapterQueries(private val gql: GqlClient) : ChapterSource {
    override suspend fun chapters(videoId: String): List<Chapter> {
        val text = gql.query(MOMENTS_QUERY, buildJsonObject { put("id", videoId); put("first", 25) }, withAuth = false, operationName = "VideoMoments")
        val moments = gqlJson.decodeFromString<MomentsResponse>(text).data?.video?.moments
            ?: throw TwitchHttpException(200, "no chapters in the answer: $text")
        return moments.edges.mapNotNull { edge ->
            val node = edge.node ?: return@mapNotNull null
            val duration = node.durationMilliseconds ?: return@mapNotNull null
            val start = node.positionMilliseconds ?: return@mapNotNull null
            if (duration <= 0) return@mapNotNull null
            val game = node.details?.game
            val name = game?.displayName ?: node.description ?: return@mapNotNull null
            Chapter(name, start, duration, game?.boxArtURL)
        }
    }

    @Serializable private class MomentsResponse(val data: MomentsData? = null)
    @Serializable private class MomentsData(val video: MomentsVideo? = null)
    @Serializable private class MomentsVideo(val moments: Moments? = null)
    @Serializable private class Moments(val edges: List<MomentEdge> = emptyList())
    @Serializable private class MomentEdge(val node: Moment? = null)
    @Serializable private class Moment(
        val description: String? = null, val durationMilliseconds: Long? = null, val positionMilliseconds: Long? = null,
        val details: MomentDetails? = null,
    )
    @Serializable private class MomentDetails(val game: MomentGame? = null)
    @Serializable private class MomentGame(val id: String? = null, val displayName: String? = null, val boxArtURL: String? = null)

    companion object {
        const val MOMENTS_QUERY = "query VideoMoments(\$id: ID, \$first: Int, \$after: Cursor) { video(id: \$id) { " +
            "moments(first: \$first, after: \$after, sort: ASC, types: [GAME_CHANGE], momentRequestType: VIDEO_CHAPTER_MARKERS) { " +
            "edges { cursor node { description type durationMilliseconds positionMilliseconds " +
            "details { ... on GameChangeMomentDetails { game { id displayName boxArtURL } } } } } pageInfo { hasNextPage } } } }"
    }
}
