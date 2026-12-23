package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Video
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal val gqlJson = Json { ignoreUnknownKeys = true }

/** A stream as category, Browse and channel queries return it. */
@Serializable
internal class StreamNodeJson(
    val id: String? = null,
    val title: String? = null,
    val viewersCount: Int? = null,
    val createdAt: String? = null,
    val previewImageURL: String? = null,
    val game: GameNameJson? = null,
    val broadcaster: CasterJson? = null,
)

@Serializable
internal class GameNameJson(val id: String? = null, val displayName: String? = null)

/** A channel as every query returns it, with what each asks of it. */
@Serializable
internal class CasterJson(
    val id: String? = null,
    val login: String? = null,
    val displayName: String? = null,
    val profileImageURL: String? = null,
    private val primaryColorHex: String? = null,
    val stream: StreamNodeJson? = null,
    val lastBroadcast: LastBroadcastJson? = null,
    val description: String? = null,
    val followers: FollowersJson? = null,
) {
    /** The channel's own colour; null when it has chosen none. */
    val colorHex: String? get() = primaryColorHex?.takeIf { it.isNotBlank() }
}

@Serializable
internal class LastBroadcastJson(val startedAt: String? = null)

@Serializable
internal class FollowersJson(val totalCount: Int? = null)

/** A video as every list of videos returns it; [owner] is asked for by the lists that do not know the channel. */
@Serializable
internal class VideoNodeJson(
    val id: String? = null,
    val title: String? = null,
    val lengthSeconds: Int? = null,
    val createdAt: String? = null,
    val viewCount: Int? = null,
    val broadcastType: String? = null,
    val previewThumbnailURL: String? = null,
    val owner: PersonJson? = null,
)

/** A clip as the channel's and a category's lists return it; [broadcaster] is asked for by the category's. */
@Serializable
internal class ClipNodeJson(
    val slug: String? = null,
    val title: String? = null,
    val durationSeconds: Int? = null,
    val viewCount: Int? = null,
    val createdAt: String? = null,
    val thumbnailURL: String? = null,
    val curator: PersonJson? = null,
    val broadcaster: PersonJson? = null,
)

/** A game as Browse, Search and the followed categories return it. */
@Serializable
internal class GameNodeJson(
    val name: String? = null,
    val displayName: String? = null,
    val boxArtURL: String? = null,
    val viewersCount: Int? = null,
)

@Serializable
internal class PersonJson(val login: String? = null, val displayName: String? = null)

/** An edge of a page of a Twitch list, with the cursor that asks for the page after it. */
internal interface CursorEdge {
    val cursor: String?
}

/** A page of a Twitch list: its edges and whether Twitch has more. */
internal interface EdgePage {
    val edges: List<CursorEdge>
    val pageInfo: PageInfoJson?

    /** The cursor of the page after this one, asked with [asked]; see [nextCursor]. */
    fun next(asked: String?): String? = nextCursor(edges.lastOrNull()?.cursor, pageInfo?.hasNextPage == true, edges.isNotEmpty(), asked)
}

@Serializable
internal class NodeEdgesJson<T>(
    override val edges: List<NodeEdgeJson<T>> = emptyList(),
    override val pageInfo: PageInfoJson? = null,
) : EdgePage {
    /** The items [item] makes of this page's nodes (null drops one) and the cursor after it, asked with [asked]. */
    fun <R> page(asked: String?, item: (T) -> R?): Page<R> = Page(edges.mapNotNull { edge -> edge.node?.let(item) }, next(asked))
}

/** The page; an empty one, the last, when there is no list at all. */
internal fun <T> Page<T>?.orEmpty(): Page<T> = this ?: Page(emptyList(), null)

@Serializable
internal class NodeEdgeJson<T>(val node: T? = null, override val cursor: String? = null) : CursorEdge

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

/** The stream of [caster] (the node's own broadcaster when null); null without a login. [id] and the game's id are those Twitch gave. */
internal fun StreamNodeJson.toLiveStream(caster: CasterJson? = broadcaster): LiveStream? {
    val who = caster ?: return null
    val login = who.login ?: return null
    return LiveStream(
        userId = who.id.orEmpty(), login = login, displayName = who.displayName ?: login,
        avatarUrl = who.profileImageURL, title = title.orEmpty(), category = game?.displayName,
        viewers = viewersCount ?: 0, startedAt = createdAt, previewUrl = previewImageURL,
        colorHex = who.colorHex,
        streamId = id, categoryId = game?.id,
    )
}

/** The stream [this] channel is live with; null when it is offline or has no login. */
internal fun CasterJson.toLiveStream(): LiveStream? = stream?.toLiveStream(this)

/** The video of the channel [login] / [displayName]; null without an id. */
internal fun VideoNodeJson.toVideo(login: String, displayName: String): Video? {
    val videoId = id ?: return null
    return Video(
        videoId, title.orEmpty(), lengthSeconds ?: 0, createdAt, viewCount ?: 0, previewThumbnailURL,
        login, displayName, videoType(broadcastType),
    )
}

/** The video of its [owner], who names it; null without an id or an owner login (it belongs to no channel to open). */
internal fun VideoNodeJson.toOwnedVideo(): Video? {
    val login = owner?.login ?: return null
    return toVideo(login, owner.displayName ?: login)
}

/** The clip of its [broadcaster], who names it; null without a slug or a broadcaster login. */
internal fun ClipNodeJson.toBroadcastClip(): Clip? {
    val login = broadcaster?.login ?: return null
    return toClip(login, broadcaster.displayName ?: login)
}

/** The clip of the channel [login] / [displayName]; null without a slug. */
internal fun ClipNodeJson.toClip(login: String, displayName: String): Clip? {
    val clipSlug = slug ?: return null
    return Clip(clipSlug, title.orEmpty(), durationSeconds ?: 0, viewCount ?: 0, curator?.displayName, thumbnailURL, createdAt, login, displayName)
}

/** The category; null without a name. */
internal fun GameNodeJson.toCategory(): Category? {
    val gameName = name ?: return null
    return Category(gameName, displayName ?: gameName, boxArtURL, viewersCount ?: 0)
}

/** What a query for live channels asks of each, its stream included; an offline one has no stream. */
internal const val LIVE_CHANNEL_FIELDS = "id login displayName profileImageURL(width: 70) primaryColorHex " +
    "stream { id title viewersCount createdAt game { id displayName } previewImageURL(width: 640, height: 360) }"

/** What every list of videos asks of a video; a list that asks for more (an `owner`) adds it after this. */
internal const val VIDEO_FIELDS = "id title lengthSeconds createdAt viewCount broadcastType previewThumbnailURL(width: 640, height: 360)"

/** What every list of clips asks of a clip; a list that asks for more (a `broadcaster`) adds it after this. */
internal const val CLIP_FIELDS = "slug title durationSeconds viewCount createdAt thumbnailURL curator { displayName }"
