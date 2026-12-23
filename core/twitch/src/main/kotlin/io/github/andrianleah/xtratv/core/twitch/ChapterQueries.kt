package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Page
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
        var cursor = first.next
        while (cursor != null && pages.size < MAX_PAGES) {
            val asked = cursor
            // A page that fails leaves the chapters before it.
            val page = quietly { moments(videoId, asked) } ?: break
            pages += page
            cursor = page.next
        }
        return pages.flatMap { it.items }
    }

    private suspend fun moments(videoId: String, after: String?): Page<Chapter> {
        val variables = buildJsonObject { put("id", videoId); put("first", 25); put("after", after) }
        return gql.query(MOMENTS_QUERY, variables, withAuth = false, operationName = "VideoMoments") { data: MomentsData ->
            data.video?.moments?.page(after) { it.toChapter() }
        } ?: throw TwitchGqlException("no chapters in the answer")
    }

    private fun Moment.toChapter(): Chapter? {
        val duration = durationMilliseconds?.takeIf { it > 0 } ?: return null
        val start = positionMilliseconds ?: return null
        val game = details?.game
        val name = game?.displayName ?: description ?: return null
        return Chapter(name, start, duration, game?.boxArtURL)
    }

    @Serializable private class MomentsData(val video: MomentsVideo? = null)
    @Serializable private class MomentsVideo(val moments: NodeEdgesJson<Moment>? = null)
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
