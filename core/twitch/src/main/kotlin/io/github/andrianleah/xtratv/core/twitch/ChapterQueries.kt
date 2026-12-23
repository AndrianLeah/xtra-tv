package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.quietly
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
        val first = moments(videoId, after = null)
        val pages = mutableListOf(first)
        var cursor = first.next(null)
        while (cursor != null && pages.size < MAX_PAGES) {
            val asked = cursor
            // A page that fails leaves the chapters before it.
            val page = quietly { moments(videoId, asked) } ?: break
            pages += page
            cursor = page.next(asked)
        }
        return pages.flatMap { it.edges }.mapNotNull { it.node?.toChapter() }
    }

    private suspend fun moments(videoId: String, after: String?): Moments {
        val text = gql.query(
            MOMENTS_QUERY, buildJsonObject { put("id", videoId); put("first", 25); put("after", after) }, withAuth = false, operationName = "VideoMoments",
        )
        return gqlJson.decodeFromString<MomentsResponse>(text).data?.video?.moments
            ?: throw TwitchHttpException(200, "no chapters in the answer: $text")
    }

    private fun Moment.toChapter(): Chapter? {
        val duration = durationMilliseconds?.takeIf { it > 0 } ?: return null
        val start = positionMilliseconds ?: return null
        val game = details?.game
        val name = game?.displayName ?: description ?: return null
        return Chapter(name, start, duration, game?.boxArtURL)
    }

    @Serializable private class MomentsResponse(val data: MomentsData? = null)
    @Serializable private class MomentsData(val video: MomentsVideo? = null)
    @Serializable private class MomentsVideo(val moments: Moments? = null)
    @Serializable private class Moments(override val edges: List<MomentEdge> = emptyList(), override val pageInfo: PageInfoJson? = null) : EdgePage
    @Serializable private class MomentEdge(val node: Moment? = null, override val cursor: String? = null) : CursorEdge
    @Serializable private class Moment(
        val description: String? = null, val durationMilliseconds: Long? = null, val positionMilliseconds: Long? = null,
        val details: MomentDetails? = null,
    )
    @Serializable private class MomentDetails(val game: MomentGame? = null)
    @Serializable private class MomentGame(val id: String? = null, val displayName: String? = null, val boxArtURL: String? = null)

    companion object {
        /** 200 chapters: a list that never ends is cut there. */
        private const val MAX_PAGES = 8
        const val MOMENTS_QUERY = "query VideoMoments(\$id: ID, \$first: Int, \$after: Cursor) { video(id: \$id) { " +
            "moments(first: \$first, after: \$after, sort: ASC, types: [GAME_CHANGE], momentRequestType: VIDEO_CHAPTER_MARKERS) { " +
            "edges { cursor node { description type durationMilliseconds positionMilliseconds " +
            "details { ... on GameChangeMomentDetails { game { id displayName boxArtURL } } } } } pageInfo { hasNextPage } } } }"
    }
}
