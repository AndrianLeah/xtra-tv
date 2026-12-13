package io.github.andrianleah.xtratv.core.twitch

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A chat message of a past broadcast, [offsetSeconds] into the video; [fragments] are text with an emote id or null. */
data class VodComment(
    val id: String,
    val offsetSeconds: Int,
    val createdAt: String?,
    val login: String,
    val displayName: String,
    val color: String?,
    val badges: List<Pair<String, String>>,
    val fragments: List<Pair<String, String?>>,
)

/** A VOD's chat from [offsetSeconds] on (Twitch also returns a few from just before). */
fun interface VodCommentsSource {
    suspend fun comments(videoId: String, offsetSeconds: Int): List<VodComment>
}

/** The comments of a past broadcast (plain query, checked against Twitch on 2026-12-13). */
class VodCommentsQueries(private val gql: GqlClient) : VodCommentsSource {
    override suspend fun comments(videoId: String, offsetSeconds: Int): List<VodComment> =
        gqlJson.decodeFromString<CommentsResponse>(gql.query(COMMENTS_QUERY, buildJsonObject { put("id", videoId); put("offset", offsetSeconds) }))
            .data?.video?.comments?.edges.orEmpty().mapNotNull { edge ->
                val node = edge.node ?: return@mapNotNull null
                val id = node.id ?: return@mapNotNull null
                val login = node.commenter?.login ?: return@mapNotNull null
                VodComment(
                    id = id,
                    offsetSeconds = node.contentOffsetSeconds ?: 0,
                    createdAt = node.createdAt,
                    login = login,
                    displayName = node.commenter.displayName ?: login,
                    color = node.message?.userColor?.takeIf { it.isNotBlank() },
                    badges = node.message?.userBadges.orEmpty().filter { !it.setID.isNullOrEmpty() && !it.version.isNullOrEmpty() }.map { it.setID!! to it.version!! },
                    fragments = node.message?.fragments.orEmpty().map { it.text.orEmpty() to it.emote?.emoteID },
                )
            }

    @Serializable private class CommentsResponse(val data: CommentsData? = null)
    @Serializable private class CommentsData(val video: VideoJson? = null)
    @Serializable private class VideoJson(val comments: NodeEdgesJson<CommentJson>? = null)
    @Serializable private class CommentJson(
        val id: String? = null,
        val contentOffsetSeconds: Int? = null,
        val createdAt: String? = null,
        val commenter: Commenter? = null,
        val message: Message? = null,
    )
    @Serializable private class Commenter(val login: String? = null, val displayName: String? = null)
    @Serializable private class Message(val fragments: List<Fragment>? = null, val userBadges: List<BadgeRef>? = null, val userColor: String? = null)
    @Serializable private class Fragment(val text: String? = null, val emote: EmoteRef? = null)
    @Serializable private class EmoteRef(val emoteID: String? = null)
    @Serializable private class BadgeRef(val setID: String? = null, val version: String? = null)

    companion object {
        const val COMMENTS_QUERY = "query Comments(\$id: ID!, \$offset: Int) { video(id: \$id) { comments(contentOffsetSeconds: \$offset) { edges { node { " +
            "id contentOffsetSeconds createdAt commenter { login displayName } message { fragments { text emote { emoteID } } userBadges { setID version } userColor } } } " +
            "pageInfo { hasNextPage } } } }"
    }
}
