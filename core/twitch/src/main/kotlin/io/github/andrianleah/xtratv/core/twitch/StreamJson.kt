package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.LiveStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal val gqlJson = Json { ignoreUnknownKeys = true }

/** A stream as category, Browse and channel queries return it. */
@Serializable
internal class StreamNodeJson(
    val title: String? = null,
    val viewersCount: Int? = null,
    val createdAt: String? = null,
    val previewImageURL: String? = null,
    val game: GameNameJson? = null,
    val broadcaster: CasterJson? = null,
)

@Serializable
internal class GameNameJson(val displayName: String? = null)

@Serializable
internal class CasterJson(
    val id: String? = null,
    val login: String? = null,
    val displayName: String? = null,
    val profileImageURL: String? = null,
    val primaryColorHex: String? = null,
)

@Serializable
internal class NodeEdgesJson<T>(val edges: List<NodeEdgeJson<T>> = emptyList(), val pageInfo: PageInfoJson? = null) {
    /** The cursor of the page after this one, asked with [asked]; see [nextCursor]. */
    fun next(asked: String?): String? = nextCursor(edges.lastOrNull()?.cursor, pageInfo?.hasNextPage == true, edges.isNotEmpty(), asked)
}

@Serializable
internal class NodeEdgeJson<T>(val node: T? = null, val cursor: String? = null)

@Serializable
internal class PageInfoJson(val hasNextPage: Boolean? = null)

/**
 * The end-of-list rule for every Twitch list that comes in pages. The next page is asked with the last edge's cursor
 * ([lastCursor]; clips give it on the last edge only, the others are `""`); there is none when Twitch says
 * [hasNextPage] is false, the last edge has no cursor or a blank one, the page had no edges ([hasEdges] false), or the
 * cursor is the one the page was [asked] with (a list that would never end).
 */
internal fun nextCursor(lastCursor: String?, hasNextPage: Boolean, hasEdges: Boolean, asked: String?): String? =
    lastCursor?.takeIf { hasNextPage && hasEdges && it.isNotBlank() && it != asked }

/** The stream of [caster] (the node's own broadcaster when null); null without a login. */
internal fun StreamNodeJson.toLiveStream(caster: CasterJson? = broadcaster): LiveStream? {
    val who = caster ?: return null
    val login = who.login ?: return null
    return LiveStream(
        userId = who.id.orEmpty(), login = login, displayName = who.displayName ?: login,
        avatarUrl = who.profileImageURL, title = title.orEmpty(), category = game?.displayName,
        viewers = viewersCount ?: 0, startedAt = createdAt, previewUrl = previewImageURL,
        colorHex = who.primaryColorHex?.takeIf { it.isNotBlank() },
    )
}
