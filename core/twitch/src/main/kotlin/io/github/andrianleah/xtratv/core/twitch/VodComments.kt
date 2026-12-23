package io.github.andrianleah.xtratv.core.twitch

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A piece of a comment: its [text], and the id of the Twitch emote it is; null when it is only text. */
data class CommentFragment(val text: String, val emoteId: String?)

/** A chat message of a past broadcast, [offsetSeconds] into the video; the texts of its [fragments], joined, are the message. */
data class VodComment(
    val id: String,
    val offsetSeconds: Int,
    val createdAt: String?,
    val login: String,
    val displayName: String,
    val color: String?,
    val badges: List<BadgeRef>,
    val fragments: List<CommentFragment>,
)

/** Where a page of a past broadcast's chat starts. */
sealed interface CommentsFrom {
    /** At [seconds] into the video, for the start and after a seek: Twitch also returns the 10 to 20 seconds before it. */
    data class Offset(val seconds: Int) : CommentsFrom

    /** Right after the page whose [VodCommentPage.next] this is. */
    data class Cursor(val value: String) : CommentsFrom
}

/** Some of a past broadcast's chat, in order, and where the page after it starts; null when there is none. */
data class VodCommentPage(val comments: List<VodComment>, val next: CommentsFrom.Cursor?)

/** A past broadcast's chat, a page at a time (about 60 comments: 40 to 90 seconds of a busy chat). */
fun interface VodCommentsSource {
    suspend fun comments(videoId: String, from: CommentsFrom): VodCommentPage
}

/** The comments of a past broadcast (plain query, checked against Twitch on 2026-12-23, with its cursors). */
class VodCommentsQueries(private val gql: GqlClient) : VodCommentsSource {
    override suspend fun comments(videoId: String, from: CommentsFrom): VodCommentPage {
        val variables = buildJsonObject {
            put("id", videoId)
            when (from) {
                is CommentsFrom.Offset -> put("offset", from.seconds)
                is CommentsFrom.Cursor -> put("after", from.value)
            }
        }
        val page = gql.query(COMMENTS_QUERY, variables) { data: CommentsData ->
            data.video?.comments?.page((from as? CommentsFrom.Cursor)?.value) { it.toComment() }
        } ?: throw TwitchGqlException("no comments in the answer")
        return VodCommentPage(page.items, page.next?.let(CommentsFrom::Cursor))
    }

    private fun CommentJson.toComment(): VodComment? {
        val commentId = id ?: return null
        val login = commenter?.login ?: return null
        return VodComment(
            id = commentId,
            offsetSeconds = contentOffsetSeconds ?: 0,
            createdAt = createdAt,
            login = login,
            displayName = commenter.displayName ?: login,
            color = message?.userColor?.takeIf { it.isNotBlank() },
            badges = message?.userBadges.orEmpty().mapNotNull { it.toRef() },
            fragments = message?.fragments.orEmpty().map { CommentFragment(it.text.orEmpty(), it.emote?.emoteID) },
        )
    }

    private fun BadgeJson.toRef(): BadgeRef? = if (setID.isNullOrEmpty() || version.isNullOrEmpty()) null else BadgeRef(setID, version)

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
    @Serializable private class Message(val fragments: List<Fragment>? = null, val userBadges: List<BadgeJson>? = null, val userColor: String? = null)
    @Serializable private class Fragment(val text: String? = null, val emote: EmoteRef? = null)
    @Serializable private class EmoteRef(val emoteID: String? = null)
    @Serializable private class BadgeJson(val setID: String? = null, val version: String? = null)

    companion object {
        const val COMMENTS_QUERY = "query Comments(\$id: ID!, \$offset: Int, \$after: Cursor) { video(id: \$id) { comments(contentOffsetSeconds: \$offset, after: \$after) { edges { cursor node { " +
            "id contentOffsetSeconds createdAt commenter { login displayName } message { fragments { text emote { emoteID } } userBadges { setID version } userColor } } } " +
            "pageInfo { hasNextPage } } } }"
    }
}
